# Cambios para el EFT

Esta carpeta es una **copia completa** del proyecto con lo que faltaba para el EFT. El proyecto original no se modificó.

> Los cambios **no se compilaron** donde se escribieron (sin acceso a Gradle ni a Maven). Antes de entregar, ábrelo en
> Android Studio y ejecuta `gradlew testDebugUnitTest jacocoCoverageVerification` y `backend/test-all.bat`.

## 1. Recuperación de contraseña (requisito mínimo)

- Login → **"¿Olvidaste tu contraseña?"** → pantalla en 2 pasos con animación (`AnimatedContent`).
- Código de 6 dígitos por **notificación local**. Vence en 10 min, acepta 3 intentos y sirve una sola vez. Solo se guarda su hash (SHA-256).
- El mensaje es el mismo exista o no el correo, para no revelar qué cuentas existen.
- Archivos: `viewmodel/CuentaViewModels.kt` (`RecuperarClaveViewModel`), `ui/screens/CuentaScreens.kt`,
  `data/repository/UsuarioRepository.kt` (`solicitarRecuperacion`, `restablecerClave`), `nativo/NotificadorLocal.kt`.

## 2. Modificación de perfil (requisito mínimo)

- Perfil → **"Editar perfil y contraseña"**: cambia el nombre y cambia la contraseña (pide la actual; la nueva debe ser distinta).
- Archivos: `EditarPerfilViewModel` y `EditarPerfilScreen`, nuevos métodos `actualizarNombre` y `actualizarClave` en `Daos.kt`.
  No cambia el esquema de Room (no requiere migración).

## 3. 4 roles con privilegios diferenciados + POO (herencia y polimorfismo)

- `domain/model/Roles.kt`: clase abstracta `PerfilUsuario` → `Invitado`, `Colaborador`, `Gestor` → `Administrador`.
  `Administrador` **hereda** de `Gestor` y amplía sus permisos (`super.permisos + ELIMINAR_SOLICITUDES`).
- La UI usa el tipo base (`perfil.puede(...)`, `perfil.descripcion()`): **polimorfismo**.
- El perfil muestra una tarjeta "Rol: …". El botón "Eliminar solicitud" solo lo ve el **ADMIN**.
- **Backend:** `DELETE /vinculacion/solicitudes/{id}` ahora exige rol **ADMIN** (`Autorizador.exigirAdmin`); el GESTOR recibe 403.

## 4. Firma del APK

- `keystore.properties.example` con ruta **relativa** `firma/albalab-release.jks`.
- Carpetas `firma/` y `apk/` con instrucciones (`LEEME.md`).
- **Tienes que hacer tú:**
  1. Copiar tu `.jks` desde `C:\Users\mauri\albalab-firma\` a `firma\`.
  2. Crear `keystore.properties` con tus contraseñas.
  3. Ejecutar `gradlew assembleRelease` y copiar el APK a `apk\AlbaLab-release.apk`.

## 5. Pruebas nuevas

- `RolesTest` (herencia, polimorfismo, 4 roles distintos), `CuentaRepositoryTest` (recuperación, vencimiento, intentos, cambio de clave y nombre),
  `CuentaViewModelsTest` (flujos completos de ambos formularios), nuevo caso en `GestionViewModelsTest` (solo ADMIN elimina).
- Backend: `AutorizadorTest.soloAdminPuedeEliminar` y `SolicitudControllerTest` (GESTOR → 403, ADMIN → 204).

## 6. Documentación

- `README.md` reescrito para el EFT: integrantes, funcionalidades, endpoints propios y externos, cómo ejecutar, ubicación del APK y del .jks.
- `backend/README.md` y `docs/GENERAR_APK_RELEASE.md` actualizados.

## Archivos modificados o nuevos

```
README.md, CAMBIOS_EFT.md, keystore.properties.example, firma/LEEME.md, apk/LEEME.md
docs/GENERAR_APK_RELEASE.md, backend/README.md
app/src/main/java/com/corpaliv/albalab/
  domain/model/Roles.kt                      (nuevo)
  viewmodel/CuentaViewModels.kt              (nuevo)
  ui/screens/CuentaScreens.kt                (nuevo)
  data/local/Daos.kt
  data/repository/UsuarioRepository.kt
  domain/validation/Validadores.kt
  nativo/NotificadorLocal.kt
  ui/components/Eventos.kt
  ui/navigation/AlbaLabNavegacion.kt, Rutas.kt
  ui/screens/AutenticacionScreens.kt, PerfilScreen.kt, GestionScreens.kt
  viewmodel/EventoUi.kt, Fabrica.kt, GestionViewModels.kt
app/src/test/java/com/corpaliv/albalab/
  RolesTest.kt, CuentaRepositoryTest.kt, CuentaViewModelsTest.kt   (nuevos)
  Fakes.kt, GestionViewModelsTest.kt
backend/ms-vinculacion/
  service/Autorizador.java, controller/SolicitudController.java
  test/AutorizadorTest.java, test/SolicitudControllerTest.java
```

## Recordatorio para la defensa

Cada integrante debe poder explicar estos cambios y modificarlos en vivo. Revísalos y haz los commits a tu nombre
**antes de la fecha límite**: un cambio al repositorio después de esa fecha se califica con 1.0 automático.
