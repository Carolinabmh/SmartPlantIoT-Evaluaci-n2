package cl.inacap.smartplantiot.screens

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.inacap.smartplantiot.wifi.DatosSensores
import cl.inacap.smartplantiot.wifi.WifiHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("UNUSED_PARAMETER")
@Composable
fun ActivadorScreen(
    riegoActivado: Boolean,
    onRiegoChange: (Boolean) -> Unit,
    intensidad: Float,
    onIntensidadChange: (Float) -> Unit,
    temperatura: Float,
    humedadSuelo: Float,
    nivelAgua: Float,
    modoAutomatico: Boolean,
    onModoAutomaticoChange: (Boolean) -> Unit,
    temperaturaLimite: Float,
    onTemperaturaLimiteChange: (Float) -> Unit,
    duracionRiego: Float,
    onDuracionRiegoChange: (Float) -> Unit,
    cicloCompletado: Boolean
) {
    val context = LocalContext.current
    val wifi = remember(context) { WifiHelper(context.applicationContext) }
    val preferencias = remember(context) {
        context.getSharedPreferences("configuracion_riego", Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()
    var ip by remember {
        mutableStateOf(preferencias.getString("direccion_ip", "192.168.1.6")
            .orEmpty().ifBlank { "192.168.1.6" })
    }
    var ipConectada by remember { mutableStateOf<String?>(null) }
    var datos by remember { mutableStateOf<DatosSensores?>(null) }
    var mensaje by remember { mutableStateOf("Conecta con la WeMos") }
    var enviando by remember { mutableStateOf(false) }

    LaunchedEffect(ipConectada, enviando) {
        val destino = ipConectada ?: return@LaunchedEffect
        if (!enviando) {
            while (true) {
                datos = withContext(Dispatchers.IO) { wifi.obtenerSensores(destino) }
                delay(500)
            }
        }
    }

    fun conectar() {
        if (enviando) return
        if (!wifi.wifiConectado()) {
            mensaje = "Conéctate a una red Wi-Fi"
            return
        }
        val destino = ip.trim()
        if (destino.isBlank()) return
        enviando = true
        ipConectada = null
        datos = null
        scope.launch {
            try {
                val lectura = withContext(Dispatchers.IO) { wifi.obtenerSensores(destino) }
                datos = lectura
                if (lectura != null) {
                    ipConectada = destino
                    preferencias.edit().putString("direccion_ip", destino).apply()
                    mensaje = "WeMos conectada"
                } else {
                    mensaje = "No se pudieron obtener los sensores"
                }
            } finally { enviando = false }
        }
    }

    fun controlar(encender: Boolean) {
        val destino = ipConectada ?: return
        if (enviando) return
        enviando = true
        scope.launch {
            try {
                val respuesta = withContext(Dispatchers.IO) {
                    wifi.enviarComando(destino, if (encender) "riego/encender" else "riego/apagar")
                }
                mensaje = respuesta
                datos = withContext(Dispatchers.IO) { wifi.obtenerSensores(destino) }
            } finally { enviando = false }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Control de riego", style = MaterialTheme.typography.headlineMedium)
        Text("SmartPlant IoT - Modo manual")
        OutlinedTextField(
            value = ip,
            onValueChange = { ip = it; ipConectada = null; datos = null; mensaje = "Conecta nuevamente" },
            label = { Text("Dirección IP de la WeMos") },
            singleLine = true,
            enabled = !enviando,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { conectar() }, enabled = !enviando, modifier = Modifier.fillMaxWidth()) {
            Text("Conectar con WeMos")
        }
        Text(mensaje)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sensores reales", style = MaterialTheme.typography.titleMedium)
                val lectura = datos
                if (lectura == null) {
                    Text("Sin lecturas disponibles")
                } else {
                    Text("Temperatura: ${lectura.temperatura} °C")
                    Text("Suelo: ${lectura.estadoSuelo}")
                    Text("Nivel de agua: ${lectura.nivelAgua}%")
                    Text(if (lectura.riegoPermitido) "Riego permitido" else "Riego bloqueado")
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(when (datos?.bombaActiva) {
                    true -> "Bomba encendida"
                    false -> "Bomba apagada"
                    null -> "Estado de la bomba desconocido"
                }, style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = { controlar(true) },
                    enabled = !enviando && datos?.riegoPermitido == true && datos?.bombaActiva == false,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Activar riego") }
                OutlinedButton(
                    onClick = { controlar(false) },
                    enabled = !enviando && ipConectada != null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Detener riego") }
            }
        }
        Text("Protecciones del sistema", style = MaterialTheme.typography.titleMedium)
        Text("• Bloqueo por suelo húmedo\n• Nivel mínimo estimado de agua: 40%\n• Riego máximo: 2 segundos\n• Espera entre riegos: 60 segundos")
    }
}
