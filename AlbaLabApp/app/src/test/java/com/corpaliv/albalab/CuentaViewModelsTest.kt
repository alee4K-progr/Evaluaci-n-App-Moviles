package com.corpaliv.albalab

import com.corpaliv.albalab.data.repository.UsuarioRepository
import com.corpaliv.albalab.domain.validation.Validadores
import com.corpaliv.albalab.viewmodel.CampoPerfil
import com.corpaliv.albalab.viewmodel.CampoRecuperacion
import com.corpaliv.albalab.viewmodel.EditarPerfilViewModel
import com.corpaliv.albalab.viewmodel.EventoUi
import com.corpaliv.albalab.viewmodel.PasoRecuperacion
import com.corpaliv.albalab.viewmodel.RecuperarClaveViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CuentaViewModelsTest {

    private val dao = FakeUsuarioDao()
    private val repo = UsuarioRepository(dao, generarCodigo = { "654321" })

    @Before
    fun prepararMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun limpiarMain() = Dispatchers.resetMain()

    /** El hash de la clave se calcula en Dispatchers.Default (otro hilo): se espera el resultado. */
    private inline fun esperar(descripcion: String, condicion: () -> Boolean) {
        val limite = System.currentTimeMillis() + 10_000
        while (!condicion()) {
            if (System.currentTimeMillis() > limite) throw AssertionError("Tiempo agotado esperando: $descripcion")
            Thread.sleep(10)
        }
    }

    private fun conCuenta() = runBlocking { repo.registrar("Ana Prueba", "ana@example.cl", "Clave1234") }

    // ------------------------------------------------------------ Validadores nuevos

    @Test
    fun validador_de_codigo_exige_seis_digitos() {
        assertNotNull(Validadores.codigoRecuperacion(""))
        assertNotNull(Validadores.codigoRecuperacion("12345"))
        assertNotNull(Validadores.codigoRecuperacion("12a456"))
        assertNull(Validadores.codigoRecuperacion("123456"))
    }

    @Test
    fun la_clave_nueva_debe_ser_distinta_de_la_actual() {
        assertNotNull(Validadores.claveDistinta("Clave1234", "Clave1234"))
        assertNull(Validadores.claveDistinta("Clave1234", "Otra12345"))
        assertNull(Validadores.claveDistinta("Clave1234", ""))
    }

    // ------------------------------------------------------------ Recuperación

    @Test
    fun correo_invalido_no_avanza_de_paso() {
        val vm = RecuperarClaveViewModel(repo)
        vm.cambiarCorreo("no-es-correo")
        vm.solicitarCodigo()
        assertEquals(PasoRecuperacion.CORREO, vm.estado.value.paso)
        assertTrue(vm.estado.value.mostrarError(CampoRecuperacion.CORREO))
    }

    @Test
    fun flujo_completo_de_recuperacion() = runBlocking {
        conCuenta()
        val vm = RecuperarClaveViewModel(repo)
        vm.cambiarCorreo("ana@example.cl")
        vm.solicitarCodigo()
        assertEquals(PasoRecuperacion.CODIGO, vm.estado.value.paso)
        assertEquals(EventoUi.NotificarCodigoRecuperacion("654321"), vm.eventos.first())

        vm.cambiarCodigo("65a43-21") // solo se aceptan dígitos
        assertEquals("654321", vm.estado.value.codigo)
        vm.cambiarClave("NuevaClave9")
        vm.cambiarConfirmacion("NuevaClave9")
        vm.restablecer()
        esperar("paso LISTO") { vm.estado.value.paso == PasoRecuperacion.LISTO }
        assertTrue(repo.iniciarSesion("ana@example.cl", "NuevaClave9") is com.corpaliv.albalab.data.repository.ResultadoAuth.Exito)
    }

    @Test
    fun correo_no_registrado_avanza_igual_pero_sin_codigo() = runBlocking {
        val vm = RecuperarClaveViewModel(repo)
        vm.cambiarCorreo("nadie@example.cl")
        vm.solicitarCodigo()
        // Mismo comportamiento visible: no revela si el correo existe.
        assertEquals(PasoRecuperacion.CODIGO, vm.estado.value.paso)
        assertTrue(vm.eventos.first() is EventoUi.Mensaje)
    }

    @Test
    fun codigo_incorrecto_muestra_error_general() {
        conCuenta()
        val vm = RecuperarClaveViewModel(repo)
        vm.cambiarCorreo("ana@example.cl")
        vm.solicitarCodigo()
        vm.cambiarCodigo("111111")
        vm.cambiarClave("NuevaClave9")
        vm.cambiarConfirmacion("NuevaClave9")
        vm.restablecer()
        esperar("error") { vm.estado.value.errorGeneral != null }
        assertEquals(PasoRecuperacion.CODIGO, vm.estado.value.paso)
        assertFalse(vm.estado.value.cargando)
    }

    @Test
    fun volver_al_correo_y_reiniciar() {
        val vm = RecuperarClaveViewModel(repo)
        vm.cambiarCorreo("ana@example.cl")
        vm.solicitarCodigo()
        vm.volverAlCorreo()
        assertEquals(PasoRecuperacion.CORREO, vm.estado.value.paso)
        assertEquals("ana@example.cl", vm.estado.value.correo)
        vm.alternarClave()
        assertTrue(vm.estado.value.mostrarClave)
        vm.reiniciar()
        assertEquals("", vm.estado.value.correo)
    }

    // ------------------------------------------------------------ Editar perfil

    @Test
    fun guardar_nombre_valido_actualiza_la_cuenta() = runBlocking {
        conCuenta()
        val vm = EditarPerfilViewModel(repo)
        vm.cargar("ana@example.cl", "Ana Prueba")
        vm.cambiarNombre("Ana María")
        vm.guardarNombre()
        esperar("nombre guardado") { !vm.estado.value.guardandoNombre && dao.buscar("ana@example.cl")?.nombre == "Ana María" }
        assertEquals("Ana María", dao.buscar("ana@example.cl")!!.nombre)
    }

    @Test
    fun nombre_invalido_no_se_guarda() = runBlocking {
        conCuenta()
        val vm = EditarPerfilViewModel(repo)
        vm.cargar("ana@example.cl", "Ana Prueba")
        vm.cambiarNombre("A1")
        vm.guardarNombre()
        assertEquals(EventoUi.VibrarError, vm.eventos.first())
        assertTrue(vm.estado.value.mostrarError(CampoPerfil.NOMBRE))
        assertEquals("Ana Prueba", dao.buscar("ana@example.cl")!!.nombre)
    }

    @Test
    fun cargar_no_pisa_lo_escrito_para_el_mismo_usuario() {
        val vm = EditarPerfilViewModel(repo)
        vm.cargar("ana@example.cl", "Ana Prueba")
        vm.cambiarNombre("Ana Editada")
        vm.cargar("ana@example.cl", "Ana Prueba")
        assertEquals("Ana Editada", vm.estado.value.nombre)
    }

    @Test
    fun cambiar_clave_con_actual_incorrecta_muestra_error() {
        conCuenta()
        val vm = EditarPerfilViewModel(repo)
        vm.cargar("ana@example.cl", "Ana Prueba")
        vm.cambiarClaveActual("Incorrecta1")
        vm.cambiarClaveNueva("NuevaClave9")
        vm.cambiarConfirmacion("NuevaClave9")
        vm.guardarClave()
        esperar("error de clave") { vm.estado.value.errorClave != null }
        assertFalse(vm.estado.value.guardandoClave)
    }

    @Test
    fun cambiar_clave_correcta_limpia_el_formulario() {
        conCuenta()
        val vm = EditarPerfilViewModel(repo)
        vm.cargar("ana@example.cl", "Ana Prueba")
        vm.cambiarClaveActual("Clave1234")
        vm.cambiarClaveNueva("NuevaClave9")
        vm.cambiarConfirmacion("NuevaClave9")
        vm.alternarClave()
        vm.guardarClave()
        esperar("clave guardada") { !vm.estado.value.guardandoClave && vm.estado.value.claveActual.isEmpty() }
        assertNull(vm.estado.value.errorClave)
        assertTrue(runBlocking { repo.iniciarSesion("ana@example.cl", "NuevaClave9") } is com.corpaliv.albalab.data.repository.ResultadoAuth.Exito)
    }

    @Test
    fun clave_nueva_igual_a_la_actual_no_se_envia() = runBlocking {
        conCuenta()
        val vm = EditarPerfilViewModel(repo)
        vm.cargar("ana@example.cl", "Ana Prueba")
        vm.cambiarClaveActual("Clave1234")
        vm.cambiarClaveNueva("Clave1234")
        vm.cambiarConfirmacion("Clave1234")
        vm.guardarClave()
        assertEquals(EventoUi.VibrarError, vm.eventos.first())
        assertNotNull(vm.estado.value.error(CampoPerfil.CLAVE_NUEVA))
    }
}
