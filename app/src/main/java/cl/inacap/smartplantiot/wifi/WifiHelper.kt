package cl.inacap.smartplantiot.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class DatosSensores(
    val temperatura: Float,
    val humedadAmbiental: Float,
    val estadoSuelo: String,
    val nivelAgua: Int,
    val lecturaAgua: Int,
    val riegoPermitido: Boolean,
    val bombaActiva: Boolean = false
)

class WifiHelper(private val context: Context) {
    fun wifiConectado(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        return manager.getNetworkCapabilities(network)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    fun comprobarConexion(direccionIP: String): Boolean = obtenerSensores(direccionIP) != null

    private fun solicitar(ip: String, ruta: String): Pair<Int, String> {
        var conexion: HttpURLConnection? = null
        return try {
            conexion = URL("http://${ip.trim()}/${ruta.trimStart('/')}").openConnection() as HttpURLConnection
            conexion.requestMethod = "GET"
            conexion.connectTimeout = 3000
            conexion.readTimeout = 3000
            conexion.instanceFollowRedirects = false
            conexion.useCaches = false
            val codigo = conexion.responseCode
            val stream = if (codigo in 200..299) conexion.inputStream else conexion.errorStream
            codigo to (stream?.bufferedReader()?.use { it.readText() } ?: "")
        } finally {
            conexion?.disconnect()
        }
    }

    fun obtenerSensores(direccionIP: String): DatosSensores? {
        return try {
            val (codigo, respuesta) = solicitar(direccionIP, "sensores")
            if (codigo != 200) return null
            val json = JSONObject(respuesta)
            DatosSensores(
                json.getDouble("temperatura").toFloat(),
                json.getDouble("humedadAmbiental").toFloat(),
                json.getString("estadoSuelo"),
                json.getInt("nivelAgua"),
                json.getInt("lecturaAgua"),
                json.getBoolean("riegoPermitido"),
                json.getBoolean("bombaActiva")
            )
        } catch (e: Exception) { null }
    }

    fun enviarComando(direccionIP: String, comando: String): String {
        return try {
            val (codigo, respuesta) = solicitar(direccionIP, comando)
            if (codigo in 200..299) respuesta else "Error de la WeMos ($codigo): $respuesta"
        } catch (e: Exception) {
            "No se pudo conectar con la WeMos: ${e.message}"
        }
    }
}
