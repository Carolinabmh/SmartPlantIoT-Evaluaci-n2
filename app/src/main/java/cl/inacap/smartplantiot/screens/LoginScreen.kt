package cl.inacap.smartplantiot.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cl.inacap.smartplantiot.database.DatabaseHelper
import kotlinx.coroutines.delay

@Composable
fun LoginScreen(
    onLoginSuccess: (String) -> Unit
) {
    val context = LocalContext.current

    val database = remember(context) {
        DatabaseHelper(context.applicationContext)
    }

    var usuario by remember { mutableStateOf("") }
    var contrasena by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }

    var segundosRestantes by remember {
        mutableLongStateOf(database.segundosBloqueo())
    }

    var intentosDisponibles by remember {
        mutableIntStateOf(database.intentosRestantes())
    }

    LaunchedEffect(segundosRestantes > 0L) {
        while (segundosRestantes > 0L) {
            delay(1000)
            segundosRestantes = database.segundosBloqueo()
            intentosDisponibles = database.intentosRestantes()
        }
    }

    val bloqueado = segundosRestantes > 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "🌱 SmartPlant IoT",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(Modifier.height(12.dp))

        Text("Monitorea y cuida tus plantas")

        Spacer(Modifier.height(32.dp))

        OutlinedTextField(
            value = usuario,
            onValueChange = { usuario = it },
            label = { Text("Usuario") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = contrasena,
            onValueChange = { contrasena = it },
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                segundosRestantes = database.segundosBloqueo()

                mensaje = when {
                    segundosRestantes > 0L ->
                        "Acceso bloqueado temporalmente"

                    usuario.isBlank() || contrasena.isBlank() ->
                        "Debes ingresar usuario y contraseña"

                    database.validarUsuario(
                        usuario.trim(),
                        contrasena
                    ) -> {
                        database.reiniciarIntentos()
                        intentosDisponibles = 5

                        val rol = database.obtenerRol(usuario)

                        contrasena = ""
                        onLoginSuccess(rol)
                        ""
                    }

                    else -> {
                        database.registrarIntentoFallido()

                        segundosRestantes = database.segundosBloqueo()
                        intentosDisponibles = database.intentosRestantes()

                        if (segundosRestantes > 0L) {
                            "Demasiados intentos. Bloqueado durante 30 segundos."
                        } else {
                            "Usuario o contraseña incorrectos. Intentos restantes: $intentosDisponibles"
                        }
                    }
                }
            },
            enabled = !bloqueado,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Iniciar sesión")
        }

        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = {
                mensaje = when {
                    usuario.isBlank() || contrasena.isBlank() ->
                        "Debes ingresar usuario y contraseña"

                    usuario.trim().length < 3 ->
                        "El usuario debe tener al menos 3 caracteres"

                    !usuario.trim().matches(
                        Regex("^[a-zA-Z0-9_]+$")
                    ) ->
                        "El usuario solo puede contener letras, números y guion bajo"

                    contrasena.length < 8 ->
                        "La contraseña debe tener al menos 8 caracteres"

                    database.registrarUsuario(
                        usuario.trim(),
                        contrasena
                    ) -> {
                        contrasena = ""
                        "Cuenta creada correctamente. Ahora puedes iniciar sesión."
                    }

                    else ->
                        "No se pudo registrar. El usuario puede existir."
                }
            },
            enabled = !bloqueado,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Crear cuenta")
        }

        Spacer(Modifier.height(16.dp))

        if (bloqueado) {
            Text(
                "🔒 Acceso bloqueado: $segundosRestantes segundos",
                color = MaterialTheme.colorScheme.error
            )
        } else {
            Text(
                "Intentos disponibles: $intentosDisponibles",
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (mensaje.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(mensaje)
        }
    }
}
