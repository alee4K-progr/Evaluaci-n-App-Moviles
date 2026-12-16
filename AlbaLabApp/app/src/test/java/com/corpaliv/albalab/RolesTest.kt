package com.corpaliv.albalab

import com.corpaliv.albalab.domain.model.Administrador
import com.corpaliv.albalab.domain.model.Colaborador
import com.corpaliv.albalab.domain.model.Gestor
import com.corpaliv.albalab.domain.model.Invitado
import com.corpaliv.albalab.domain.model.PerfilUsuario
import com.corpaliv.albalab.domain.model.Permiso
import com.corpaliv.albalab.domain.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica la jerarquía de roles: herencia (Administrador extiende Gestor) y polimorfismo. */
class RolesTest {

    private val todos: List<PerfilUsuario> = listOf(
        Invitado(), Colaborador("Ana"), Gestor("Gabriela"), Administrador("Alex")
    )

    @Test
    fun hay_cuatro_roles_distintos() {
        assertEquals(Rol.entries.toSet(), todos.map { it.rol }.toSet())
    }

    @Test
    fun cada_rol_tiene_privilegios_diferentes() {
        val conjuntos = todos.map { it.listaPermisos() }
        assertEquals("No debe haber dos roles con los mismos permisos", 4, conjuntos.toSet().size)
    }

    @Test
    fun polimorfismo_la_misma_llamada_responde_distinto_segun_la_subclase() {
        val pueden = todos.associate { it.rol to it.puede(Permiso.ELIMINAR_SOLICITUDES) }
        assertEquals(
            mapOf(Rol.INVITADO to false, Rol.COLABORADOR to false, Rol.GESTOR to false, Rol.ADMIN to true),
            pueden
        )
        assertEquals(4, todos.map { it.descripcion() }.toSet().size)
    }

    @Test
    fun administrador_hereda_los_permisos_del_gestor_y_suma_eliminar() {
        val gestor = Gestor("G")
        val admin = Administrador("A")
        assertTrue(admin is Gestor) // herencia
        assertTrue(admin.listaPermisos().containsAll(gestor.listaPermisos()))
        assertEquals(gestor.listaPermisos() + Permiso.ELIMINAR_SOLICITUDES, admin.listaPermisos())
    }

    @Test
    fun invitado_no_edita_perfil_y_colaborador_si() {
        assertFalse(Invitado().puede(Permiso.EDITAR_PERFIL))
        assertTrue(Colaborador("Ana").puede(Permiso.EDITAR_PERFIL))
        assertFalse(Colaborador("Ana").puede(Permiso.GESTIONAR_SOLICITUDES))
    }

    @Test
    fun de_servidor_crea_la_subclase_correcta() {
        assertTrue(PerfilUsuario.deServidor("ADMIN", "A") is Administrador)
        assertTrue(PerfilUsuario.deServidor(" gestor ", "G") is Gestor)
        assertFalse(PerfilUsuario.deServidor("GESTOR", "G") is Administrador)
        // Un rol desconocido o ausente nunca obtiene permisos de gestión.
        assertFalse(PerfilUsuario.deServidor("SUPERUSUARIO", "X").puede(Permiso.GESTIONAR_SOLICITUDES))
        assertFalse(PerfilUsuario.deServidor(null, "X").puede(Permiso.GESTIONAR_SOLICITUDES))
    }

    @Test
    fun to_string_muestra_rol_y_nombre() {
        assertEquals("Administrador: Alex", Administrador("Alex").toString())
        assertNotEquals(Gestor("A").toString(), Administrador("A").toString())
    }
}
