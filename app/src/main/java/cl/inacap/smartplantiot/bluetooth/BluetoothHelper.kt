package cl.inacap.smartplantiot.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

class BluetoothHelper(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(
            Context.BLUETOOTH_SERVICE
        ) as BluetoothManager

    private val bluetoothAdapter: BluetoothAdapter? =
        bluetoothManager.adapter

    // Comprobar si el teléfono tiene Bluetooth
    fun tieneBluetooth(): Boolean {
        return bluetoothAdapter != null
    }

    // Comprobar si tenemos permiso para conectarnos
    fun tienePermiso(): Boolean {
        return if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.S
        ) {
            context.checkSelfPermission(
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    // Comprobar si Bluetooth está encendido
    @SuppressLint("MissingPermission")
    fun bluetoothActivado(): Boolean {
        if (!tienePermiso()) {
            return false
        }

        return bluetoothAdapter?.isEnabled == true
    }

    // Obtener los dispositivos ya vinculados
    @SuppressLint("MissingPermission")
    fun obtenerDispositivosVinculados(): List<BluetoothDevice> {
        if (!tienePermiso()) {
            return emptyList()
        }

        return bluetoothAdapter
            ?.bondedDevices
            ?.toList()
            ?: emptyList()
    }
}
