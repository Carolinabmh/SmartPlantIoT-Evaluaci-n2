package cl.inacap.smartplantiot.screens

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.inacap.smartplantiot.bluetooth.BluetoothHelper

@Composable
fun BluetoothScreen() {

    val context = LocalContext.current

    val bluetooth = remember(context) {
        BluetoothHelper(context.applicationContext)
    }

    var mensaje by remember {
        mutableStateOf("Presiona comprobar Bluetooth")
    }

    var dispositivos by remember {
        mutableStateOf<List<BluetoothDevice>>(emptyList())
    }

    val permisoBluetooth = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->

        if (permisos.values.all { it }) {
            mensaje = "Permisos Bluetooth concedidos"
        } else {
            mensaje = "Debes permitir el acceso a Bluetooth"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "📶 Conexión Bluetooth",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {

                if (!bluetooth.tieneBluetooth()) {

                    mensaje = "Este teléfono no tiene Bluetooth"

                } else if (!bluetooth.tienePermiso()) {

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        permisoBluetooth.launch(
                            arrayOf(
                                Manifest.permission.BLUETOOTH_CONNECT,
                                Manifest.permission.BLUETOOTH_SCAN
                            )
                        )
                    }

                } else if (!bluetooth.bluetoothActivado()) {

                    mensaje = "Bluetooth está desactivado"
                    dispositivos = emptyList()

                } else {

                    mensaje = "Bluetooth está activado"
                    dispositivos = bluetooth.obtenerDispositivosVinculados()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Comprobar Bluetooth")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(mensaje)

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = {
                val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                context.startActivity(intent)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Abrir ajustes Bluetooth")
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Dispositivos vinculados",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (dispositivos.isEmpty()) {

            Text("No hay dispositivos para mostrar")

        } else {

            dispositivos.forEach { dispositivo ->

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {

                        Text(
                            text = obtenerNombreDispositivo(
                                dispositivo,
                                bluetooth
                            )
                        )

                        Text(
                            text = "Dispositivo Bluetooth",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

// Obtener el nombre solamente si tenemos permiso
@SuppressLint("MissingPermission")
private fun obtenerNombreDispositivo(
    dispositivo: BluetoothDevice,
    bluetooth: BluetoothHelper
): String {

    if (!bluetooth.tienePermiso()) {
        return "Permiso Bluetooth requerido"
    }

    return dispositivo.name ?: "Dispositivo sin nombre"
}
