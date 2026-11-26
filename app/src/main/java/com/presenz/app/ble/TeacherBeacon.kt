package com.presenz.app.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import com.presenz.app.data.BleConfig

/**
 * Teacher side:
 *  - Advertises the service UUID + current rotating code (in scan-response service data)
 *  - Runs a GATT server; students write "code|name|id|rssi|deviceId" to the check-in characteristic
 */
@SuppressLint("MissingPermission")
class TeacherBeacon(
    private val context: Context,
    private val onWrite: (String) -> Int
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
                onWrite(String(value, Charsets.UTF_8))
            else BleConfig.STATUS_BAD
            if (responseNeeded) server?.sendResponse(device, requestId, status, offset, null)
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
            .setConnectable(true)                       // students connect to write their check-in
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
