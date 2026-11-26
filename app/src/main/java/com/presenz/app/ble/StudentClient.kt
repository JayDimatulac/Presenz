package com.presenz.app.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.presenz.app.data.BleConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface CheckInState {
    data object Idle : CheckInState
    data object Scanning : CheckInState
    data class TooFar(val rssi: Int) : CheckInState
    data object Connecting : CheckInState
    data class Success(val time: Long) : CheckInState
    data class Failed(val reason: String) : CheckInState
}

/** Student side: scan -> check proximity (RSSI) -> connect -> write check-in -> done. */
@SuppressLint("MissingPermission")
class StudentClient(private val context: Context) {

    private val _state = MutableStateFlow<CheckInState>(CheckInState.Idle)
    val state: StateFlow<CheckInState> = _state.asStateFlow()

    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private val handler = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var pending = ""
    private var finished = false
    private var scanning = false

    private val timeout = Runnable {
        val s = _state.value
        if (s is CheckInState.Scanning || s is CheckInState.TooFar) {
            stopScan()
            _state.value = CheckInState.Failed("No class found nearby. Make sure the teacher's session is live and you're in the room.")
        }
    }

    fun start(name: String, studentId: String, deviceId: String) {
        reset()
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            _state.value = CheckInState.Failed("Bluetooth is turned off.")
            return
        }
        finished = false
        pending = "%s|%s|%s|%s|%s".format("CODE", clean(name), clean(studentId), "RSSI", deviceId)
        this.name = clean(name); this.id = clean(studentId); this.device = deviceId

        _state.value = CheckInState.Scanning
        val filter = ScanFilter.Builder().setServiceUuid(BleConfig.SERVICE_PARCEL).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(listOf(filter), settings, scanCallback)
        scanning = true
        handler.postDelayed(timeout, 20_000)
    }

    private var name = ""
    private var id = ""
    private var device = ""

    private fun clean(s: String) = s.replace("|", " ").trim()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val code = result.scanRecord?.getServiceData(BleConfig.SERVICE_PARCEL)
                ?.toString(Charsets.UTF_8) ?: return
            if (result.rssi < BleConfig.RSSI_MIN) {
                _state.value = CheckInState.TooFar(result.rssi)
                return
            }
            stopScan()
            handler.removeCallbacks(timeout)
            _state.value = CheckInState.Connecting
            pending = "$code|$name|$id|${result.rssi}|$device"
            gatt = result.device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }

        override fun onScanFailed(errorCode: Int) {
            _state.value = CheckInState.Failed("Scan failed (error $errorCode).")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                g.requestMtu(185)                         // room for name + ID
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                g.close()
                if (!finished) fail("Connection lost. Try again.")
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            g.discoverServices()
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val ch = g.getService(BleConfig.SERVICE_UUID)?.getCharacteristic(BleConfig.CHECKIN_CHAR)
            if (ch == null) { fail("That's not a Presenz session."); g.disconnect(); return }
            write(g, ch, pending.toByteArray())
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, ch: BluetoothGattCharacteristic, status: Int) {
            when (status) {
                BluetoothGatt.GATT_SUCCESS -> {
                    finished = true
                    _state.value = CheckInState.Success(System.currentTimeMillis())
                }
                BleConfig.STATUS_DUPLICATE -> fail("You (or this phone) already checked in for this session.")
                BleConfig.STATUS_EXPIRED -> fail("That code just expired. Tap try again.")
                else -> fail("Check-in was rejected (code $status).")
            }
            g.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun write(g: BluetoothGatt, ch: BluetoothGattCharacteristic, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(ch, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        } else {
            ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            ch.value = bytes
            g.writeCharacteristic(ch)
        }
    }

    private fun fail(reason: String) {
        finished = true
        _state.value = CheckInState.Failed(reason)
    }

    private fun stopScan() {
        if (scanning) {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            scanning = false
        }
    }

    fun reset() {
        handler.removeCallbacks(timeout)
        stopScan()
        gatt?.let { it.disconnect(); it.close() }
        gatt = null
        _state.value = CheckInState.Idle
    }
}
