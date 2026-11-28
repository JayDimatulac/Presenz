package com.presenz.app.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import com.presenz.app.data.BleConfig

/**
 * Teacher side:
 *  - advertises the service UUID + current rotating code (scan-response service data)
 *  - GATT server: students write "code|name|srCode|rssi|deviceId" to CHECKIN_CHAR,
 *    then read CHECKIN result details (course, session no, on time / late) from RESULT_CHAR
 */
@SuppressLint("MissingPermission")
class TeacherBeacon(
    private val context: Context,
    private val onWrite: (payload: String, address: String) -> Int,
    private val resultFor: (address: String) -> String?
) {
    private val manager = context.getSystemService(BluetoothManager::class.java)
    private var server: BluetoothGattServer? = null
    private var adCallback: AdvertiseCallback? = null

    private val serverCallback = object : BluetoothGattServerCallback() {
        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray?
        ) {
            val status = if (characteristic.uuid == BleConfig.CHECKIN_CHAR && value != null)
                onWrite(String(value, Charsets.UTF_8), device.address)
            else BleConfig.STATUS_BAD
            if (responseNeeded) server?.sendResponse(device, requestId, status, offset, null)
        }

        override fun onCharacteristicReadRequest(
            device: BluetoothDevice, requestId: Int, offset: Int, characteristic: BluetoothGattCharacteristic
        ) {
            val bytes = (resultFor(device.address) ?: "").toByteArray()
            val slice = if (offset <= bytes.size) bytes.copyOfRange(offset, bytes.size) else ByteArray(0)
            server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, slice)
        }
    }

    fun start(code: String) {
        server = manager.openGattServer(context, serverCallback)
        val service = BluetoothGattService(BleConfig.SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                BleConfig.CHECKIN_CHAR,
                BluetoothGattCharacteristic.PROPERTY_WRITE,
                BluetoothGattCharacteristic.PERMISSION_WRITE
            )
        )
        service.addCharacteristic(
            BluetoothGattCharacteristic(
                BleConfig.RESULT_CHAR,
                BluetoothGattCharacteristic.PROPERTY_READ,
                BluetoothGattCharacteristic.PERMISSION_READ
            )
        )
        server?.addService(service)
        advertise(code)
    }

    /** Call again whenever the code rotates. */
    fun advertise(code: String) {
        val advertiser = manager.adapter.bluetoothLeAdvertiser ?: return
        stopAdvertising()

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .setConnectable(true)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(BleConfig.SERVICE_PARCEL)
            .build()
        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceData(BleConfig.SERVICE_PARCEL, code.toByteArray())
            .build()

        adCallback = object : AdvertiseCallback() {}
        advertiser.startAdvertising(settings, data, scanResponse, adCallback)
    }

    private fun stopAdvertising() {
        adCallback?.let { manager.adapter.bluetoothLeAdvertiser?.stopAdvertising(it) }
        adCallback = null
    }

    fun stop() {
        stopAdvertising()
        server?.close()
        server = null
    }
}
