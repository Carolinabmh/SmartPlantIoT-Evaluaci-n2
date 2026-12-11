package cl.inacap.smartplantiot.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Lectura(
    val id: Int,
    val temperatura: Float,
    val humedadAmbiental: Float,
    val humedadSuelo: Float?,
    val fecha: String,
    val nivelAgua: Float? = null,
    val estadoSuelo: String? = null,
    val origen: String = "anterior"
)

data class Usuario(
    val id: Int,
    val nombre: String,
    val rol: String
)

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "smartplant.db", null, 5) {

    private val preferencias = context.getSharedPreferences(
        "seguridad_login",
        Context.MODE_PRIVATE
    )

    private val maxIntentos = 5
    private val tiempoBloqueo = 30_000L

    override fun onCreate(db: SQLiteDatabase) {

        db.execSQL(
            """
            CREATE TABLE usuarios (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                usuario TEXT NOT NULL UNIQUE,
                contrasena_hash TEXT NOT NULL,
                salt TEXT NOT NULL,
                rol TEXT NOT NULL DEFAULT 'usuario'
            )
            """.trimIndent()
        )

        crearTablaLecturas(db)
    }

    private fun crearTablaLecturas(db: SQLiteDatabase) {

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS lecturas (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                temperatura REAL NOT NULL,
                humedad_ambiental REAL NOT NULL,
                humedad_suelo REAL,
                estado_suelo TEXT,
                origen TEXT NOT NULL DEFAULT 'anterior',
                nivel_agua REAL,
                fecha TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {

        if (oldVersion < 2) {
            crearTablaLecturas(db)
        }

        if (oldVersion < 3) {
            db.execSQL(
                "ALTER TABLE usuarios ADD COLUMN rol TEXT NOT NULL DEFAULT 'usuario'"
            )
        }

        // Agregar nivel de agua sin eliminar lecturas anteriores

        if (oldVersion >= 2 && oldVersion < 4) {
            db.execSQL(
                "ALTER TABLE lecturas ADD COLUMN nivel_agua REAL"
            )
        }

        // Migrar las lecturas existentes sin perder datos.
        if (oldVersion >= 2 && oldVersion < 5) {
            db.execSQL("ALTER TABLE lecturas RENAME TO lecturas_anterior")
            crearTablaLecturas(db)
            db.execSQL(
                """
                INSERT INTO lecturas
                    (id, temperatura, humedad_ambiental, humedad_suelo,
                     nivel_agua, fecha, origen)
                SELECT id, temperatura, humedad_ambiental, humedad_suelo,
                       nivel_agua, fecha, 'anterior'
                FROM lecturas_anterior
                """.trimIndent()
            )
            db.execSQL("DROP TABLE lecturas_anterior")
        }
    }

    // Seguridad de contraseñas

    private fun generarHash(
        contrasena: String,
        salt: ByteArray
    ): String {

        val especificacion = PBEKeySpec(
            contrasena.toCharArray(),
            salt,
            120000,
            256
        )

        return try {

            val fabrica = SecretKeyFactory.getInstance(
                "PBKDF2WithHmacSHA256"
            )

            val hash = fabrica.generateSecret(especificacion).encoded

            Base64.encodeToString(hash, Base64.NO_WRAP)

        } finally {
            especificacion.clearPassword()
        }
    }

    // Registro de usuarios

    fun registrarUsuario(
        usuario: String,
        contrasena: String
    ): Boolean {

        val nombre = usuario.trim()

        if (
            nombre.length < 3 ||
            !nombre.matches(Regex("^[a-zA-Z0-9_]+$")) ||
            contrasena.length < 8
        ) {
            return false
        }

        val salt = ByteArray(16)

        SecureRandom().nextBytes(salt)

        val valores = ContentValues().apply {

            put("usuario", nombre)

            put(
                "contrasena_hash",
                generarHash(contrasena, salt)
            )

            put(
                "salt",
                Base64.encodeToString(salt, Base64.NO_WRAP)
            )

            put("rol", "usuario")
        }

        val resultado = writableDatabase.insertWithOnConflict(
            "usuarios",
            null,
            valores,
            SQLiteDatabase.CONFLICT_IGNORE
        )

        return resultado != -1L
    }

    // Validación del inicio de sesión

    fun validarUsuario(
        usuario: String,
        contrasena: String
    ): Boolean {

        if (usuario.isBlank() || contrasena.isBlank()) {
            return false
        }

        if (segundosBloqueo() > 0L) {
            return false
        }

        val cursor = readableDatabase.query(
            "usuarios",
            arrayOf("contrasena_hash", "salt"),
            "usuario = ?",
            arrayOf(usuario.trim()),
            null,
            null,
            null
        )

        cursor.use {

            if (!it.moveToFirst()) {
                return false
            }

            val hashGuardado = it.getString(0)

            val saltGuardado = Base64.decode(
                it.getString(1),
                Base64.NO_WRAP
            )

            val hashIngresado = generarHash(
                contrasena,
                saltGuardado
            )

            return MessageDigest.isEqual(
                Base64.decode(hashGuardado, Base64.NO_WRAP),
                Base64.decode(hashIngresado, Base64.NO_WRAP)
            )
        }
    }

    // Obtener rol del usuario

    fun obtenerRol(usuario: String): String {

        val cursor = readableDatabase.query(
            "usuarios",
            arrayOf("rol"),
            "usuario = ?",
            arrayOf(usuario.trim()),
            null,
            null,
            null
        )

        cursor.use {

            if (it.moveToFirst()) {
                return it.getString(0)
            }
        }

        return "usuario"
    }

    fun existeAdministrador(): Boolean {

        val cursor = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM usuarios WHERE rol = 'administrador'",
            null
        )

        cursor.use {

            if (it.moveToFirst()) {
                return it.getInt(0) > 0
            }
        }

        return false
    }

    // Administración de usuarios

    fun obtenerUsuarios(): List<Usuario> {

        val usuarios = mutableListOf<Usuario>()

        val cursor = readableDatabase.rawQuery(
            "SELECT id, usuario, rol FROM usuarios ORDER BY usuario",
            null
        )

        cursor.use {

            while (it.moveToNext()) {

                usuarios.add(
                    Usuario(
                        id = it.getInt(0),
                        nombre = it.getString(1),
                        rol = it.getString(2)
                    )
                )
            }
        }

        return usuarios
    }

    // Actualizar usuarios normales sin cambiar su rol.
    fun actualizarUsuario(id: Int, usuario: String, contrasena: String = ""): Boolean {
        val nombre = usuario.trim()
        if (nombre.length < 3 || !nombre.matches(Regex("^[a-zA-Z0-9_]+$")) ||
            (contrasena.isNotEmpty() && contrasena.length < 8)) return false

        val valores = ContentValues().apply {
            put("usuario", nombre)
            if (contrasena.isNotEmpty()) {
                val salt = ByteArray(16)
                SecureRandom().nextBytes(salt)
                put("contrasena_hash", generarHash(contrasena, salt))
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            }
        }
        return writableDatabase.updateWithOnConflict(
            "usuarios", valores, "id = ? AND rol != ?",
            arrayOf(id.toString(), "administrador"), SQLiteDatabase.CONFLICT_IGNORE
        ) > 0
    }

    fun eliminarUsuario(id: Int): Boolean {

        return writableDatabase.delete(
            "usuarios",
            "id = ? AND rol != ?",
            arrayOf(id.toString(), "administrador")
        ) > 0
    }

    // Control de intentos fallidos

    fun intentosRestantes(): Int {

        segundosBloqueo()

        return (
                maxIntentos - preferencias.getInt("intentos", 0)
                ).coerceAtLeast(0)
    }

    fun segundosBloqueo(): Long {

        val hasta = preferencias.getLong(
            "bloqueado_hasta",
            0L
        )

        if (hasta == 0L) {
            return 0L
        }

        val restante = hasta - System.currentTimeMillis()

        if (restante <= 0L) {

            reiniciarIntentos()

            return 0L
        }

        return (restante + 999L) / 1000L
    }

    fun registrarIntentoFallido() {

        if (segundosBloqueo() > 0L) {
            return
        }

        val intentos = preferencias.getInt("intentos", 0) + 1

        if (intentos >= maxIntentos) {

            preferencias.edit()
                .putInt("intentos", maxIntentos)
                .putLong(
                    "bloqueado_hasta",
                    System.currentTimeMillis() + tiempoBloqueo
                )
                .apply()

        } else {

            preferencias.edit()
                .putInt("intentos", intentos)
                .apply()
        }
    }

    fun reiniciarIntentos() {

        preferencias.edit()
            .remove("intentos")
            .remove("bloqueado_hasta")
            .apply()
    }

    // Guardar lecturas de los sensores

    fun guardarLectura(
        temperatura: Float,
        humedadAmbiental: Float,
        humedadSuelo: Float,
        nivelAgua: Float? = null
    ): Boolean {

        val valores = ContentValues().apply {

            put("temperatura", temperatura)

            put("humedad_ambiental", humedadAmbiental)

            put("humedad_suelo", humedadSuelo)

            if (nivelAgua != null) {
                put("nivel_agua", nivelAgua)
            } else {
                putNull("nivel_agua")
            }
        }

        return writableDatabase.insert(
            "lecturas",
            null,
            valores
        ) != -1L
    }

    // Guardar datos reales recibidos desde la WeMos.
    fun guardarLecturaReal(
        temperatura: Float,
        humedadAmbiental: Float,
        estadoSuelo: String,
        nivelAgua: Float
    ): Boolean {
        if (!temperatura.isFinite() ||
            humedadAmbiental !in 0f..100f ||
            nivelAgua !in 0f..100f ||
            estadoSuelo.isBlank()) {
            return false
        }

        val valores = ContentValues().apply {
            put("temperatura", temperatura)
            put("humedad_ambiental", humedadAmbiental)
            putNull("humedad_suelo")
            put("estado_suelo", estadoSuelo)
            put("nivel_agua", nivelAgua)
            put("origen", "real")
        }

        return writableDatabase.insert("lecturas", null, valores) != -1L
    }

    fun contarLecturas(): Int {

        val cursor = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM lecturas",
            null
        )

        cursor.use {

            if (it.moveToFirst()) {
                return it.getInt(0)
            }
        }

        return 0
    }

    // Obtener historial de sensores

    fun obtenerLecturas(): List<Lectura> {

        val lecturas = mutableListOf<Lectura>()

        val cursor = readableDatabase.rawQuery(
            """
            SELECT id, temperatura, humedad_ambiental,
                   humedad_suelo, fecha, nivel_agua, estado_suelo, origen
            FROM lecturas
            ORDER BY id DESC
            """.trimIndent(),
            null
        )

        cursor.use {

            while (it.moveToNext()) {

                lecturas.add(
                    Lectura(
                        id = it.getInt(0),
                        temperatura = it.getFloat(1),
                        humedadAmbiental = it.getFloat(2),
                        humedadSuelo = if (it.isNull(3)) null else it.getFloat(3),
                        fecha = it.getString(4),
                        nivelAgua = if (it.isNull(5)) {
                            null
                        } else {
                            it.getFloat(5)
                        },
                        estadoSuelo = if (it.isNull(6)) null else it.getString(6),
                        origen = it.getString(7)
                    )
                )
            }
        }

        return lecturas
    }
}