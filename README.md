# MPAZ PRO 3° — Apoyo didáctico y seguimiento del aprendizaje

> **Para agentes de IA y colaboradores:** empiecen por [`AGENTS.md`](AGENTS.md). El avance del trabajo,
> la auditoría técnica y las decisiones se registran en [`docs/`](docs/) (`AVANCES.md`, `AUDITORIA.md`,
> `DECISIONES.md`, `ISSUES.md`). Los hallazgos de la auditoría están como issues #12–#31.

Aplicación Android para la **Escuela Escritora Marcela Paz** (San Bernardo), caso de Vinculación con el Medio de
DSY1105 · Sección 007. Apoya a 3° básico en cuatro asignaturas organizadas por Objetivos de Aprendizaje: la Jefatura
UTP autoriza los contenidos, el docente los asigna a su curso y el estudiante estudia el material, practica con
desafíos y rinde una evaluación final con intentos limitados. Todos los datos son ficticios.

## Integrantes

| Integrante | Cuenta de GitHub | Aporte en la entrega 3 |
|---|---|---|
| Jorge Soto | `JorgeSaurio` | Corrección del build, firma del APK con R8, capa remota Retrofit (cliente, errores, mapeadores, URL del servidor), README y cobertura de pruebas. |
| Felipe Contreras | `FelixTC-C` | Animación entre desafíos y barra de progreso; validación por campo con íconos; pruebas de lectura desde Room; repositorio del modo servidor (API + copia en Room + cola sin conexión). |
| Francisca Saavedra | `fraanmsm-cloud` | Segundo recurso nativo: notificación de logro con permiso en tiempo de ejecución; reglas de respaldo de datos; ViewModel con dependencias inyectadas y sus pruebas unitarias. |

Cada integrante sube sus cambios **con su propia cuenta de Git** (ver "Control de versiones"). Excepción: la parte
de Felipe (PR #4) la subió Jorge desde su cuenta por una emergencia de Felipe; el contenido es el trabajo de Felipe.

## Funcionalidades

| Perfil | Qué hace |
|---|---|
| Jefatura UTP | Revisa contenidos, los filtra por asignatura y estado, y los aprueba o rechaza (motivo obligatorio y confirmación). |
| Docente | Ve solo contenidos aprobados, los asigna a su curso con el máximo de intentos (1 a 10), revisa el avance, descarga un CSV y genera y valida el informe pedagógico. |
| Estudiante | Ve lo asignado, estudia el material (imagen, texto y audio opcional), resuelve desafíos de fácil a difícil, rinde la evaluación final y revisa sus respuestas. |

Requerimientos RF-00 a RF-14 implementados en modo local (Room). Reglas de negocio aplicadas en `domain/` y
validadas de nuevo en el `ViewModel` y en el repositorio: RN-01 (acceso por perfil), RN-02 (solo contenidos
aprobados), RN-03 (intentos estrictos), RN-04 (una unidad aprobada por asignatura), RN-05/RN-06 (informe en borrador,
validado por el docente, sin diagnósticos).

### Usuarios de prueba

| Perfil | Usuario | Clave |
|---|---|---|
| Jefatura UTP | `utp@mpazpro3.cl` | `utp123` |
| Docente 3° básico A | `docente.3basicoA@mpazpro3.cl` | `docente123` |
| Estudiante | `est001` a `est004` | `1234` |

### Retroalimentación de la entrega 2: qué se hizo

| Observación del docente | Cómo quedó resuelto |
|---|---|
| Lo guardado en Room no se leía de vuelta | El progreso, la revisión de respuestas y los intentos de la evaluación se calculan con lo que se lee desde Room (`MpazProRepositorio.seguimientos()` une seguimientos y respuestas). Probado en `LecturaDeVueltaTest` y verificado cerrando y abriendo la app. |
| Un solo recurso nativo | Ahora hay cuatro: vibración, audio (`MediaPlayer`), selector de archivos del sistema (CSV) y **notificación de logro** con el permiso `POST_NOTIFICATIONS`, que se pide en contexto (tarjeta "Avisos de logros"). |
| Validación por campo sin íconos | Login, observación de UTP y URL del servidor muestran ícono de error (rojo) o de dato completo (verde) y el mensaje de apoyo con ícono (`ReglasFormulario`, `ApoyoCampo.kt`). |
| No se animaba el paso entre desafíos | Los desafíos se deslizan al avanzar o retroceder (`AnimatedContent`) y una barra de progreso animada muestra el avance. |
| README de la plantilla y cuenta de Git ambigua | Este README es el del equipo; cada integrante configura su propia cuenta. |

### Recursos nativos del dispositivo

- **Notificación de logro**: al terminar la evaluación final queda un aviso en la barra de notificaciones. En Android 13+ el permiso se pide solo cuando el estudiante toca "Activar avisos"; si lo rechaza, la app funciona igual.
- **Vibración**: refuerzo al responder un desafío y al confirmar acciones (permiso normal).
- **Audio**: explicación de apoyo del material; no se reproduce sola (RNF-02).
- **Selector de archivos del sistema**: el docente guarda o comparte el CSV de resultados.

No se usan cámara, GPS, micrófono ni biometría (RNF-03).

## API REST y endpoints

La app consume la API REST del backend del curso con **Retrofit + OkHttp + Gson** (`data/remote/ApiService.kt`).
El interruptor **Modo local / Modo servidor** del diálogo *Servidor* (login) elige la fuente sin recompilar:

- **Modo servidor**: el login va contra `POST /auth/login` (token Bearer), la lectura descarga del servidor y
  reemplaza la copia en Room (la pantalla observa Room), y cada escritura va primero a la API; si el servidor la
  rechaza (400/401/403/404/409/422) se muestra **su** mensaje. Sin conexión: se puede ingresar con los datos
  guardados, el material revisado y los desafíos quedan en una cola que se envía al volver la red, y la evaluación
  final **nunca** se registra sin conexión (RN-03).
- **Modo local** (valor inicial): todo funciona solo con Room, con las mismas reglas.

| Método | Ruta | Uso |
|---|---|---|
| GET | `/health` | "Probar conexión" |
| POST | `/auth/login` · `/auth/logout` | Ingreso y cierre de sesión |
| GET | `/contenidos` · `/contenidos/{id}` | Contenidos (filtros `asignatura`, `estado`) |
| POST | `/contenidos/{id}/aprobar` · `/contenidos/{id}/rechazar` | RF-01 |
| GET | `/recursos` · `/actividades` · `/asignaciones` · `/estudiantes` · `/seguimientos` · `/informes` | Descarga por perfil |
| PUT | `/cursos/{curso}/asignaciones` | RF-04 / RF-05 |
| POST | `/estudiantes/{id}/contenidos/{id}/material-revisado` | RF-11 |
| POST | `/estudiantes/{id}/actividades/{id}/respuestas` | RF-08 |
| POST | `/estudiantes/{id}/contenidos/{id}/evaluacion` | RF-09 (RN-03 en el servidor) |
| GET | `/cursos/{curso}/resultados.csv` | RF-06 |
| POST | `/estudiantes/{id}/informe` · `/informes/{id}/validar` | RF-12 / RF-13 |

El servidor (`..._Backend.zip`, Node + Express) se entrega aparte; por indicación del docente la demostración con
backend quedó pendiente. La capa remota está probada sin servidor real con **MockWebServer** (rutas, cuerpos,
token, errores HTTP, JSON mal formado, tiempo agotado y servidor apagado).

## Arquitectura

MVVM con un único `ViewModel`, Room como persistencia y funciones puras para las reglas de negocio.

```
com.mpazpro3.app
├── model/        Datos del dominio (Contenido, Actividad, Asignacion, SeguimientoAvance, InformeDocente…)
├── domain/       Reglas PURAS probadas en la JVM (acceso, contenido, planificación, desafíos, evaluación,
│                 progreso, informe, CSV, formularios y notificaciones)
├── data/         Repositorios (modo local y servidor), datos iniciales y selector de modo
│   ├── local/    Room: entidades, DAOs y base de datos
│   └── remote/   Retrofit: contrato, validación de URL y configuración del servidor
├── viewmodel/    MpazProViewModel: estado (StateFlow), permisos por perfil y acciones
├── navigation/   Rutas y control de acceso por perfil
└── ui/           Tema, componentes reutilizables y pantallas por perfil
```

## Cómo ejecutar

Requisitos: Android Studio Koala o posterior, **JDK 17** y Android SDK 35.

1. Abrir la carpeta del proyecto en Android Studio.
2. **Importante:** en *Settings > Build, Execution, Deployment > Build Tools > Gradle*, elegir **Gradle JDK = 17**.
   Gradle 8.7 (fijado por la asignatura) no funciona con JDK 21+ ni con el JDK 25 que traen las versiones nuevas de Android Studio.
3. Esperar la sincronización y ejecutar `app` en un emulador o teléfono con Android 7.0 (API 24) o superior.

Por consola: `./gradlew assembleDebug` (en Windows `gradlew.bat assembleDebug`).

## Pruebas unitarias

```
./gradlew testDebugUnitTest
./gradlew createDebugUnitTestCoverageReport
```

- JUnit 4, kotlinx-coroutines-test y MockWebServer, sin emulador. **236 pruebas, todas activas y en verde.**
- Cobertura de líneas (JaCoCo integrado en AGP): **`domain/` 100 %**, **`MpazProViewModel` 81 %**,
  **`RepositorioLocal` 96 %**, **`RepositorioSincronizado` 81 %**, **capa remota 83 %**. Informe en
  `app/build/reports/coverage/test/debug/index.html`.
- El ViewModel recibe sus dependencias por constructor (`DependenciasApp`): en la app las entrega `AppContenedor`
  y en `MpazProViewModelTest` una versión en memoria, así se prueba en la JVM (permisos por perfil, estado y acciones).
- Pruebas nuevas de esta entrega: `MpazProViewModelTest`, `RepositorioSincronizadoTest`, `ApiServiceMockWebServerTest`,
  `ErroresApiTest`, `MapeadoresTest`, `ProbarServidorTest`, `UrlServidorTest`, `ConfiguracionServidorTest`,
  `ReglasFormularioTest`, `ReglasDesafioAvanceTest`, `LecturaDeVueltaTest` y `ReglasNotificacionTest`.
- La prueba de interfaz `app/src/androidTest/.../LoginUiTest.kt` (emulador) sigue marcada con `@Ignore`.

## APK firmado

El repositorio contiene la llave `.jks` de esta entrega (lo pide la pauta) pero **no sus contraseñas**: van en
`keystore.properties`, que está en `.gitignore`.

1. Crear la llave (una sola vez):
   ```
   keytool -genkeypair -v -keystore mpazpro3-entrega.jks -alias mpazpro3 -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Copiar `keystore.properties.example` como `keystore.properties` y completar `MPAZPRO_STORE_FILE`,
   `MPAZPRO_STORE_PASSWORD`, `MPAZPRO_KEY_ALIAS` y `MPAZPRO_KEY_PASSWORD`.
3. Generar: `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.
4. Verificar: `apksigner verify --verbose app-release.apk` (con minSdk 24 se valida la firma **V2**).

El build release aplica **R8** (minificación y reducción de recursos) con las reglas de `app/proguard-rules.pro`.
Versión actual: `versionName 1.1.0`, `versionCode 2`.

APK firmado de esta entrega: [`apk/mpazpro3-1.1.0-release.apk`](apk/mpazpro3-1.1.0-release.apk).

Capturas de la firma: [APK firmado](docs/captura-apk-firmado.png) · [llave .jks](docs/captura-jks.png).

## Control de versiones

Una rama por integrante desde `develop` y Pull Request a `develop` (al final, `develop` → `main`). Antes del primer commit, cada uno configura **su** cuenta solo en
este repositorio:

```
git config user.name "Nombre Apellido"
git config user.email "correo-de-su-cuenta-github@ejemplo.com"
```

Mensajes con Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `chore:`).

Integración de la entrega 3 (en este orden, porque cada parte depende de la anterior):

| PR | Rama | Contenido |
|---|---|---|
| #3 | `fix/build-firma-url` | Jorge: build, R8, firma y capa remota (sin esto el proyecto no compila). |
| #4 | `feature/animaciones-validacion` | Felipe (subido por Jorge): animaciones, validación con íconos y repositorio del modo servidor. |
| #6 | `fix/integracion-felipe` | Corrección de cuatro archivos mal copiados en el PR #4. |
| #7 | `feature/notificaciones-logro` | Fran: notificación de logro, respaldo de datos y pruebas del ViewModel. |
| #8 | `fix/room-version` | Versión 2 de la base Room: la app ya no se cierra en equipos con una versión anterior instalada. |

La versión de la entrega 2 quedó marcada con el tag `entrega2`.

## Material didáctico y orígenes (RNF-05)

| Recurso | Origen |
|---|---|
| Ilustraciones vectoriales e ícono de notificación (`res/drawable`) | Propias del proyecto. |
| Logo y paleta | Identidad del colegio entregada con la plantilla del caso. |
| Textos de contenidos, desafíos y evaluaciones | Redactados por el equipo; sujetos a revisión de UTP. Códigos OA por confirmar en el Currículum Nacional. |
| Audio `res/raw/centenas_explicacion.wav` | Señal de ejemplo generada por código, sin voz ni material de terceros. |

## Seguridad y riesgos conocidos

- Claves guardadas como SHA-256 con sal fija de demostración; un sistema real usaría sal por usuario y Argon2 o bcrypt.
- `http` se permite solo hacia el emulador y redes locales (validado en `UrlServidor` y en un interceptor).
- Sin respaldo en la nube ni transferencia de datos entre dispositivos (`allowBackup="false"` y `data_extraction_rules.xml`).

## Uso de asistentes de IA

El equipo usó un asistente de IA como apoyo para revisar y redactar parte del código y la documentación. Todo el
código fue revisado, probado y es explicado por los integrantes.