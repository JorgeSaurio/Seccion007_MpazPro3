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
| Room | 2.6.1 | KSP, `fallbackToDestructiveMigration` (ver issue #16) |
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

> En Linux/macOS, si `./gradlew` da "Permission denied", ver issue #25 (`chmod +x gradlew`).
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
| `docs/AUDITORIA.md` | Auditoría técnica completa con hallazgos e issues (#12–#31). |
| `docs/AVANCES.md` | **Bitácora** cronológica del trabajo. **Agrega una entrada** al empezar/terminar una tarea. |
| `docs/DECISIONES.md` | Registro de decisiones de arquitectura (ADR ligero). |
| `docs/ISSUES.md` | Índice de issues abiertos por área, con su estado. |

**Protocolo al iniciar una tarea:**
1. Lee `AGENTS.md` (este archivo), `docs/AVANCES.md` y `docs/AUDITORIA.md`.
2. Consulta los issues abiertos (`gh issue list`) y elige uno; no trabajes dos veces el mismo.
3. Crea una rama descriptiva.
4. Al terminar, actualiza `docs/AVANCES.md` y el estado del issue.

## 8. Estado actual (resumen)

- **Funcionalidad**: RF-00 a RF-14 implementados en modo local; capa remota lista y probada con MockWebServer.
- **Pruebas**: 236 pruebas JVM en verde; `LoginUiTest` (UI) **deshabilitado** (issue #27).
- **Deuda conocida y pendientes**: ver `docs/AUDITORIA.md` y los issues #12–#31. **No hay código nuevo
  generado aún** para esos hallazgos; este repo se encuentra en fase de auditoría.

## 9. Reglas para agentes

- **No** commitees credenciales ni el contenido de `keystore.properties`.
- **No** cambies reglas de negocio sin prueba y sin actualizar `docs/DECISIONES.md`.
- **No** elimines archivos que parezcan trabajo de otra persona sin investigarlos primero.
- **No** ejecutes migraciones destructivas sobre datos reales (ver issue #16).
- Antes de "arreglar", confirma con un issue existente o crea uno nuevo con contexto y evidencia.
