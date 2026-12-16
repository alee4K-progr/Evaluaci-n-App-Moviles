package com.corpaliv.albalab

import com.corpaliv.albalab.data.repository.ResultadoAuth
import com.corpaliv.albalab.data.repository.UsuarioRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Recuperación de contraseña y modificación de perfil en el repositorio de usuarios. */
class CuentaRepositoryTest {
    private val dao = FakeUsuarioDao()
    private var ahora = 1_000_000L
    private val repo = UsuarioRepository(dao, reloj = { ahora }, generarCodigo = { "123456" })

    private fun conCuenta() = runBlocking { repo.registrar("Ana Prueba", "ana@example.cl", "Clave1234") }

    // ------------------------------------------------------------ Recuperación

    @Test
    fun correo_inexistente_no_genera_codigo() = runBlocking {
        val r = repo.solicitarRecuperacion("nadie@example.cl")
        assertNull(r.codigo)
    }

    @Test
    fun codigo_correcto_cambia_la_clave_y_la_anterior_deja_de_servir() = runBlocking {
        conCuenta()
        assertEquals("123456", repo.solicitarRecuperacion(" ANA@example.cl ").codigo)
        assertEquals(ResultadoAuth.Exito("ana@example.cl"), repo.restablecerClave("ana@example.cl", "123456", "NuevaClave9"))
        assertTrue(repo.iniciarSesion("ana@example.cl", "Clave1234") is ResultadoAuth.Error)
        assertEquals(ResultadoAuth.Exito("ana@example.cl"), repo.iniciarSesion("ana@example.cl", "NuevaClave9"))
    }

    @Test
    fun el_codigo_se_usa_una_sola_vez() = runBlocking {
        conCuenta()
        repo.solicitarRecuperacion("ana@example.cl")
        repo.restablecerClave("ana@example.cl", "123456", "NuevaClave9")
        assertTrue(repo.restablecerClave("ana@example.cl", "123456", "OtraClave9") is ResultadoAuth.Error)
    }

    @Test
    fun sin_solicitar_codigo_no_se_puede_restablecer() = runBlocking {
        conCuenta()
        val r = repo.restablecerClave("ana@example.cl", "123456", "NuevaClave9") as ResultadoAuth.Error
        assertTrue(r.mensaje.contains("solicita"))
    }

    @Test
    fun el_codigo_vence_a_los_diez_minutos() = runBlocking {
        conCuenta()
        repo.solicitarRecuperacion("ana@example.cl")
        ahora += UsuarioRepository.VIGENCIA_CODIGO_MS + 1
        val r = repo.restablecerClave("ana@example.cl", "123456", "NuevaClave9") as ResultadoAuth.Error
        assertTrue(r.mensaje.contains("venció"))
    }

    @Test
    fun tres_codigos_incorrectos_invalidan_la_solicitud() = runBlocking {
        conCuenta()
        repo.solicitarRecuperacion("ana@example.cl")
        val primero = repo.restablecerClave("ana@example.cl", "000000", "NuevaClave9") as ResultadoAuth.Error
        assertTrue(primero.mensaje.contains("2 intentos"))
        repo.restablecerClave("ana@example.cl", "000000", "NuevaClave9")
        val tercero = repo.restablecerClave("ana@example.cl", "000000", "NuevaClave9") as ResultadoAuth.Error
        assertTrue(tercero.mensaje.contains("Demasiados"))
        // Aunque ahora se use el código correcto, ya no sirve: hay que pedir otro.
        assertTrue(repo.restablecerClave("ana@example.cl", "123456", "NuevaClave9") is ResultadoAuth.Error)
    }

    // ------------------------------------------------------------ Modificación de perfil

    @Test
    fun actualizar_nombre_se_refleja_en_la_cuenta() = runBlocking {
        conCuenta()
        assertTrue(repo.actualizarNombre("ana@example.cl", "  Ana María ") is ResultadoAuth.Exito)
        assertEquals("Ana María", repo.observar("ana@example.cl").first()!!.nombre)
        assertTrue(repo.actualizarNombre("nadie@example.cl", "X") is ResultadoAuth.Error)
    }

    @Test
    fun cambiar_clave_exige_la_clave_actual() = runBlocking {
        conCuenta()
        val mala = repo.cambiarClave("ana@example.cl", "Incorrecta1", "NuevaClave9") as ResultadoAuth.Error
        assertTrue(mala.mensaje.contains("actual"))
        assertTrue(repo.cambiarClave("ana@example.cl", "Clave1234", "NuevaClave9") is ResultadoAuth.Exito)
        assertTrue(repo.iniciarSesion("ana@example.cl", "NuevaClave9") is ResultadoAuth.Exito)
        assertTrue(repo.cambiarClave("nadie@example.cl", "Clave1234", "NuevaClave9") is ResultadoAuth.Error)
    }
}
