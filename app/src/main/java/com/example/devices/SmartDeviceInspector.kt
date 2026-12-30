package com.example.devices

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.provider.Settings
import com.example.usb.UsbFileCentreRepository
import java.util.Locale

/**
 * Inspects real Android-exposed USB storage/peripherals and camera hardware metadata.
 * Respects OS restrictions — never invents hidden or proprietary devices.
 */
object SmartDeviceInspector {

    fun inspectUsbDevices(context: Context): List<SmartUsbDeviceInfo> {
        val result = mutableListOf<SmartUsbDeviceInfo>()

        // 1. Mounted & linked removable USB storage via existing UsbFileCentreRepository
        val repo = runCatching { UsbFileCentreRepository(context) }.getOrNull()
        val detectedPair = runCatching {
            repo?.detectDevicesAndRefreshRoots()
        }.getOrNull()
        val detectedVolumes = detectedPair?.first.orEmpty()

        detectedVolumes
            .filter { it.isRemovableUsb }
            .forEach { vol ->
                result.add(
                    SmartUsbDeviceInfo(
                        id = vol.id,
                        label = vol.label,
                        isMounted = vol.isMounted,
                        isLinked = vol.isLinked,
                        isRawPeripheralOnly = vol.isRawPeripheralOnly,
                        detailText = vol.detailText,
                        usbClassLabel = if (vol.isRawPeripheralOnly) "USB Mass Storage (Unmounted)" else "Removable Storage",
                        storageInfo = vol.storageInfo
                    )
                )
            }

        // 2. Additional exposed USB peripherals (audio, video/UVC, HID, vendor-specific, etc.)
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        val rawDevices = usbManager?.let {
            runCatching { it.deviceList.values.toList() }.getOrDefault(emptyList())
        }.orEmpty()

        val existingIds = result.map { it.id }.toSet()
        rawDevices.forEach { dev ->
            val rawId = "usb_raw_${dev.vendorId}_${dev.productId}_${dev.deviceId}"
            if (rawId in existingIds) return@forEach
            val product = runCatching { dev.productName }.getOrNull()?.takeIf { it.isNotBlank() }
            val mfr = runCatching { dev.manufacturerName }.getOrNull()?.takeIf { it.isNotBlank() }
            val label = product ?: mfr ?: "USB Peripheral"
            val vidPid = String.format(Locale.US, "%04X:%04X", dev.vendorId, dev.productId)
            val classLabel = describeUsbClass(dev)
            result.add(
                SmartUsbDeviceInfo(
                    id = rawId,
                    label = label,
                    isMounted = false,
                    isLinked = false,
                    isRawPeripheralOnly = true,
                    detailText = mfr?.let { "$it • Exposed via Android UsbManager" } ?: "Exposed via Android UsbManager",
                    usbClassLabel = classLabel,
                    vendorProductLabel = "VID:PID $vidPid"
                )
            )
        }

        return result.sortedWith(
            compareByDescending<SmartUsbDeviceInfo> { it.isMounted }
                .thenBy { it.label.lowercase(Locale.ROOT) }
        )
    }

    fun inspectCameraHardware(context: Context): Pair<Boolean, Int> {
        val hasCamera = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        }.getOrDefault(false)
        val externalCount = runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return@runCatching 0
            cm.cameraIdList.count { id ->
                val facing = cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
                facing == CameraCharacteristics.LENS_FACING_EXTERNAL
            }
        }.getOrDefault(0)
        return hasCamera to externalCount
    }

    fun buildSettingsIntent(context: Context, action: String): Intent? {
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (intent.resolveActivity(context.packageManager) != null) return intent
        val fallback = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return fallback.takeIf { it.resolveActivity(context.packageManager) != null }
    }

    private fun describeUsbClass(device: UsbDevice): String {
        val rawClass = if (device.deviceClass != UsbConstants.USB_CLASS_PER_INTERFACE) {
            device.deviceClass
        } else {
            runCatching { device.getInterface(0).interfaceClass }.getOrDefault(device.deviceClass)
        }
        return when (rawClass) {
            UsbConstants.USB_CLASS_MASS_STORAGE -> "Mass Storage"
            UsbConstants.USB_CLASS_AUDIO -> "USB Audio"
            UsbConstants.USB_CLASS_VIDEO -> "USB Video / Camera"
            UsbConstants.USB_CLASS_HID -> "Input / HID"
            UsbConstants.USB_CLASS_COMM, UsbConstants.USB_CLASS_CDC_DATA -> "Serial / Modem"
            UsbConstants.USB_CLASS_HUB -> "USB Hub"
            UsbConstants.USB_CLASS_VENDOR_SPEC -> "Vendor Peripheral"
            else -> "USB Device"
        }
    }
}
