package com.presenz.app.ui

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.bluetooth.BluetoothAdapter
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

private fun btOn(c: Context) =
    c.getSystemService(BluetoothManager::class.java).adapter?.isEnabled == true

/** Returns a function: call it to ask for permissions + Bluetooth, then [onReady] runs. */
@Composable
fun rememberBleGate(onReady: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val ready by rememberUpdatedState(onReady)
    val perms = remember {
        if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT
        ) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    val enableBt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (btOn(context)) ready()
        else Toast.makeText(context, "Please turn Bluetooth on", Toast.LENGTH_SHORT).show()
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) {
            if (btOn(context)) ready() else enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } else {
            Toast.makeText(context, "Presenz needs Bluetooth permission to detect your classroom", Toast.LENGTH_LONG).show()
        }
    }
    return { permLauncher.launch(perms) }
}
