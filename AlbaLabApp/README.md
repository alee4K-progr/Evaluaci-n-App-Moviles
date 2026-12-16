# Alba Lab · App móvil de vinculación y difusión de impacto social

Aplicación Android (Kotlin + Jetpack Compose + Material Design 3) conectada a **microservicios Spring Boot propios**
y a una **API externa pública**. Presenta a **CORPALIV / Alba Lab** ante donantes, empresas y colaboradores y convierte
su interés en una **solicitud de colaboración** que el equipo de vinculación gestiona desde la misma app.

*Caso DSY1105 – Plataforma Móvil Integrada para la Difusión de Impacto Social y Vinculación Empresarial ·
**Evaluación Final Transversal (EFT)** · Desarrollo de Aplicaciones Móviles (DSY1105) · Duoc UC.*

> Todo el contenido, las cifras y los casos son **ficticios o ilustrativos**. No se usan datos reales de beneficiarios.

## Integrantes

| Integrante | Equipo |
|---|---|
| Mauricio Ahumada | N.º 9 |
| Alexander Arancibia | N.º 9 |

## Funcionalidades

| Requisito EFT | Cómo se cumple |
|---|---|
| **4 roles con privilegios diferenciados** | `Invitado` (ve contenido y envía interés) · `Colaborador` (cuenta local: edita perfil, foto y ve sus registros) · `Gestor` (JWT: lista solicitudes y cambia su estado) · `Administrador` (todo lo del gestor **y además elimina** solicitudes). Jerarquía en `domain/model/Roles.kt`; el backend aplica la misma regla (`DELETE` solo `ADMIN`). |
| **POO: clases, herencia y polimorfismo** | `PerfilUsuario` (abstracta) → `Invitado`, `Colaborador`, `Gestor` → `Administrador` (hereda de `Gestor` y amplía `permisos` con `super.permisos`). La UI llama a `perfil.puede(...)` y `perfil.descripcion()` sin saber la subclase. Interfaces selladas (`EventoUi`, `Resultado`, `ResultadoAuth`). |
| **Login, registro, recuperación de contraseña y modificación de perfil** | Login y registro (clave PBKDF2 + sal en Room). **Recuperar contraseña** en 2 pasos: código de 6 dígitos (notificación local, vence en 10 min, 3 intentos, un solo uso). **Editar perfil**: nombre y cambio de contraseña verificando la actual. |
| **Formularios validados con íconos y mensajes** | Login, Crear cuenta, Recuperar contraseña, Editar perfil, Quiero colaborar, Acceso gestor y Cambio de estado. Ícono inicial, borde rojo + ícono + mensaje de error, ✓ verde, contador y ayudas. |
| **Validaciones fuera de la UI** | `domain/validation/Validadores.kt` y `domain/ReglasGestion.kt` (funciones puras) + `UiState` de cada ViewModel. |
| **Animaciones** | Splash con rebote, transiciones de navegación, `AnimatedVisibility` en errores, `AnimatedContent` (pasos de recuperación, formulario → confirmación), botón que se achica y muestra progreso, contadores animados. |
| **MVVM, modularidad y gestión de estado desacoplada** | Capas `data` / `domain` / `viewmodel` / `ui` / `nativo` / `security` / `di`. `StateFlow` para estado y `Channel` para eventos de una sola vez. |
| **Persistencia local y externa diferenciadas** | **Local:** Room (usuarios, registros de interés con estado de sincronización) + DataStore (sesión y preferencias). **Externa:** MySQL de cada microservicio (contenidos, solicitudes, usuarios internos). |
| **≥ 2 recursos nativos** | **Cámara** (permiso en ejecución + `FileProvider`), **galería** (selector del sistema), **notificaciones locales** (permiso Android 13+) y **vibración**. |
| **Microservicios propios + CRUD** | `ms-admin`, `ms-contenidos`, `ms-vinculacion` detrás de un `api-gateway` con JWT. CRUD de solicitudes: crear, leer, actualizar estado y eliminar. |
| **API externa (Retrofit)** | [mindicador.cl](https://mindicador.cl) — dólar observado para mostrar los aportes en USD. Cliente Retrofit separado del gateway (sin JWT). |
| **Pruebas unitarias ≥ 80 %** | JUnit + `kotlinx-coroutines-test` sobre ViewModels, repositorios, dominio y red (con *fakes*). JaCoCo con verificación de 80 %. Backend: JUnit 5 + Mockito + MockMvc. |
| **APK firmado** | `signingConfig` en `app/build.gradle.kts` leyendo `keystore.properties`; R8 activado. |

## Endpoints

Todos los microservicios propios se consumen a través del **api-gateway** (`http://10.0.2.2:9090/` desde el emulador).

### Propios (Spring Boot)

| Método y ruta | Microservicio | Acceso |
|---|---|---|
| `POST /auth/login` | ms-admin | público → `{token, rol, nombre}` |
| `GET /contenidos/programas` · `/programas/{id}` | ms-contenidos | público |
| `GET /contenidos/productos?categoria=` | ms-contenidos | público |
| `GET /contenidos/historias` · `/indicadores` · `/destino-aportes` | ms-contenidos | público |
| `POST /vinculacion/solicitudes` | ms-vinculacion | público (crea; responde código `AL-XXXXXXXX`) |
| `GET /vinculacion/solicitudes/estado/{codigo}` | ms-vinculacion | público |
| `GET /vinculacion/solicitudes?estado=` · `/{id}` · `/{id}/historial` | ms-vinculacion | JWT GESTOR o ADMIN |
| `PATCH /vinculacion/solicitudes/{id}/estado` | ms-vinculacion | JWT GESTOR o ADMIN |
| `DELETE /vinculacion/solicitudes/{id}` | ms-vinculacion | JWT **solo ADMIN** |

Detalle, reglas de negocio y ejemplos para Postman: [`backend/README.md`](backend/README.md).

### Externo

| Método y ruta | Uso |
|---|---|
| `GET https://mindicador.cl/api` | Dólar observado del día (conversión CLP → USD en el formulario de donación) |

## Cómo ejecutar

### 1. Backend

Requisitos: JDK 21, Docker y MySQL (o el perfil `con-mysql` del compose).

```bash
cd backend
./build-all.sh            # Windows: build-all.bat
docker compose up -d --build
# Sin MySQL instalado:  DB_HOST=mysql docker compose --profile con-mysql up -d --build
```

Usuarios internos de demostración: `gestor@example.cl` / `Gestor123` (GESTOR) y `admin@example.cl` / `Admin123` (ADMIN).

### 2. App

Requisitos: Android Studio reciente, emulador o dispositivo con Android 8.0 (API 26) o superior.

1. *File ▸ Open* → carpeta raíz del proyecto. Esperar el *Gradle Sync*.
2. Elegir el emulador y pulsar **Run ▶**. Con celular físico: `adb reverse tcp:9090 tcp:9090` y
   `-Palbalab.gatewayUrl=http://localhost:9090/` (ver `docs/GENERAR_APK_RELEASE.md`).

### 3. Pruebas y cobertura

```bash
./gradlew testDebugUnitTest jacocoTestReport      # informe: app/build/reports/jacoco/jacocoTestReport/html/index.html
./gradlew jacocoCoverageVerification               # falla si la cobertura de la lógica es < 80 %
cd backend && ./test-all.sh                        # Windows: test-all.bat
```

### Flujos para la demostración

- **Invitado** → *Continuar como invitado* → *Colaborar* → enviar formulario (se crea la solicitud en ms-vinculacion).
- **Colaborador** → *Crear cuenta* → *Perfil* → foto con cámara/galería → *Editar perfil y contraseña*.
- **Recuperar contraseña** → en el login, *¿Olvidaste tu contraseña?* → correo → código (notificación) → nueva clave.
- **Gestor** → *Perfil* → *Acceso equipo de vinculación* con `gestor@example.cl` → cambiar estado (no ve "Eliminar").
- **Administrador** → mismo acceso con `admin@example.cl` → puede **eliminar** solicitudes.

## APK firmado y llave

| Archivo | Ubicación |
|---|---|
| APK firmado | `apk/AlbaLab-release.apk` |
| Llave `.jks` | `firma/albalab-release.jks` |
| Configuración de firma | `keystore.properties` (plantilla: `keystore.properties.example`) + `signingConfigs` en `app/build.gradle.kts` |

Paso a paso: [`docs/GENERAR_APK_RELEASE.md`](docs/GENERAR_APK_RELEASE.md).

## Código fuente

```
.
├── app/                    App Android (Kotlin, Compose, MVVM)
│   └── src/main/java/com/corpaliv/albalab/
│       ├── data/           local (Room), preferences (DataStore), remote (Retrofit), repository
│       ├── domain/         model (Roles, Solicitudes…), validation, reglas de negocio
│       ├── viewmodel/      Auth, Cuenta (recuperar/editar), Interes, Perfil, Gestion, Explorar…
│       ├── ui/             screens, components, navigation, theme
│       ├── nativo/         notificaciones y vibración
│       └── security/       PBKDF2
├── backend/                api-gateway, ms-admin, ms-contenidos, ms-vinculacion (Spring Boot)
├── docs/                   arquitectura, APK, Trello, documentación técnica
├── firma/                  llave .jks de la entrega
└── apk/                    APK firmado
```

## Trabajo colaborativo

- **GitHub:** historial de commits por integrante (`git shortlog -sn`) y ramas por funcionalidad.
- **Trello:** tablero y reparto de tareas en [`docs/PLANIFICACION_TRELLO.md`](docs/PLANIFICACION_TRELLO.md).

## Limitaciones conocidas

- El código de recuperación se entrega por **notificación local** (simula el correo que enviaría un servidor de correo en producción).
- Las cuentas de colaborador son locales (Room); las cuentas de gestor/administrador están en `ms-admin`.
- Textos de la interfaz en el código (no en `strings.xml`); sin traducciones.
