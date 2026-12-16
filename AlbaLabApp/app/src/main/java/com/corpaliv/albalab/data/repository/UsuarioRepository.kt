package com.corpaliv.albalab.data.repository

import com.corpaliv.albalab.data.local.UsuarioDao
import com.corpaliv.albalab.data.local.UsuarioEntity
import com.corpaliv.albalab.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/** Resultado de las operaciones de autenticación (sin excepciones para el flujo normal). */
sealed interface ResultadoAuth {
    data class Exito(val correo: String) : ResultadoAuth
    data class Error(val mensaje: String) : ResultadoAuth
}

/**
 * Resultado de pedir un código de recuperación. `codigo` es null cuando el correo no existe:
 * la pantalla muestra el MISMO mensaje en ambos casos para no revelar qué correos están registrados.
 */
data class SolicitudRecuperacion(val correo: String, val codigo: String?)

class UsuarioRepository(
    private val dao: UsuarioDao,
    private val reloj: () -> Long = System::currentTimeMillis,
    private val generarCodigo: () -> String = { "%06d".format(SecureRandom().nextInt(1_000_000)) }
) {

    /** Código pendiente por correo: solo se guarda su hash, con vencimiento e intentos restantes. */
    private data class CodigoPendiente(val hash: String, val expiraEn: Long, val intentosRestantes: Int)

    private val codigos = ConcurrentHashMap<String, CodigoPendiente>()

    fun observar(correo: String): Flow<UsuarioEntity?> = dao.observar(correo)

    suspend fun registrar(nombre: String, correo: String, clave: String): ResultadoAuth =
        withContext(Dispatchers.Default) {
            val correoNormalizado = normalizar(correo)
            val cifrada = PasswordHasher.cifrar(clave)
            val id = dao.insertar(
                UsuarioEntity(
                    correo = correoNormalizado,
                    nombre = nombre.trim(),
                    claveHash = cifrada.hash,
                    claveSal = cifrada.sal
                )
            )
            if (id == -1L) ResultadoAuth.Error("Ya existe una cuenta con ese correo")
            else ResultadoAuth.Exito(correoNormalizado)
        }

    suspend fun iniciarSesion(correo: String, clave: String): ResultadoAuth =
        withContext(Dispatchers.Default) {
            val correoNormalizado = normalizar(correo)
            val usuario = dao.buscar(correoNormalizado)
            // Mismo mensaje para "no existe" y "clave incorrecta": no revela qué correos existen.
            if (usuario != null && PasswordHasher.verificar(clave, usuario.claveHash, usuario.claveSal)) {
                ResultadoAuth.Exito(usuario.correo)
            } else {
                ResultadoAuth.Error("Correo o contraseña incorrectos")
            }
        }

    suspend fun actualizarFoto(correo: String, ruta: String?) = dao.actualizarFoto(correo, ruta)

    // ---------------------------------------------------------------- Modificación de perfil

    suspend fun actualizarNombre(correo: String, nombre: String): ResultadoAuth {
        val filas = dao.actualizarNombre(normalizar(correo), nombre.trim())
        return if (filas > 0) ResultadoAuth.Exito(normalizar(correo))
        else ResultadoAuth.Error("No se encontró la cuenta")
    }

    /** Cambia la contraseña verificando primero la actual. */
    suspend fun cambiarClave(correo: String, actual: String, nueva: String): ResultadoAuth =
        withContext(Dispatchers.Default) {
            val c = normalizar(correo)
            val usuario = dao.buscar(c)
            when {
                usuario == null -> ResultadoAuth.Error("No se encontró la cuenta")
                !PasswordHasher.verificar(actual, usuario.claveHash, usuario.claveSal) ->
                    ResultadoAuth.Error("La contraseña actual no es correcta")
                else -> guardarClave(c, nueva)
            }
        }

    // ---------------------------------------------------------------- Recuperación de contraseña

    /**
     * Genera un código de 6 dígitos válido por [VIGENCIA_CODIGO_MS]. En este MVP el código se entrega
     * con una notificación local (simula el correo que enviaría el backend en producción).
     */
    suspend fun solicitarRecuperacion(correo: String): SolicitudRecuperacion {
        val c = normalizar(correo)
        if (dao.buscar(c) == null) return SolicitudRecuperacion(c, null)
        val codigo = generarCodigo()
        codigos[c] = CodigoPendiente(sha256(codigo), reloj() + VIGENCIA_CODIGO_MS, MAX_INTENTOS)
        return SolicitudRecuperacion(c, codigo)
    }

    /** Valida el código (vigente, con intentos disponibles) y reemplaza la contraseña. */
    suspend fun restablecerClave(correo: String, codigo: String, nueva: String): ResultadoAuth {
        val c = normalizar(correo)
        val pendiente = codigos[c] ?: return ResultadoAuth.Error("Primero solicita un código de recuperación")
        if (reloj() > pendiente.expiraEn) {
            codigos.remove(c)
            return ResultadoAuth.Error("El código venció. Solicita uno nuevo")
        }
        if (!MessageDigest.isEqual(sha256(codigo.trim()).toByteArray(), pendiente.hash.toByteArray())) {
            val restantes = pendiente.intentosRestantes - 1
            return if (restantes <= 0) {
                codigos.remove(c)
                ResultadoAuth.Error("Demasiados intentos. Solicita un código nuevo")
            } else {
                codigos[c] = pendiente.copy(intentosRestantes = restantes)
                ResultadoAuth.Error("Código incorrecto. Te quedan $restantes intentos")
            }
        }
        codigos.remove(c) // un código se usa una sola vez
        return withContext(Dispatchers.Default) { guardarClave(c, nueva) }
    }

    private suspend fun guardarClave(correo: String, nueva: String): ResultadoAuth {
        val cifrada = PasswordHasher.cifrar(nueva)
        val filas = dao.actualizarClave(correo, cifrada.hash, cifrada.sal)
        return if (filas > 0) ResultadoAuth.Exito(correo) else ResultadoAuth.Error("No se encontró la cuenta")
    }

    private fun normalizar(correo: String) = correo.trim().lowercase()

    private fun sha256(texto: String): String =
        MessageDigest.getInstance("SHA-256").digest(texto.toByteArray())
            .joinToString("") { "%02x".format(it) }

    companion object {
        const val VIGENCIA_CODIGO_MS = 10 * 60 * 1000L
        const val MAX_INTENTOS = 3
    }
}
