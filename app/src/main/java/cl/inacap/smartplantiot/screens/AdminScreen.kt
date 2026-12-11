package cl.inacap.smartplantiot.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cl.inacap.smartplantiot.database.DatabaseHelper
import cl.inacap.smartplantiot.database.Usuario

@Composable
fun AdminScreen(esAdministrador: Boolean) {
    if (!esAdministrador) {
        Text("Acceso denegado", modifier = Modifier.padding(24.dp))
        return
    }
    val context = LocalContext.current
    val database = remember(context) { DatabaseHelper(context.applicationContext) }
    var usuarios by remember { mutableStateOf<List<Usuario>>(emptyList()) }
    var usuarioEliminar by remember { mutableStateOf<Usuario?>(null) }
    var usuarioEditar by remember { mutableStateOf<Usuario?>(null) }
    var mostrarFormulario by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf("") }
    var contrasena by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }

    LaunchedEffect(database) { usuarios = database.obtenerUsuarios() }
    DisposableEffect(database) { onDispose { database.close() } }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Administración de usuarios", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("Usuarios registrados: ${usuarios.size}")
        Button(onClick = {
            usuarioEditar = null
            nombre = ""
            contrasena = ""
            error = ""
            mostrarFormulario = true
        }) { Text("Crear usuario") }
        if (mensaje.isNotEmpty()) Text(mensaje)
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(usuarios, key = { it.id }) { usuario ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(usuario.nombre, style = MaterialTheme.typography.titleMedium)
                        Text("Rol: ${usuario.rol}")
                        if (usuario.rol != "administrador") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    usuarioEditar = usuario
                                    nombre = usuario.nombre
                                    contrasena = ""
                                    error = ""
                                    mostrarFormulario = true
                                }) { Text("Editar") }
                                OutlinedButton(onClick = { usuarioEliminar = usuario }) {
                                    Text("Eliminar")
                                }
                            }
                        } else {
                            Text("Cuenta protegida")
                        }
                    }
                }
            }
        }
    }
    if (mostrarFormulario) {
        val editando = usuarioEditar
        AlertDialog(
            onDismissRequest = { mostrarFormulario = false; contrasena = "" },
            title = { Text(if (editando == null) "Crear usuario" else "Editar usuario") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nombre, onValueChange = { nombre = it },
                        label = { Text("Nombre de usuario") }, singleLine = true)
                    OutlinedTextField(value = contrasena, onValueChange = { contrasena = it },
                        label = { Text(if (editando == null) "Contraseña" else "Nueva contraseña") },
                        visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    if (editando != null) Text("Deja la contraseña vacía para conservar la actual.")
                    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val nombreLimpio = nombre.trim()
                    error = when {
                        nombreLimpio.length < 3 || !nombreLimpio.matches(Regex("^[a-zA-Z0-9_]+$")) ->
                            "Usa al menos 3 caracteres: letras, números o guion bajo."
                        (editando == null || contrasena.isNotEmpty()) && contrasena.length < 8 ->
                            "La contraseña debe tener al menos 8 caracteres."
                        else -> ""
                    }
                    if (error.isEmpty()) {
                        val guardado = if (editando == null) {
                            database.registrarUsuario(nombreLimpio, contrasena)
                        } else {
                            database.actualizarUsuario(editando.id, nombreLimpio, contrasena)
                        }
                        if (guardado) {
                            usuarios = database.obtenerUsuarios()
                            mensaje = if (editando == null) "Usuario creado correctamente" else "Usuario actualizado correctamente"
                            mostrarFormulario = false
                            contrasena = ""
                        } else {
                            error = "No se pudo guardar. Comprueba que el nombre no esté registrado."
                        }
                    }
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarFormulario = false; contrasena = "" }) { Text("Cancelar") }
            }
        )
    }
    usuarioEliminar?.let { usuario ->
        AlertDialog(
            onDismissRequest = { usuarioEliminar = null },
            title = { Text("Eliminar usuario") },
            text = { Text("¿Estás segura de eliminar a ${usuario.nombre}?") },
            confirmButton = {
                TextButton(onClick = {
                    mensaje = if (database.eliminarUsuario(usuario.id)) "Usuario eliminado correctamente" else "No se pudo eliminar el usuario"
                    usuarios = database.obtenerUsuarios()
                    usuarioEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { usuarioEliminar = null }) { Text("Cancelar") } }
        )
    }
}
