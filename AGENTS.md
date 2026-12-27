# AGENTS.md — Guía para agentes y colaboradores

> Este archivo es el punto de entrada para **cualquier agente de IA o persona** que trabaje en este
> repositorio. Antes de tocar código, léelo completo y revisa la bitácora y la auditoría.

## 1. Qué es este proyecto

**MPAZ PRO 3°** es una aplicación **Android nativa (Kotlin + Jetpack Compose)** de apoyo didáctico y
seguimiento del aprendizaje para la *Escuela Escritora Marcela Paz* (caso de Vinculación con el Medio,
DSY1105 · Sección 007). Todos los datos son **ficticios**.

- Tres perfiles: **Jefatura UTP** (autoriza contenidos), **Docente** (planifica y revisa resultados) y
  **Estudiante** (estudia, resuelve desafíos y rinde una evaluación final con intentos limitados).
- Dos modos de datos: **local** (solo Room) y **servidor** (API REST + copia en Room + cola sin conexión),
  seleccionables desde la app sin recompilar.

## 2. Stack y requisitos

| Pieza | Versión | Nota |
|---|---|---|
| Android Gradle Plugin | 8.5.2 | `libs.versions.toml` |
| Gradle | 8.7 | **Requiere JDK 17** (no JDK 21+) |
| Kotlin | 2.0.0 | con KSP `2.0.0-1.0.24` |
| compileSdk / targetSdk | 35 | minSdk **24** |
| Compose BOM | 2024.09.00 | Material 3 |
| Room | 2.6.1 | KSP; esquema exportado en `app/schemas/`; migraciones destructivas **solo en debug** (ver #16) |
| Retrofit / OkHttp / Gson | 2.11.0 / 4.12.0 / 2.10.1 | capa remota |
| JUnit4 + MockWebServer + MockK | — | pruebas JVM sin emulador |

## 3. Arquitectura (MVVM + dominio puro)

```
com.mpazpro3.app
├── model/        Datos del dominio (Contenido, Actividad, Usuario, SeguimientoAvance…)
├── domain/       Reglas de negocio PURAS (sin Android), probadas en JVM
├── data/         Repositorios (modo local y servidor), datos iniciales, selector de fuente
│   ├── local/    Room: entidades, DAOs, mappers, caché y almacén local
│   └── remote/   Retrofit: contrato DTO, cliente, errores, URL del servidor, cola offline
├── viewmodel/    MpazProViewModel: estado (StateFlow), permisos por perfil y acciones
├── navigation/   Rutas y control de acceso por perfil
└── ui/           Tema, componentes reutilizables y pantallas por perfil
```

Regla de oro: **las decisiones de negocio viven en `domain/` como funciones puras** y se reutilizan en
el ViewModel y en los repositorios. No dupliques reglas (ver issue #17).

## 4. Comandos habituales

```bash
./gradlew assembleDebug                 # compilar debug
./gradlew testDebugUnitTest             # pruebas JVM (objetivo: todas en verde)
./gradlew createDebugUnitTestCoverageReport   # informe JaCoCo
./gradlew lint                          # análisis estático
./gradlew assembleRelease               # APK release (R8 + firma si hay keystore.properties)
```

> `gradlew` ya tiene permiso de ejecución en el repo (issue #25). El **CI** (`.github/workflows/ci.yml`,
> #26) corre `testDebugUnitTest` + `assembleDebugAndroidTest` + `lintDebug` en cada PR.
> Configura **Gradle JDK = 17** en Android Studio antes de sincronizar.

## 5. Flujo de trabajo (ramas y PR)

- Una rama por integrante/feature desde `develop`; **Pull Request a `develop`**; al final `develop → main`.
- Mensajes con **Conventional Commits** (`feat:`, `fix:`, `test:`, `docs:`, `chore:`, `refactor:`).
- Antes de abrir un PR (checklist):
  1. El proyecto **compila** (`assembleDebug`).
  2. Las **pruebas pasan** (`testDebugUnitTest`).
  3. `lint` sin errores nuevos.
  4. Documentación/bitácora actualizada (ver §7).
- Cada integrante configura **su** cuenta de Git solo en este repo (ver README).

## 6. Convenciones de código

- **Idioma**: identificadores, comentarios y textos de UI en **español** (el proyecto es de una escuela chilena).
  Mantener el estilo existente.
- **Comentarios**: explica el **porqué** (reglas de negocio, decisiones de seguridad). No repitas el nombre
  de la función ni dejes referencias internas tipo `E3-n` o `TODO` de trabajo ya hecho (issue #21).
- **Textos de UI**: van en `res/values/strings.xml` y se usan con `stringResource(...)` (issue #22).
- **Seguridad**: no commitees secretos; las contraseñas de firma van en `keystore.properties` (ignorado).
- **Pruebas**: toda regla nueva en `domain/` debe traer su prueba JVM. Objetivo actual: `domain/` al 100 %.

## 7. Memoria y seguimiento del avance

Para que varios agentes colaboren sin pisarse, el avance y las decisiones se registran en `docs/`:

| Archivo | Para qué |
|---|---|
| `AGENTS.md` (este archivo) | Guía + **§10 Registro de la sesión**: resumen de qué se hizo y los merges. |
| `docs/AUDITORIA.md` | Auditoría técnica completa con hallazgos e issues (#12–#31). |
| `docs/AVANCES.md` | **Bitácora** cronológica detallada. **Agrega una entrada** al empezar/terminar una tarea. |
| `docs/DECISIONES.md` | Registro de decisiones de arquitectura (ADR ligero). |
| `docs/ISSUES.md` | Índice de issues por área, con su estado (abierto/cerrado). |

**Protocolo al iniciar una tarea:**
1. Lee `AGENTS.md` (este archivo, incluye el registro de la última sesión), `docs/AVANCES.md` y `docs/AUDITORIA.md`.
2. Consulta los issues abiertos (`gh issue list`) y elige uno; no trabajes dos veces el mismo.
3. Crea una rama descriptiva.
4. Al terminar, actualiza `docs/AVANCES.md`, `docs/ISSUES.md` y el estado del issue.

## 8. Estado actual (resumen)

- **Funcionalidad**: RF-00 a RF-14 implementados en modo local; capa remota lista y probada con MockWebServer.
- **Pruebas**: **236 pruebas JVM en verde** (verificado por CI). `LoginUiTest` (UI) sigue **deshabilitado** (issue #27).
- **Auditoría y correcciones**: de los 20 hallazgos (#12–#31) se corrigieron **10** en esta sesión
  (ver §10). Quedan **10 abiertos**: #12, #13, #14, #17, #18, #19, #22, #27, #29, #31.
- **CI**: `.github/workflows/ci.yml` (JDK 17, `testDebugUnitTest`, `assembleDebugAndroidTest`, `lintDebug`).

## 9. Reglas para agentes

- **No** commitees credenciales ni el contenido de `keystore.properties`.
- **No** cambies reglas de negocio sin prueba y sin actualizar `docs/DECISIONES.md`.
- **No** elimines archivos que parezcan trabajo de otra persona sin investigarlos primero.
- **No** ejecutes migraciones destructivas sobre datos reales (ver issue #16).
- Antes de "arreglar", confirma con un issue existente o crea uno nuevo con contexto y evidencia.

## 10. Registro de la sesión (2026-12-27)

Bitácora resumida de lo hecho en esta sesión (el detalle cronológico está en `docs/AVANCES.md`).

### 10.1 Auditoría inicial
- Se analizó todo el repositorio (Kotlin/Compose, Gradle, recursos, seguridad, CI, pruebas,
  accesibilidad, escalabilidad y documentación).
- Se creó la documentación de seguimiento: `AGENTS.md`, `docs/AUDITORIA.md`, `docs/AVANCES.md`,
  `docs/DECISIONES.md`, `docs/ISSUES.md`, más un puntero en `README.md`.
- Se registraron **20 issues** de auditoría: **#12–#31** (ver `docs/AUDITORIA.md` y `docs/ISSUES.md`).

### 10.2 Tanda 1 de correcciones — PR #33 (mergeado)
| Issue | Corrección |
|---|---|
| #25 | `gradlew` con bit de ejecución (`100755`). |
| #15 | TLS endurecido: release sin cleartext global (`http` solo emulador/localhost); `app/src/debug` permite `http` para red local. |
| #23 | Eliminado el código muerto de escritura de `MpazProRepositorio`. |
| #20 | `Fechas.hoy()` centralizada; fuera `fechaDeHoyEnChile()` y el id `INF-` duplicado. |
| #24 | `Registro.error(...)` en los `catch (e: Exception)` (solo debug). |

### 10.3 Hotfix — PR #35 (mergeado)
- El CI atrapó un bug real de #24: `Registro.error` llamaba a `android.util.Log.e` dentro de los
  `catch`; en pruebas JVM `Log` no existe y lanzaba, tumbando **3 pruebas** de las rutas de error.
- Se hizo `Registro.error` **best-effort** (nunca lanza). CI quedó en verde.

### 10.4 Tanda 2 de correcciones — PR #34 (mergeado, CI en verde)
| Issue | Corrección |
|---|---|
| #26 | CI (`.github/workflows/ci.yml`): JDK 17, `testDebugUnitTest`, `assembleDebugAndroidTest`, `lintDebug`; corre en cualquier PR. |
| #16 | Room: `exportSchema=true` + esquema versionado en `app/schemas/`; `fallbackToDestructiveMigration()` **solo en debug**. |
| #28 | `RoomDaoTest` (androidTest) sobre Room en memoria (cascada, NOCASE, intentos). |
| #21 | Referencias internas `E3-n`/`SUP-n` eliminadas de los comentarios. |
| #30 | Accesibilidad: ícono ✓/✗ + `contentDescription` en las alternativas de desafío. |
- Extras: se resolvió el conflicto `META-INF/LICENSE.md` que impedía empaquetar `androidTest` (bloque
  `packaging` en Gradle) y se versionó el esquema Room `2.json` (obtenido del artefacto de CI).

### 10.5 Resultado
- **10 de 20 issues cerrados**: #15, #16, #20, #21, #23, #24, #25, #26, #28, #30.
- **10 abiertos** (próximas tandas): #12, #13, #14 (seguridad), #17, #18, #19, #29
  (escalabilidad/rendimiento), #22 (strings), #27 (UI test), #31 (CONTRIBUTING/plantillas).
- `main` con CI en verde (236/236 pruebas JVM + androidTest compilando).

### 10.6 Notas para la próxima sesión
- El entorno de trabajo **no tiene JDK 17 ni Android SDK**; compilar/probar en local requiere ambos
  (o dejar que el CI valide). Las pruebas de `RoomDaoTest` se ejecutan con `connectedDebugAndroidTest`
  en un emulador (el CI solo las **compila**).
- Sugerido seguir por **#13** (hashing PBKDF2 con sal por usuario, testeable en JVM) o **#22**
  (extraer textos a `strings.xml`, mecánico y de bajo riesgo).
