package cl.inacap.smartplantiot.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.inacap.smartplantiot.database.DatabaseHelper
import cl.inacap.smartplantiot.database.Lectura
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun MonitoreoScreen(
    temperatura: Float,
    onTemperaturaChange: (Float) -> Unit,
    humedadAmbiental: Float,
    humedadSuelo: Float,
    onHumedadSueloChange: (Float) -> Unit,
    nivelAgua: Float,
    onNivelAguaChange: (Float) -> Unit
) {

    val context = LocalContext.current

    val database = remember(context) {
        DatabaseHelper(context.applicationContext)
    }

    // Direccion IP de la WeMos

    var direccionIP by remember {
        mutableStateOf("192.168.1.6")
    }

    var ipConexion by remember {
        mutableStateOf("192.168.1.6")
    }

    // Datos reales de los sensores

    var temperaturaReal by remember {
        mutableStateOf<Float?>(null)
    }

    var humedadReal by remember {
        mutableStateOf<Float?>(null)
    }

    var estadoSuelo by remember {
        mutableStateOf("Sin datos")
    }

    var nivelAguaReal by remember {
        mutableStateOf<Float?>(null)
    }

    var riegoPermitido by remember {
        mutableStateOf(false)
    }

    var conectado by remember {
        mutableStateOf(false)
    }

    var mensajeConexion by remember {
        mutableStateOf("Conectando con WeMos...")
    }

    var mensajeGuardado by remember { mutableStateOf("") }

    // Historial de lecturas

    var cantidadLecturas by remember {
        mutableIntStateOf(database.contarLecturas())
    }

    var mostrarHistorial by remember {
        mutableStateOf(false)
    }

    var historial by remember {
        mutableStateOf<List<Lectura>>(emptyList())
    }

    // Obtener datos automaticamente cada 3 segundos

    LaunchedEffect(ipConexion) {

        conectado = false
        temperaturaReal = null
        humedadReal = null
        nivelAguaReal = null
        estadoSuelo = "Sin datos"
        riegoPermitido = false

        while (true) {

            try {

                val datos = withContext(Dispatchers.IO) {

                    val url = URL(
                        "http://${ipConexion.trim()}/sensores"
                    )

                    val conexion =
                        url.openConnection() as HttpURLConnection

                    try {

                        conexion.requestMethod = "GET"
                        conexion.connectTimeout = 5000
                        conexion.readTimeout = 5000
                        conexion.useCaches = false
                        conexion.instanceFollowRedirects = false

                        if (conexion.responseCode == 200) {

                            val respuesta = conexion.inputStream
                                .bufferedReader()
                                .use { it.readText() }

                            JSONObject(respuesta)

                        } else {

                            throw Exception(
                                "Error HTTP: ${conexion.responseCode}"
                            )
                        }

                    } finally {

                        conexion.disconnect()
                    }
                }

                val nuevaTemperatura =
                    datos.getDouble("temperatura").toFloat()

                val nuevaHumedad =
                    datos.getDouble("humedadAmbiental").toFloat()

                val nuevoEstadoSuelo =
                    datos.getString("estadoSuelo")

                val nuevoNivelAgua =
                    datos.getDouble("nivelAgua").toFloat()

                val nuevoPermiso =
                    datos.getBoolean("riegoPermitido")

                temperaturaReal = nuevaTemperatura
                humedadReal = nuevaHumedad
                estadoSuelo = nuevoEstadoSuelo
                nivelAguaReal = nuevoNivelAgua
                riegoPermitido = nuevoPermiso

                // Actualizar estados compartidos

                onTemperaturaChange(nuevaTemperatura)
                onNivelAguaChange(nuevoNivelAgua)

                conectado = true

                mensajeConexion =
                    "WeMos conectada correctamente"

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                conectado = false
                temperaturaReal = null
                humedadReal = null
                nivelAguaReal = null
                estadoSuelo = "Sin datos"
                riegoPermitido = false

                mensajeConexion =
                    "No se pudieron obtener los datos de la WeMos"
            }

            delay(3000)
        }
    }

    // Alertas del suelo

    val alertaSuelo = when {

        !conectado ->
            "Esperando datos del sensor"

        estadoSuelo.equals("Seco", ignoreCase = true) ->
            "⚠️ El suelo está seco. La planta necesita atención."

        (estadoSuelo.equals("Humedo", ignoreCase = true) || estadoSuelo.equals("Húmedo", ignoreCase = true)) ->
            "✅ El suelo presenta humedad."

        else ->
            "Estado del suelo desconocido"
    }

    val colorSuelo = when {

        !conectado ->
            MaterialTheme.colorScheme.onSurface

        estadoSuelo.equals("Seco", ignoreCase = true) ->
            Color(0xFFB3261E)

        (estadoSuelo.equals("Humedo", ignoreCase = true) || estadoSuelo.equals("Húmedo", ignoreCase = true)) ->
            Color(0xFF2E7D32)

        else ->
            MaterialTheme.colorScheme.onSurface
    }

    // Alertas del nivel de agua

    val agua = nivelAguaReal

    val alertaAgua = when {

        !conectado || agua == null ->
            "Esperando datos del sensor"

        agua < 20f ->
            "⚠️ Nivel crítico. Riego no permitido."

        agua < 50f ->
            "⚠️ Nivel bajo. Se recomienda rellenar el depósito."

        else ->
            "✅ Nivel de agua suficiente."
    }

    val colorAgua = when {

        !conectado || agua == null ->
            MaterialTheme.colorScheme.onSurface

        agua < 20f ->
            Color(0xFFB3261E)

        agua < 50f ->
            Color(0xFFB36B00)

        else ->
            Color(0xFF2E7D32)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        Text(
            text = "🌱 Monitoreo de planta",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "Datos reales de los sensores",
            style = MaterialTheme.typography.bodySmall
        )

        // Conexion con la WeMos

        OutlinedTextField(
            value = direccionIP,
            onValueChange = { direccionIP = it },
            label = {
                Text("Dirección IP de la WeMos")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                ipConexion = direccionIP.trim()
            },
            enabled = direccionIP.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {

            Text("Conectar con WeMos")
        }

        Text(
            text = mensajeConexion,
            color = if (conectado) {
                Color(0xFF2E7D32)
            } else {
                MaterialTheme.colorScheme.error
            }
        )

        // Temperatura y humedad ambiental

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    text = "🌡️ Temperatura",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = temperaturaReal?.let {
                        "$it °C"
                    } ?: "-- °C",
                    style = MaterialTheme.typography.headlineMedium
                )

                Spacer(Modifier.height(16.dp))

                HorizontalDivider()

                Spacer(Modifier.height(16.dp))

                Text(
                    text = humedadReal?.let {
                        "Humedad ambiental: $it %"
                    } ?: "Humedad ambiental: -- %",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Sensor DHT22",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Humedad del suelo

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    text = "🌱 Humedad del suelo",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = if (estadoSuelo == "Humedo") {
                        "Húmedo"
                    } else {
                        estadoSuelo
                    },
                    color = colorSuelo,
                    style = MaterialTheme.typography.headlineMedium
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = alertaSuelo,
                    color = colorSuelo,
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Sensor de humedad digital",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Nivel de agua

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    text = "💧 Nivel de agua del depósito",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = nivelAguaReal?.let {
                        "${it.toInt()} %"
                    } ?: "-- %",
                    color = colorAgua,
                    style = MaterialTheme.typography.headlineMedium
                )

                Spacer(Modifier.height(12.dp))

                LinearProgressIndicator(
                    progress = {
                        ((nivelAguaReal ?: 0f) / 100f)
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp),
                    color = colorAgua
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = alertaAgua,
                    color = colorAgua,
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Nivel estimado por el sensor",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Proteccion del sistema

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    text = "🛡️ Protección del sistema",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(Modifier.height(12.dp))

                when {

                    !conectado -> {

                        Text(
                            text = "⚠️ Sin comunicación con la WeMos",
                            color = MaterialTheme.colorScheme.error
                        )

                        Text("No se puede verificar el nivel de agua.")
                    }

                    !riegoPermitido -> {

                        Text(
                            text = "🔒 Riego no permitido",
                            color = Color(0xFFB3261E)
                        )

                        Text("Nivel de agua insuficiente.")
                    }

                    else -> {

                        Text(
                            text = "✅ Riego permitido",
                            color = Color(0xFF2E7D32)
                        )

                        Text(
                            "El depósito cumple la condición de nivel mínimo."
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Estado informado por la WeMos. Control físico de la bomba pendiente.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Historial almacenado en SQLite

        Button(
            onClick = {
                val t = temperaturaReal
                val h = humedadReal
                val a = nivelAguaReal
                if (conectado && t != null && h != null && a != null) {
                    try {
                        if (database.guardarLecturaReal(t, h, estadoSuelo, a)) {
                            cantidadLecturas = database.contarLecturas()
                            if (mostrarHistorial) historial = database.obtenerLecturas()
                            mensajeGuardado = "Lectura real guardada correctamente"
                        } else {
                            mensajeGuardado = "No se pudo guardar la lectura"
                        }
                    } catch (e: Exception) {
                        mensajeGuardado = "Error al guardar la lectura"
                    }
                }
            },
            enabled = conectado && temperaturaReal != null &&
                    humedadReal != null && nivelAguaReal != null &&
                    (estadoSuelo.equals("Seco", true) || estadoSuelo.equals("Humedo", true) || estadoSuelo.equals("Húmedo", true)),
            modifier = Modifier.fillMaxWidth()
        ) {

            Text("Guardar lectura")
        }

        Text(
            text = mensajeGuardado.ifBlank { "Guarda los datos actuales de los sensores." },
            style = MaterialTheme.typography.bodySmall
        )

        Text(
            text = "Lecturas guardadas: $cantidadLecturas"
        )

        OutlinedButton(
            onClick = {

                mostrarHistorial = !mostrarHistorial

                if (mostrarHistorial) {

                    historial = database.obtenerLecturas()

                    cantidadLecturas = database.contarLecturas()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {

            Text(
                if (mostrarHistorial) {
                    "Ocultar historial"
                } else {
                    "Ver historial"
                }
            )
        }

        if (mostrarHistorial) {

            Text(
                text = "Historial de sensores",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "Lecturas anteriores y datos reales de la WeMos.",
                style = MaterialTheme.typography.bodySmall
            )

            if (historial.isEmpty()) {

                Text("Todavía no hay lecturas guardadas")

            } else {

                historial.forEach { lectura ->

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {

                            Text(
                                text = "Lectura #${lectura.id}",
                                style = MaterialTheme.typography.titleMedium
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                "Temperatura: ${lectura.temperatura} °C"
                            )

                            Text(
                                "Humedad ambiental: ${lectura.humedadAmbiental} %"
                            )

                            Text(
                                if (lectura.estadoSuelo != null) "Estado del suelo: ${lectura.estadoSuelo}"
                                else lectura.humedadSuelo?.let { "Humedad del suelo: ${it.toInt()} %" }
                                    ?: "Humedad del suelo: No registrada"
                            )

                            Text(if (lectura.origen == "real") "Origen: WeMos (real)" else "Origen: lectura anterior")

                            val aguaGuardada = lectura.nivelAgua

                            Text(
                                text = if (aguaGuardada != null) {

                                    "Nivel de agua: ${aguaGuardada.toInt()} %"

                                } else {

                                    "Nivel de agua: No registrado"
                                }
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = "Fecha: ${lectura.fecha}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
