package com.corpaliv.albalab.domain.model

/** Acciones de la app que dependen del rol del usuario. */
enum class Permiso {
    VER_CONTENIDO,
    ENVIAR_INTERES,
    EDITAR_PERFIL,
    VER_MIS_REGISTROS,
    GESTIONAR_SOLICITUDES,
    ELIMINAR_SOLICITUDES
}

/** Los 4 roles de la app, con su nombre en el servidor (ms-admin entrega "GESTOR" o "ADMIN"). */
enum class Rol(val etiqueta: String) {
    INVITADO("Invitado"),
    COLABORADOR("Colaborador"),
    GESTOR("Gestor de vinculación"),
    ADMIN("Administrador")
}

/**
 * Jerarquía de usuarios (POO: herencia + polimorfismo).
 *
 * - [PerfilUsuario] es la clase base abstracta: define QUÉ se puede preguntar (rol, permisos, descripción).
 * - Cada subclase define CÓMO responde (sobrescribe `permisos` y `descripcion`).
 * - [Administrador] hereda de [Gestor] y AMPLÍA sus permisos con `super.permisos + ...`.
 *
 * La interfaz trabaja siempre con el tipo base (`PerfilUsuario`) y llama a `puede(...)`: el
 * comportamiento correcto lo decide en tiempo de ejecución la subclase real (polimorfismo).
 */
abstract class PerfilUsuario(val nombre: String) {
    abstract val rol: Rol
    protected abstract val permisos: Set<Permiso>
    abstract fun descripcion(): String

    fun puede(permiso: Permiso): Boolean = permiso in permisos

    /** Permisos en orden estable (para mostrarlos o probarlos). */
    fun listaPermisos(): List<Permiso> = Permiso.entries.filter { it in permisos }

    override fun toString(): String = "${rol.etiqueta}: $nombre"

    companion object {
        /** Crea el perfil a partir del rol que entrega el servidor; null o desconocido no da permisos de gestión. */
        fun deServidor(rol: String?, nombre: String): PerfilUsuario = when (rol?.trim()?.uppercase()) {
            Rol.ADMIN.name -> Administrador(nombre)
            Rol.GESTOR.name -> Gestor(nombre)
            else -> Invitado()
        }
    }
}

/** Navega sin cuenta: ve el contenido y puede enviar su interés. */
class Invitado : PerfilUsuario("Invitado") {
    override val rol = Rol.INVITADO
    override val permisos = setOf(Permiso.VER_CONTENIDO, Permiso.ENVIAR_INTERES)
    override fun descripcion() = "Puede ver el contenido y enviar su interés sin crear cuenta."
}

/** Cuenta local (Room): además edita su perfil y ve sus registros. */
class Colaborador(nombre: String) : PerfilUsuario(nombre) {
    override val rol = Rol.COLABORADOR
    override val permisos = setOf(
        Permiso.VER_CONTENIDO, Permiso.ENVIAR_INTERES, Permiso.EDITAR_PERFIL, Permiso.VER_MIS_REGISTROS
    )
    override fun descripcion() = "Tiene cuenta: edita su perfil, su foto y revisa sus registros."
}

/** Equipo de vinculación (JWT de ms-admin): revisa solicitudes y cambia su estado. */
open class Gestor(nombre: String) : PerfilUsuario(nombre) {
    override val rol: Rol = Rol.GESTOR
    override val permisos: Set<Permiso> = setOf(Permiso.VER_CONTENIDO, Permiso.GESTIONAR_SOLICITUDES)
    override fun descripcion() = "Revisa las solicitudes y cambia su estado."
}

/** Administrador: hereda todo lo del gestor y además puede eliminar solicitudes. */
class Administrador(nombre: String) : Gestor(nombre) {
    override val rol = Rol.ADMIN
    override val permisos = super.permisos + Permiso.ELIMINAR_SOLICITUDES
    override fun descripcion() = "Gestiona solicitudes y es el único que puede eliminarlas."
}
