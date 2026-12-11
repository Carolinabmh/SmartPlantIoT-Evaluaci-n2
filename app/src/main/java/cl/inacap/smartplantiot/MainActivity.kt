package cl.inacap.smartplantiot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import cl.inacap.smartplantiot.screens.LoginScreen
import cl.inacap.smartplantiot.screens.MonitoreoScreen
import cl.inacap.smartplantiot.screens.ActivadorScreen
import cl.inacap.smartplantiot.screens.WifiScreen
import cl.inacap.smartplantiot.screens.AdminScreen
import cl.inacap.smartplantiot.ui.theme.SmartPlantIoTTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {

            SmartPlantIoTTheme {

                // Estado de la sesion

                var sesionIniciada by remember {
                    mutableStateOf(false)
                }

                var rolUsuario by remember {
                    mutableStateOf("usuario")
                }

                var pantallaActual by remember {
                    mutableStateOf("Monitoreo")
                }

                // Estado del riego manual

                var riegoActivado by remember {
                    mutableStateOf(false)
                }

                // Variables de compatibilidad con MonitoreoScreen

                var temperatura by remember {
                    mutableFloatStateOf(0f)
                }

                var humedadAmbiental by remember {
                    mutableFloatStateOf(0f)
                }

                var humedadSuelo by remember {
                    mutableFloatStateOf(0f)
                }

                var nivelAgua by remember {
                    mutableFloatStateOf(0f)
                }

                // Verificar permisos del administrador

                val esAdministrador =
                    sesionIniciada &&
                            rolUsuario == "administrador"

                Scaffold(

                    modifier = Modifier.fillMaxSize(),

                    bottomBar = {

                        if (sesionIniciada) {

                            NavigationBar {

                                // Monitoreo

                                NavigationBarItem(

                                    selected =
                                        pantallaActual == "Monitoreo",

                                    onClick = {
                                        pantallaActual = "Monitoreo"
                                    },

                                    icon = {
                                        Text("🌱")
                                    },

                                    label = {
                                        Text("Monitoreo")
                                    }
                                )

                                // Control manual de riego

                                NavigationBarItem(

                                    selected =
                                        pantallaActual == "Activador",

                                    onClick = {
                                        pantallaActual = "Activador"
                                    },

                                    icon = {
                                        Text("💧")
                                    },

                                    label = {
                                        Text("Activador")
                                    }
                                )

                                // Conexion Wi-Fi

                                NavigationBarItem(

                                    selected =
                                        pantallaActual == "Wi-Fi",

                                    onClick = {
                                        pantallaActual = "Wi-Fi"
                                    },

                                    icon = {
                                        Text("📡")
                                    },

                                    label = {
                                        Text("Wi-Fi")
                                    }
                                )

                                // Administracion de usuarios

                                if (esAdministrador) {

                                    NavigationBarItem(

                                        selected =
                                            pantallaActual == "Admin",

                                        onClick = {
                                            pantallaActual = "Admin"
                                        },

                                        icon = {
                                            Text("⚙️")
                                        },

                                        label = {
                                            Text("Admin")
                                        }
                                    )
                                }
                            }
                        }
                    }

                ) { innerPadding ->

                    Box(

                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)

                    ) {

                        if (!sesionIniciada) {

                            // Inicio de sesion

                            LoginScreen(

                                onLoginSuccess = { rol ->

                                    rolUsuario = rol

                                    sesionIniciada = true

                                    pantallaActual = "Monitoreo"
                                }
                            )

                        } else {

                            when (pantallaActual) {

                                // Monitoreo de sensores reales

                                "Monitoreo" -> MonitoreoScreen(

                                    temperatura = temperatura,

                                    onTemperaturaChange = {
                                        temperatura = it
                                    },

                                    humedadAmbiental =
                                        humedadAmbiental,

                                    humedadSuelo = humedadSuelo,

                                    onHumedadSueloChange = {
                                        humedadSuelo = it
                                    },

                                    nivelAgua = nivelAgua,

                                    onNivelAguaChange = {
                                        nivelAgua = it
                                    }
                                )

                                // Riego exclusivamente manual

                                "Activador" -> ActivadorScreen(

                                    riegoActivado = riegoActivado,

                                    onRiegoChange = {
                                        riegoActivado = it
                                    },

                                    intensidad = 0f,

                                    onIntensidadChange = {},

                                    temperatura = temperatura,

                                    humedadSuelo = humedadSuelo,

                                    nivelAgua = nivelAgua,

                                    modoAutomatico = false,

                                    onModoAutomaticoChange = {},

                                    temperaturaLimite = 30f,

                                    onTemperaturaLimiteChange = {},

                                    duracionRiego = 2f,

                                    onDuracionRiegoChange = {},

                                    cicloCompletado = false
                                )

                                // Conexion con la WeMos

                                "Wi-Fi" -> WifiScreen()

                                // CRUD de usuarios

                                "Admin" -> {

                                    if (esAdministrador) {

                                        AdminScreen(
                                            esAdministrador = true
                                        )

                                    } else {

                                        Text("Acceso denegado")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}