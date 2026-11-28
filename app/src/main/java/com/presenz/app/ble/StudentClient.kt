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
    data class Success(
        val time: Long,
        val courseCode: String = "",
        val courseName: String = "",
        val sessionNo: Int = 0,
        val late: Boolean = false
    ) : CheckInState
    /** rejected = true when the teacher's phone said no (as opposed to a Bluetooth problem). */
    data class Failed(val reason: String, val rejected: Boolean = false) : CheckInState
}

/** Student side: scan -> proximity (RSSI) -> connect -> write check-in -> read result -> done. */
@SuppressLint("MissingPermission")
class StudentClient(private val context: Context) {

    private val _state = MutableStateFlow<CheckInState>(CheckInState.Idle)
    val state: StateFlow<CheckInState> = _state.asStateFlow()

    private val adapter = context.getSystemService(BluetoothManager::class.java).adapter
    private val handler = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var pending = ""
    private var finished = false
    private var wrote = false
    private var scanning = false
    private var name = ""
    private var id = ""
    private var device = ""

    private val timeout = Runnable {
        val s = _state.value
        if (s is CheckInState.Scanning || s is CheckInState.TooFar) {
            stopScan()
            _state.value = CheckInState.Failed("No class found nearby. Make sure your teacher's session is live and you are inside the room.")
        }
    }

    private fun clean(s: String) = s.replace("|", " ").trim()

    fun start(name: String, srCode: String, deviceId: String) {
        reset()
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            _state.value = CheckInState.Failed("Bluetooth is turned off.")
            return
        }
        finished = false
        wrote = false
        this.name = clean(name)
        this.id = clean(srCode)
        this.device = deviceId

        _state.value = CheckInState.Scanning
        val filter = ScanFilter.Builder().setServiceUuid(BleConfig.SERVICE_PARCEL).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(listOf(filter), settings, scanCallback)
        scanning = true
        handler.postDelayed(timeout, 20_000)
    }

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
                g.requestMtu(185)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                g.close()
                if (!finished) {
                    if (wrote) finishSuccess(null, "") else fail("Connection lost. Try again.")
                }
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
                    wrote = true
                    val rc = g.getService(BleConfig.SERVICE_UUID)?.getCharacteristic(BleConfig.RESULT_CHAR)
                    if (rc == null || !g.readCharacteristic(rc)) finishSuccess(g, "")
                }
                BleConfig.STATUS_DUPLICATE -> reject(g, "You already checked in for this session.")
                BleConfig.STATUS_EXPIRED -> reject(g, "That code just expired. Tap try again.")
                BleConfig.STATUS_CODE_OTHER_PHONE -> reject(g, "This SR-code is already registered to a different phone. Ask your teacher to reset it.")
                BleConfig.STATUS_PHONE_OTHER_CODE -> reject(g, "This phone is already registered to a different SR-code.")
                BleConfig.STATUS_NOT_ENROLLED -> reject(g, "Your SR-code is not on this class's list.")
                else -> reject(g, "Check-in was rejected (code $status).")
            }
        }

        // Works on every Android version (on 33+ the system forwards the value into characteristic.value).
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, ch: BluetoothGattCharacteristic, status: Int) {
            val text = if (status == BluetoothGatt.GATT_SUCCESS) String(ch.value ?: ByteArray(0), Charsets.UTF_8) else ""
            finishSuccess(g, text)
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

    /** text = "courseCode|courseName|sessionNo|P or L" */
    private fun finishSuccess(g: BluetoothGatt?, text: String) {
        finished = true
        val p = text.split("|")
        _state.value = if (p.size >= 4)
            CheckInState.Success(System.currentTimeMillis(), p[0], p[1], p[2].toIntOrNull() ?: 0, p[3] == "L")
        else
            CheckInState.Success(System.currentTimeMillis())
        g?.disconnect()
    }

    private fun reject(g: BluetoothGatt, reason: String) {
        fail(reason, rejected = true)
        g.disconnect()
    }

    private fun fail(reason: String, rejected: Boolean = false) {
        finished = true
        _state.value = CheckInState.Failed(reason, rejected)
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
