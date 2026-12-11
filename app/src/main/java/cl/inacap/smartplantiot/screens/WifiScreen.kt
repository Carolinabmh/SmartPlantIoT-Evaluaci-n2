package cl.inacap.smartplantiot.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.inacap.smartplantiot.wifi.WifiHelper
import cl.inacap.smartplantiot.wifi.DatosSensores
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WifiScreen() {

    val context = LocalContext.current

    val wifiHelper = remember(context) {
        WifiHelper(context.applicationContext)
    }

    val scope = rememberCoroutineScope()

    var direccionIP by rememberSaveable {
        mutableStateOf("192.168.1.6")
    }

    var mensaje by remember {
        mutableStateOf("Presiona comprobar Wi-Fi")
    }

    var estadoConexion by remember {
        mutableStateOf("Pendiente de conexión")
    }

    var conectado by remember {
        mutableStateOf(false)
    }

    var comprobando by remember {
        mutableStateOf(false)
    }

    var datos by remember {
        mutableStateOf<DatosSensores?>(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "📶 Conexión Wi-Fi",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {

                mensaje = if (wifiHelper.wifiConectado()) {
                    "El teléfono está conectado mediante Wi-Fi"
                } else {
                    "No se detecta una conexión Wi-Fi activa"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Comprobar Wi-Fi")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = mensaje,
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedButton(
            onClick = {

                val intent = Intent(
                    Settings.ACTION_WIFI_SETTINGS
                )

                context.startActivity(intent)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Abrir ajustes Wi-Fi")
        }

        Spacer(modifier = Modifier.height(24.dp))

        HorizontalDivider()

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Conexión con WeMos D1 R2",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Microcontrolador: ESP8266",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = direccionIP,
            onValueChange = {

                direccionIP = it
                conectado = false
                datos = null
                estadoConexion = "Pendiente de conexión"
            },
            label = {
                Text("Dirección IP de la WeMos")
            },
            singleLine = true,
            enabled = !comprobando,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {

                scope.launch {

                    comprobando = true
                    conectado = false
                    datos = null

                    estadoConexion = "Comprobando conexión..."

                    val resultado = withContext(Dispatchers.IO) {

                        wifiHelper.obtenerSensores(
                            direccionIP.trim()
                        )
                    }

                    if (resultado != null) {

                        conectado = true
                        datos = resultado

                        estadoConexion =
                            "WeMos conectada correctamente"

                    } else {

                        conectado = false
                        datos = null

                        estadoConexion =
                            "No se pudieron recibir los datos"
                    }

                    comprobando = false
                }
            },
            enabled = !comprobando &&
                    direccionIP.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {

            if (comprobando) {
                Text("Conectando...")
            } else {
                Text("Conectar con WeMos")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (comprobando) {

            CircularProgressIndicator()

            Spacer(modifier = Modifier.height(16.dp))
        }

        Text(
            text = estadoConexion,
            color = if (conectado) {
                Color(0xFF2E7D32)
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Mostrar las lecturas recibidas

        datos?.let { lectura ->

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    Text(
                        text = "📊 Datos recibidos",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        "Temperatura: ${lectura.temperatura} °C"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Humedad ambiental: " +
                                "${lectura.humedadAmbiental} %"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Estado del suelo: ${lectura.estadoSuelo}"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Nivel de agua: ${lectura.nivelAgua} %"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Lectura analógica: ${lectura.lecturaAgua}"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    HorizontalDivider()

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (lectura.riegoPermitido) {
                            "Nivel de agua suficiente"
                        } else {
                            "⚠ Nivel de agua bajo"
                        },
                        color = if (lectura.riegoPermitido) {
                            Color(0xFF2E7D32)
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (lectura.riegoPermitido) {
                            "Riego permitido"
                        } else {
                            "Riego no permitido"
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    text = "🌱 Funcionamiento del sistema",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "La WeMos D1 R2 se comunica con " +
                            "SmartPlant IoT mediante la red Wi-Fi."
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "La aplicación recibe las lecturas reales " +
                            "de los sensores de temperatura, " +
                            "humedad y nivel de agua."
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "El control de la bomba y el riego " +
                            "automático se incorporarán " +
                            "en la siguiente etapa."
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "El teléfono y la WeMos deben estar " +
                    "conectados a la misma red local.",
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Comunicación HTTP local de prueba.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}