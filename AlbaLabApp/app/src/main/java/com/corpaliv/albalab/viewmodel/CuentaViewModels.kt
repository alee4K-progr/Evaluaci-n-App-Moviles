package com.corpaliv.albalab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.corpaliv.albalab.data.repository.ResultadoAuth
import com.corpaliv.albalab.data.repository.UsuarioRepository
import com.corpaliv.albalab.domain.validation.Validadores
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// =================================================================== Recuperación de contraseña

enum class PasoRecuperacion { CORREO, CODIGO, LISTO }

enum class CampoRecuperacion { CORREO, CODIGO, CLAVE, CONFIRMACION }

data class RecuperacionUiState(
    val paso: PasoRecuperacion = PasoRecuperacion.CORREO,
    val correo: String = "",
    val codigo: String = "",
    val clave: String = "",
    val confirmacion: String = "",
    val mostrarClave: Boolean = false,
    val tocados: Set<CampoRecuperacion> = emptySet(),
    val intentoEnvio: Boolean = false,
    val cargando: Boolean = false,
    val errorGeneral: String? = null
) {
    fun error(campo: CampoRecuperacion): String? = when (campo) {
        CampoRecuperacion.CORREO -> Validadores.correo(correo)
        CampoRecuperacion.CODIGO -> Validadores.codigoRecuperacion(codigo)
        CampoRecuperacion.CLAVE -> Validadores.claveNueva(clave)
        CampoRecuperacion.CONFIRMACION -> Validadores.confirmarClave(clave, confirmacion)
    }

    fun mostrarError(campo: CampoRecuperacion): Boolean = intentoEnvio || campo in tocados

    /** En el paso 1 solo se valida el correo; en el paso 2, código y nueva contraseña. */
    val pasoValido: Boolean
        get() = when (paso) {
            PasoRecuperacion.CORREO -> error(CampoRecuperacion.CORREO) == null
            PasoRecuperacion.CODIGO -> listOf(
                CampoRecuperacion.CODIGO, CampoRecuperacion.CLAVE, CampoRecuperacion.CONFIRMACION
            ).all { error(it) == null }
            PasoRecuperacion.LISTO -> true
        }
}

/**
 * Recuperación de contraseña en 2 pasos:
 * 1) el usuario indica su correo y recibe un código de 6 dígitos (notificación local);
 * 2) ingresa el código y su nueva contraseña.
 */
class RecuperarClaveViewModel(private val usuarios: UsuarioRepository) : ViewModel() {

    private val _estado = MutableStateFlow(RecuperacionUiState())
    val estado: StateFlow<RecuperacionUiState> = _estado

    private val _eventos = Channel<EventoUi>(Channel.BUFFERED)
    val eventos: Flow<EventoUi> = _eventos.receiveAsFlow()

    fun cambiarCorreo(v: String) = _estado.update {
        it.copy(correo = v, tocados = it.tocados + CampoRecuperacion.CORREO, errorGeneral = null)
    }
    fun cambiarCodigo(v: String) = _estado.update {
        it.copy(codigo = v.filter(Char::isDigit).take(6), tocados = it.tocados + CampoRecuperacion.CODIGO, errorGeneral = null)
    }
    fun cambiarClave(v: String) = _estado.update {
        it.copy(clave = v, tocados = it.tocados + CampoRecuperacion.CLAVE, errorGeneral = null)
    }
    fun cambiarConfirmacion(v: String) = _estado.update {
        it.copy(confirmacion = v, tocados = it.tocados + CampoRecuperacion.CONFIRMACION, errorGeneral = null)
    }
    fun tocar(campo: CampoRecuperacion) = _estado.update { it.copy(tocados = it.tocados + campo) }
    fun alternarClave() = _estado.update { it.copy(mostrarClave = !it.mostrarClave) }

    /** Paso 1: pide el código. El mensaje es el mismo exista o no el correo. */
    fun solicitarCodigo() {
        val actual = _estado.value
        if (actual.cargando) return
        _estado.update { it.copy(intentoEnvio = true) }
        if (!actual.pasoValido) {
            _eventos.trySend(EventoUi.VibrarError)
            return
        }
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true) }
            val r = usuarios.solicitarRecuperacion(actual.correo)
            r.codigo?.let { _eventos.trySend(EventoUi.NotificarCodigoRecuperacion(it)) }
            _eventos.trySend(EventoUi.Mensaje("Si el correo está registrado, recibirás un código de 6 dígitos"))
            _estado.update {
                it.copy(cargando = false, paso = PasoRecuperacion.CODIGO, intentoEnvio = false, tocados = emptySet())
            }
        }
    }

    /** Paso 2: valida el código y guarda la nueva contraseña. */
    fun restablecer() {
        val actual = _estado.value
        if (actual.cargando) return
        _estado.update { it.copy(intentoEnvio = true) }
        if (!actual.pasoValido) {
            _eventos.trySend(EventoUi.VibrarError)
            return
        }
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, errorGeneral = null) }
            when (val r = usuarios.restablecerClave(actual.correo, actual.codigo, actual.clave)) {
                is ResultadoAuth.Exito -> {
                    _estado.update { RecuperacionUiState(paso = PasoRecuperacion.LISTO, correo = it.correo) }
                    _eventos.trySend(EventoUi.VibrarExito)
                }
                is ResultadoAuth.Error -> {
                    _estado.update { it.copy(cargando = false, errorGeneral = r.mensaje) }
                    _eventos.trySend(EventoUi.VibrarError)
                }
            }
        }
    }

    /** Volver a pedir un código (por ejemplo si venció). */
    fun volverAlCorreo() = _estado.update { RecuperacionUiState(correo = it.correo) }

    fun reiniciar() {
        _estado.value = RecuperacionUiState()
    }
}

// =================================================================== Modificación de perfil

enum class CampoPerfil { NOMBRE, CLAVE_ACTUAL, CLAVE_NUEVA, CONFIRMACION }

data class EditarPerfilUiState(
    val correo: String = "",
    val nombre: String = "",
    val claveActual: String = "",
    val claveNueva: String = "",
    val confirmacion: String = "",
    val mostrarClave: Boolean = false,
    val tocados: Set<CampoPerfil> = emptySet(),
    val intentoNombre: Boolean = false,
    val intentoClave: Boolean = false,
    val guardandoNombre: Boolean = false,
    val guardandoClave: Boolean = false,
    val errorClave: String? = null
) {
    fun error(campo: CampoPerfil): String? = when (campo) {
        CampoPerfil.NOMBRE -> Validadores.nombre(nombre)
        CampoPerfil.CLAVE_ACTUAL -> Validadores.claveIngreso(claveActual)
        CampoPerfil.CLAVE_NUEVA -> Validadores.claveNueva(claveNueva)
            ?: Validadores.claveDistinta(claveActual, claveNueva)
        CampoPerfil.CONFIRMACION -> Validadores.confirmarClave(claveNueva, confirmacion)
    }

    fun mostrarError(campo: CampoPerfil): Boolean = campo in tocados ||
        (campo == CampoPerfil.NOMBRE && intentoNombre) || (campo != CampoPerfil.NOMBRE && intentoClave)

    val nombreValido: Boolean get() = error(CampoPerfil.NOMBRE) == null
    val claveValida: Boolean
        get() = listOf(CampoPerfil.CLAVE_ACTUAL, CampoPerfil.CLAVE_NUEVA, CampoPerfil.CONFIRMACION).all { error(it) == null }
}

/** Edita el nombre y la contraseña de la cuenta local (Room). */
class EditarPerfilViewModel(private val usuarios: UsuarioRepository) : ViewModel() {

    private val _estado = MutableStateFlow(EditarPerfilUiState())
    val estado: StateFlow<EditarPerfilUiState> = _estado

    private val _eventos = Channel<EventoUi>(Channel.BUFFERED)
    val eventos: Flow<EventoUi> = _eventos.receiveAsFlow()

    /** Carga los datos actuales una sola vez (no pisa lo que el usuario ya escribió). */
    fun cargar(correo: String, nombre: String) {
        if (_estado.value.correo == correo) return
        _estado.value = EditarPerfilUiState(correo = correo, nombre = nombre)
    }

    fun cambiarNombre(v: String) = _estado.update { it.copy(nombre = v, tocados = it.tocados + CampoPerfil.NOMBRE) }
    fun cambiarClaveActual(v: String) = _estado.update {
        it.copy(claveActual = v, tocados = it.tocados + CampoPerfil.CLAVE_ACTUAL, errorClave = null)
    }
    fun cambiarClaveNueva(v: String) = _estado.update {
        it.copy(claveNueva = v, tocados = it.tocados + CampoPerfil.CLAVE_NUEVA, errorClave = null)
    }
    fun cambiarConfirmacion(v: String) = _estado.update {
        it.copy(confirmacion = v, tocados = it.tocados + CampoPerfil.CONFIRMACION, errorClave = null)
    }
    fun tocar(campo: CampoPerfil) = _estado.update { it.copy(tocados = it.tocados + campo) }
    fun alternarClave() = _estado.update { it.copy(mostrarClave = !it.mostrarClave) }

    fun guardarNombre() {
        val actual = _estado.value
        if (actual.guardandoNombre || actual.correo.isEmpty()) return
        _estado.update { it.copy(intentoNombre = true) }
        if (!actual.nombreValido) {
            _eventos.trySend(EventoUi.VibrarError)
            return
        }
        viewModelScope.launch {
            _estado.update { it.copy(guardandoNombre = true) }
            val r = usuarios.actualizarNombre(actual.correo, actual.nombre)
            _estado.update { it.copy(guardandoNombre = false) }
            when (r) {
                is ResultadoAuth.Exito -> {
                    _eventos.trySend(EventoUi.VibrarExito)
                    _eventos.trySend(EventoUi.Mensaje("Nombre actualizado"))
                }
                is ResultadoAuth.Error -> {
                    _eventos.trySend(EventoUi.VibrarError)
                    _eventos.trySend(EventoUi.Mensaje(r.mensaje))
                }
            }
        }
    }

    fun guardarClave() {
        val actual = _estado.value
        if (actual.guardandoClave || actual.correo.isEmpty()) return
        _estado.update { it.copy(intentoClave = true) }
        if (!actual.claveValida) {
            _eventos.trySend(EventoUi.VibrarError)
            return
        }
        viewModelScope.launch {
            _estado.update { it.copy(guardandoClave = true, errorClave = null) }
            when (val r = usuarios.cambiarClave(actual.correo, actual.claveActual, actual.claveNueva)) {
                is ResultadoAuth.Exito -> {
                    _estado.update {
                        it.copy(
                            guardandoClave = false, claveActual = "", claveNueva = "", confirmacion = "",
                            intentoClave = false, tocados = it.tocados - setOf(
                                CampoPerfil.CLAVE_ACTUAL, CampoPerfil.CLAVE_NUEVA, CampoPerfil.CONFIRMACION
                            )
                        )
                    }
                    _eventos.trySend(EventoUi.VibrarExito)
                    _eventos.trySend(EventoUi.Mensaje("Contraseña actualizada"))
                }
                is ResultadoAuth.Error -> {
                    _estado.update { it.copy(guardandoClave = false, errorClave = r.mensaje) }
                    _eventos.trySend(EventoUi.VibrarError)
                }
            }
        }
    }
}
