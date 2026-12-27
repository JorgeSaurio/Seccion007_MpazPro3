# Bitácora de avances

Registro cronológico del trabajo en el repositorio. **Cada agente o persona agrega una entrada** al
empezar y al terminar una tarea, con fecha, autor y resultado. Orden: lo más reciente arriba.

Formato sugerido:

```
## AAAA-MM-DD · <autor> · <título corto>
- Qué se hizo / qué se intentó.
- Archivos tocados.
- Issues relacionados (#NN) y estado.
- Pendientes o notas para el siguiente.
```

---

## 2026-12-27 · Agente IA · Tandas 1 y 2 integradas en main (CI en verde)
- **Tanda 1** (#15, #20, #23, #24, #25) integrada vía PR #33.
- **Hotfix** (#35): `Registro.error` ya no lanza si `android.util.Log` no está disponible; reparó
  3 pruebas de las rutas de error que fallaban por el registro (Log no implementado en JVM).
- **Tanda 2** (#16, #21, #26, #28, #30) integrada vía PR #34 tras **CI en verde**:
  236/236 pruebas JVM, `assembleDebugAndroidTest` OK y `lintDebug` ejecutado.
- Se versionó el esquema de Room generado (`app/schemas/.../2.json`, obtenido del artefacto de CI).
- Issues cerrados: #15, #16, #20, #21, #23, #24, #25, #26, #28, #30 (**10 de 20**).
- Pendientes abiertos: #12, #13, #14 (seguridad), #17, #18, #19, #29 (escalabilidad/rendimiento),
  #22 (strings), #27 (UI test), #31 (CONTRIBUTING/plantillas).

## 2026-12-27 · Agente IA · Segunda tanda de correcciones (CI, Room, calidad, accesibilidad)
- Rama `fix/auditoria-2` (basada en `fix/auditoria-criticos` para no pisar la tanda 1). Resuelve:
  - **#26** workflow de CI (`.github/workflows/ci.yml`): JDK 17, `testDebugUnitTest`,
    `assembleDebugAndroidTest` y `lintDebug` (con informe como artefacto).
  - **#16** Room: `exportSchema = true` + `room.schemaLocation` (versiona `app/schemas/`) y
    `fallbackToDestructiveMigration()` **solo en debug**; release ya no borra datos en silencio.
  - **#28** `RoomDaoTest` (androidTest) sobre Room en memoria: inserciones, NOCASE, cascada e intentos.
  - **#21** eliminadas referencias internas `E3-n`/`SUP-n` de los comentarios (solo comentarios).
  - **#30** accesibilidad: ícono ✓/✗ + `contentDescription` en las alternativas de `TarjetaDesafio`.
- Archivos: `.github/workflows/ci.yml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`,
  `data/local/AppDatabase.kt`, `androidTest/.../RoomDaoTest.kt`, comentarios de `data/**` y `DesafiosScreen.kt`.
- **No se pudo compilar ni correr pruebas** aquí (sin JDK 17 ni SDK). El propio CI de #26 valida
  `testDebugUnitTest` + `assembleDebugAndroidTest` al abrir el PR. Pendiente en local con JDK 17:
  `./gradlew testDebugUnitTest assembleDebugAndroidTest lintDebug`.
- Al mergear se cierran #16, #21, #26, #28, #30.

## 2026-12-27 · Agente IA · Primera tanda de correcciones críticas (PR #33)
- Se resolvieron **5 issues** en la rama `fix/auditoria-criticos` (PR #33, base `main`):
  - **#25** `gradlew` con bit de ejecución (`100755`).
  - **#15** TLS endurecido: release sin cleartext global (`http` solo emulador/localhost); `app/src/debug`
    permite `http` en general para pruebas en red local.
  - **#23** eliminado el código muerto de escritura de `MpazProRepositorio` (quedan lecturas + sembrado).
  - **#20** `Fechas.hoy()` centralizada; fuera `fechaDeHoyEnChile()` e id `INF-` duplicado.
  - **#24** `Registro.error(...)` en los `catch (e: Exception)` (Logcat solo en debug).
- Archivos: `data/{MpazProRepositorio,RepositorioLocal,RepositorioSincronizado,Fechas,Registro}.kt`,
  `viewmodel/MpazProViewModel.kt`, `res/xml/network_security_config.xml`,
  `src/debug/res/xml/network_security_config.xml`, `gradlew`.
- **No se pudo compilar ni correr pruebas** en este entorno (sin JDK 17 ni Android SDK). Pendiente en una
  máquina con JDK 17 + SDK 35: `./gradlew testDebugUnitTest lint assembleDebug assembleRelease`.
- Al mergear el PR #33 se cierran #15, #20, #23, #24, #25.

## 2026-12-27 · Auditoría inicial (agente IA)
- Se analizó todo el proyecto (Kotlin/Compose, Gradle, recursos, seguridad, CI, pruebas, accesibilidad).
- Se creó la documentación de seguimiento: `AGENTS.md`, `docs/AUDITORIA.md`, `docs/AVANCES.md`,
  `docs/DECISIONES.md`, `docs/ISSUES.md`.
- Se registraron **20 issues** de auditoría en GitHub: **#12 a #31** (ver `docs/ISSUES.md`).
- **No se generó código** para los hallazgos: el repo queda en fase de auditoría/triage.
- Pendiente: priorizar y asignar los issues; empezar por los de **seguridad** (#12–#15) y **CI** (#26).

## Estado base de partida (antes de esta bitácora)
- `main` con la entrega 3 integrada (PRs #3–#11). 236 pruebas JVM en verde. `LoginUiTest` deshabilitado.
- Modo local completo; capa remota probada con MockWebServer. APK firmado en `apk/`.
