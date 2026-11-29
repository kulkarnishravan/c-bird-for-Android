package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import java.io.File

data class MountedUsbDrive(
    val id: String,
    val label: String,
    val uuid: String?,
    val state: String,
    val directPath: String?,
    val isDirectlyReadable: Boolean,
    val linkedSafUri: String?,
    val linkedSafLocation: DirectoryLocation?,
    val canRequestVolumeAccess: Boolean,
    val isUsbMassStorageDeviceOnly: Boolean = false
) {
    val isDirectlyOpenable: Boolean
        get() = linkedSafLocation != null || (isDirectlyReadable && directPath != null)

    fun toDirectoryLocation(): DirectoryLocation? {
        if (linkedSafLocation != null) return linkedSafLocation
        if (isDirectlyReadable && directPath != null) {
            return DirectoryLocation(name = label, path = directPath, isSaf = false)
        }
        return null
    }
}

data class UsbOtgStatus(
    val isOtgSupported: Boolean,
    val mountedDrives: List<MountedUsbDrive> = emptyList()
)

/**
 * Real native Android USB OTG & mounted USB storage volume detector using
 * PackageManager.FEATURE_USB_HOST, StorageManager.storageVolumes, and UsbManager.
 */
class UsbOtgManager(
    private val context: Context,
    private val safHelper: SafRepositoryHelper
) {

    fun isOtgSupported(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    }

    fun scanUsbStatus(persistedSafUris: Set<String>): UsbOtgStatus {
        val otgSupported = isOtgSupported()
        if (!otgSupported) {
            return UsbOtgStatus(isOtgSupported = false, mountedDrives = emptyList())
        }

        val drives = mutableListOf<MountedUsbDrive>()
        val matchedSafUris = mutableSetOf<String>()

        // 1. Inspect mounted removable storage volumes via StorageManager
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val volumes = runCatching { storageManager?.storageVolumes.orEmpty() }.getOrDefault(emptyList())

        for (volume in volumes) {
            if (!volume.isRemovable || volume.isPrimary) continue
            if (volume.state != Environment.MEDIA_MOUNTED && volume.state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                continue
            }

            val uuid = volume.uuid
            val label = runCatching { volume.getDescription(context) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: uuid?.let { "USB Drive ($it)" }
                ?: "USB Storage"

            val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { volume.directory }.getOrNull()
            } else {
                null
            }
            val directReadable = dir != null && dir.exists() && dir.isDirectory && dir.canRead() &&
                runCatching { dir.listFiles() != null }.getOrDefault(false)

            // Match any previously granted persistent SAF URI for this volume UUID
            val matchedSafUri = uuid?.let { id ->
                persistedSafUris.firstOrNull { uriStr ->
                    uriStr.contains(id, ignoreCase = true)
                }
            }
            val linkedSafLoc = matchedSafUri?.let { uriStr ->
                matchedSafUris.add(uriStr)
                safHelper.getRootLocation(uriStr)?.copy(name = label)
            }

            drives.add(
                MountedUsbDrive(
                    id = "vol:${uuid ?: label}",
                    label = label,
                    uuid = uuid,
                    state = volume.state,
                    directPath = dir?.absolutePath,
                    isDirectlyReadable = directReadable,
                    linkedSafUri = matchedSafUri,
                    linkedSafLocation = linkedSafLoc,
                    canRequestVolumeAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                )
            )
        }

        // 2. Include any persisted external SAF tree URIs that belong to removable USB volumes
        //    (non-primary external storage roots like 1A2B-3C4D%3A) not already paired above
        for (uriStr in persistedSafUris) {
            if (uriStr in matchedSafUris) continue
            val isExternalNonPrimary = uriStr.contains("externalstorage.documents", ignoreCase = true) &&
                !uriStr.contains("primary%3A", ignoreCase = true) &&
                !uriStr.contains("primary:", ignoreCase = true)
            if (isExternalNonPrimary) {
                val safLoc = safHelper.getRootLocation(uriStr) ?: continue
                drives.add(
                    MountedUsbDrive(
                        id = "saf_usb:$uriStr",
                        label = safLoc.name,
                        uuid = null,
                        state = Environment.MEDIA_MOUNTED,
                        directPath = null,
                        isDirectlyReadable = false,
                        linkedSafUri = uriStr,
                        linkedSafLocation = safLoc,
                        canRequestVolumeAccess = false
                    )
                )
            }
        }

        // 3. Check UsbManager for attached USB mass storage hardware if StorageManager hasn't surfaced them yet
        if (drives.isEmpty()) {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            val usbDevices = runCatching { usbManager?.deviceList?.values.orEmpty() }.getOrDefault(emptyList())
            for (device in usbDevices) {
                val isMassStorage = device.deviceClass == UsbConstants.USB_CLASS_MASS_STORAGE ||
                    (0 until device.interfaceCount).any { idx ->
                        device.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                    }
                if (isMassStorage) {
                    val label = listOfNotNull(device.manufacturerName, device.productName)
                        .joinToString(" ")
                        .trim()
                        .ifBlank { "USB Storage (${device.deviceName})" }
                    drives.add(
                        MountedUsbDrive(
                            id = "usbdev:${device.deviceId}",
                            label = label,
                            uuid = null,
                            state = "attached",
                            directPath = null,
                            isDirectlyReadable = false,
                            linkedSafUri = null,
                            linkedSafLocation = null,
                            canRequestVolumeAccess = true,
                            isUsbMassStorageDeviceOnly = true
                        )
                    )
                }
            }
        }

        return UsbOtgStatus(isOtgSupported = true, mountedDrives = drives)
    }

    /**
     * Builds the native system Intent targeting a specific mounted StorageVolume
     * so the user can grant zero-permission persistent read/write access via SAF.
     */
    fun createVolumeAccessIntent(driveUuid: String?): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && driveUuid != null) {
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            val volume: StorageVolume? = runCatching {
                storageManager?.storageVolumes?.firstOrNull {
                    it.isRemovable && !it.isPrimary && it.uuid.equals(driveUuid, ignoreCase = true)
                }
            }.getOrNull()
            if (volume != null) {
                return volume.createOpenDocumentTreeIntent()
            }
        }
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }
    }
}
