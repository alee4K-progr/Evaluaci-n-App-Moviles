package com.corpaliv.albalab.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.corpaliv.albalab.data.local.UsuarioEntity
import com.corpaliv.albalab.ui.components.BotonPrincipal
import com.corpaliv.albalab.ui.components.BotonSecundario
import com.corpaliv.albalab.ui.components.CampoValidado
import com.corpaliv.albalab.ui.components.ContenedorPantalla
import com.corpaliv.albalab.ui.components.RecolectarEventos
import com.corpaliv.albalab.viewmodel.CampoPerfil
import com.corpaliv.albalab.viewmodel.CampoRecuperacion
import com.corpaliv.albalab.viewmodel.EditarPerfilViewModel
import com.corpaliv.albalab.viewmodel.Fabrica
import com.corpaliv.albalab.viewmodel.PasoRecuperacion
import com.corpaliv.albalab.viewmodel.RecuperarClaveViewModel

/**
 * Recuperación de contraseña (requisito mínimo del EFT).
 * Los pasos cambian con una animación de deslizamiento (AnimatedContent).
 */
@Composable
fun RecuperarClaveScreen(
    snackbar: SnackbarHostState,
    onVolver: () -> Unit,
    vm: RecuperarClaveViewModel = viewModel(factory = Fabrica.instancia)
) {
    RecolectarEventos(vm.eventos, snackbar)
    val estado by vm.estado.collectAsStateWithLifecycle()

    ContenedorPantalla {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Recuperar contraseña",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = when (estado.paso) {
                    PasoRecuperacion.CORREO -> "Paso 1 de 2: indica el correo de tu cuenta."
                    PasoRecuperacion.CODIGO -> "Paso 2 de 2: ingresa el código y tu nueva contraseña."
                    PasoRecuperacion.LISTO -> "¡Listo!"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        BannerError(estado.errorGeneral)

        AnimatedContent(
            targetState = estado.paso,
            transitionSpec = {
                (slideInHorizontally(tween(300)) { it / 3 } + fadeIn(tween(300))) togetherWith
                    (slideOutHorizontally(tween(300)) { -it / 3 } + fadeOut(tween(200)))
            },
            label = "pasoRecuperacion"
        ) { paso ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (paso) {
                    PasoRecuperacion.CORREO -> {
                        CampoValidado(
                            valor = estado.correo,
                            onValorChange = vm::cambiarCorreo,
                            etiqueta = "Correo electrónico",
                            iconoInicial = Icons.Filled.Email,
                            error = estado.error(CampoRecuperacion.CORREO),
                            mostrarError = estado.mostrarError(CampoRecuperacion.CORREO),
                            teclado = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                            onPerderFoco = { vm.tocar(CampoRecuperacion.CORREO) },
                            onListo = vm::solicitarCodigo
                        )
                        BotonPrincipal(
                            texto = "Enviar código",
                            icono = Icons.Filled.Key,
                            cargando = estado.cargando,
                            onClick = vm::solicitarCodigo
                        )
                    }

                    PasoRecuperacion.CODIGO -> {
                        Text(
                            text = "El código llega como notificación y vence en 10 minutos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        CampoValidado(
                            valor = estado.codigo,
                            onValorChange = vm::cambiarCodigo,
                            etiqueta = "Código de 6 dígitos",
                            iconoInicial = Icons.Filled.Key,
                            error = estado.error(CampoRecuperacion.CODIGO),
                            mostrarError = estado.mostrarError(CampoRecuperacion.CODIGO),
                            teclado = KeyboardType.NumberPassword,
                            maxCaracteres = 6,
                            onPerderFoco = { vm.tocar(CampoRecuperacion.CODIGO) }
                        )
                        CampoValidado(
                            valor = estado.clave,
                            onValorChange = vm::cambiarClave,
                            etiqueta = "Nueva contraseña",
                            iconoInicial = Icons.Filled.Lock,
                            error = estado.error(CampoRecuperacion.CLAVE),
                            mostrarError = estado.mostrarError(CampoRecuperacion.CLAVE),
                            ayuda = "Mínimo 8 caracteres, con mayúscula, minúscula y número",
                            esClave = true,
                            claveVisible = estado.mostrarClave,
                            onAlternarClave = vm::alternarClave,
                            onPerderFoco = { vm.tocar(CampoRecuperacion.CLAVE) }
                        )
                        CampoValidado(
                            valor = estado.confirmacion,
                            onValorChange = vm::cambiarConfirmacion,
                            etiqueta = "Repite la nueva contraseña",
                            iconoInicial = Icons.Filled.Lock,
                            error = estado.error(CampoRecuperacion.CONFIRMACION),
                            mostrarError = estado.mostrarError(CampoRecuperacion.CONFIRMACION),
                            esClave = true,
                            claveVisible = estado.mostrarClave,
                            onAlternarClave = vm::alternarClave,
                            imeAction = ImeAction.Done,
                            onPerderFoco = { vm.tocar(CampoRecuperacion.CONFIRMACION) },
                            onListo = vm::restablecer
                        )
                        BotonPrincipal(
                            texto = "Cambiar contraseña",
                            icono = Icons.Filled.LockReset,
                            cargando = estado.cargando,
                            onClick = vm::restablecer
                        )
                        TextButton(onClick = vm::volverAlCorreo, modifier = Modifier.fillMaxWidth()) {
                            Text("Pedir un código nuevo")
                        }
                    }

                    PasoRecuperacion.LISTO -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(72.dp)
                            )
                            Text(
                                text = "Tu contraseña se cambió. Ya puedes ingresar con la nueva.",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                        BotonPrincipal(
                            texto = "Volver a ingresar",
                            onClick = {
                                vm.reiniciar()
                                onVolver()
                            }
                        )
                    }
                }
            }
        }

        if (estado.paso != PasoRecuperacion.LISTO) {
            BotonSecundario(
                texto = "Volver al inicio de sesión",
                onClick = {
                    vm.reiniciar()
                    onVolver()
                }
            )
        }
    }
}

/** Modificación de perfil (requisito mínimo del EFT): nombre y contraseña de la cuenta local. */
@Composable
fun EditarPerfilScreen(
    usuario: UsuarioEntity?,
    snackbar: SnackbarHostState,
    vm: EditarPerfilViewModel = viewModel(factory = Fabrica.instancia)
) {
    RecolectarEventos(vm.eventos, snackbar)
    val estado by vm.estado.collectAsStateWithLifecycle()
    LaunchedEffect(usuario?.correo) {
        if (usuario != null) vm.cargar(usuario.correo, usuario.nombre)
    }

    ContenedorPantalla {
        if (usuario == null) {
            Text("Debes iniciar sesión para editar tu perfil.", style = MaterialTheme.typography.bodyLarge)
        } else {
        // ---- Datos personales ----
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Datos personales", style = MaterialTheme.typography.titleMedium)
                CampoValidado(
                    valor = usuario.correo,
                    onValorChange = {},
                    etiqueta = "Correo (no se puede cambiar)",
                    iconoInicial = Icons.Filled.Email,
                    error = null,
                    mostrarError = false,
                    enabled = false
                )
                CampoValidado(
                    valor = estado.nombre,
                    onValorChange = vm::cambiarNombre,
                    etiqueta = "Nombre completo",
                    iconoInicial = Icons.Filled.Person,
                    error = estado.error(CampoPerfil.NOMBRE),
                    mostrarError = estado.mostrarError(CampoPerfil.NOMBRE),
                    capitalizacion = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                    maxCaracteres = 60,
                    onPerderFoco = { vm.tocar(CampoPerfil.NOMBRE) },
                    onListo = vm::guardarNombre
                )
                BotonPrincipal(
                    texto = "Guardar nombre",
                    icono = Icons.Filled.Save,
                    cargando = estado.guardandoNombre,
                    onClick = vm::guardarNombre
                )
            }
        }

        // ---- Cambio de contraseña ----
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Cambiar contraseña", style = MaterialTheme.typography.titleMedium)
                BannerError(estado.errorClave)
                CampoValidado(
                    valor = estado.claveActual,
                    onValorChange = vm::cambiarClaveActual,
                    etiqueta = "Contraseña actual",
                    iconoInicial = Icons.Filled.Lock,
                    error = estado.error(CampoPerfil.CLAVE_ACTUAL),
                    mostrarError = estado.mostrarError(CampoPerfil.CLAVE_ACTUAL),
                    esClave = true,
                    claveVisible = estado.mostrarClave,
                    onAlternarClave = vm::alternarClave,
                    onPerderFoco = { vm.tocar(CampoPerfil.CLAVE_ACTUAL) }
                )
                CampoValidado(
                    valor = estado.claveNueva,
                    onValorChange = vm::cambiarClaveNueva,
                    etiqueta = "Nueva contraseña",
                    iconoInicial = Icons.Filled.LockReset,
                    error = estado.error(CampoPerfil.CLAVE_NUEVA),
                    mostrarError = estado.mostrarError(CampoPerfil.CLAVE_NUEVA),
                    ayuda = "Mínimo 8 caracteres, con mayúscula, minúscula y número",
                    esClave = true,
                    claveVisible = estado.mostrarClave,
                    onAlternarClave = vm::alternarClave,
                    onPerderFoco = { vm.tocar(CampoPerfil.CLAVE_NUEVA) }
                )
                CampoValidado(
                    valor = estado.confirmacion,
                    onValorChange = vm::cambiarConfirmacion,
                    etiqueta = "Repite la nueva contraseña",
                    iconoInicial = Icons.Filled.LockReset,
                    error = estado.error(CampoPerfil.CONFIRMACION),
                    mostrarError = estado.mostrarError(CampoPerfil.CONFIRMACION),
                    esClave = true,
                    claveVisible = estado.mostrarClave,
                    onAlternarClave = vm::alternarClave,
                    imeAction = ImeAction.Done,
                    onPerderFoco = { vm.tocar(CampoPerfil.CONFIRMACION) },
                    onListo = vm::guardarClave
                )
                BotonPrincipal(
                    texto = "Cambiar contraseña",
                    icono = Icons.Filled.LockReset,
                    cargando = estado.guardandoClave,
                    onClick = vm::guardarClave
                )
            }
        }
        }
    }
}
