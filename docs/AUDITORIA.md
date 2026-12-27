# Auditoría técnica — MPAZ PRO 3°

**Fecha:** 2026-12-27 · **Alcance:** todo el repositorio (código Kotlin, Gradle, recursos, seguridad, CI,
pruebas, accesibilidad, escalabilidad y documentación).

> Esta auditoría **no modifica código**. Cada hallazgo relevante quedó registrado como un issue del
> repositorio (ver la columna "Issue"). La meta es priorizar, no implementar aún.

## Resumen ejecutivo

El proyecto está **bien estructurado** para un trabajo académico: separación MVVM limpia, reglas de
negocio puras y probadas (236 pruebas JVM en verde, `domain/` al 100 %), buena documentación y varias
decisiones de seguridad conscientes (restricción de `http`, `allowBackup=false`, interceptor de token,
logs redactados en release). Es un código por encima de la media para la asignatura.

Los puntos a mejorar se concentran en: **seguridad** (keystore versionado, hashing de claves, datos sin
cifrar, TLS), **escalabilidad/mantenibilidad** (duplicación de lógica en varias capas, ViewModel
monolítico, migraciones destructivas de Room), **calidad** (comentarios con ruido interno, textos
hardcodeados, código muerto, errores silenciados), **CI/pruebas** (sin pipeline, UI test deshabilitado) y
**accesibilidad**.

Conteo de hallazgos registrados como issues: **20** (#12 a #31).

## Tabla de hallazgos priorizados

| # | Área | Severidad | Hallazgo | Evidencia principal | Issue |
|---|------|-----------|----------|---------------------|-------|
| 1 | Seguridad | Media-Alta | El keystore de firma `mpazpro3-entrega.jks` está versionado | `git ls-files` → `mpazpro3-entrega.jks` | #12 |
| 2 | Seguridad | Media | Hash de claves con SHA-256 y sal fija (`SAL_DEMO`) | `domain/ReglasAcceso.kt:22,43-47` | #13 |
| 3 | Seguridad | Baja-Media | Datos de sesión/cola en SharedPreferences y Room sin cifrar | `AlmacenUrlPrefs.kt`, `ColaPendientes.kt`, `AppDatabase.kt` | #14 |
| 4 | Seguridad | Media | `cleartextTrafficPermitted="true"` global y sin certificate pinning | `res/xml/network_security_config.xml:13`, `ApiClient.kt:31-39` | #15 |
| 5 | Escalabilidad | Media | `fallbackToDestructiveMigration()` + `exportSchema=false` | `AppDatabase.kt:35-37,68` | #16 |
| 6 | Escalabilidad | Media-Alta | Reglas de negocio duplicadas en 5 capas de almacenamiento | `RepositorioLocal`, `MpazProRepositorio`, `RepositorioSincronizado`, `CacheRoom`, `AlmacenRoom` | #17 |
| 7 | Escalabilidad | Baja hoy | Un solo módulo; dominio con etiquetas de UI (`enum ... (val etiqueta)`) | `settings.gradle.kts:17`, `model/*` | #18 |
| 8 | Escalabilidad | Media | `MpazProViewModel` monolítico (496 líneas, todos los perfiles) | `viewmodel/MpazProViewModel.kt` | #19 |
| 9 | Calidad | Baja | Duplicación de `fechaDeHoy()` e id de informe `"INF-"` | `RepositorioLocal.kt:353`, `MpazProRepositorio.kt:306,334` | #20 |
| 10 | Calidad | Baja-Media | Comentarios excesivos y referencias internas `E3-n`/`TODO` | `RepositorioSincronizado`, `ApiClient`, `CacheRoom`, etc. | #21 |
| 11 | Calidad | Baja | ~98 textos de UI hardcodeados; `strings.xml` solo tiene `app_name` | `res/values/strings.xml`, `ui/**` | #22 |
| 12 | Calidad | Baja | Código muerto: métodos de escritura de `MpazProRepositorio` sin uso | `MpazProRepositorio.kt` | #23 |
| 13 | Calidad | Media (soporte) | `catch (e: Exception)` genéricos sin logging | 6 coincidencias en VM/repos/ErroresApi | #24 |
| 14 | CI | Baja | `gradlew` sin bit de ejecución (`100644`) | `git ls-files -s gradlew` | #25 |
| 15 | CI | Media | No hay CI (`.github/workflows`) para build/test/lint | ausencia de `.github/` | #26 |
| 16 | Pruebas | Media | `LoginUiTest` con `@Ignore` y TODOs (UI sin cobertura) | `androidTest/.../LoginUiTest.kt` | #27 |
| 17 | Pruebas | Media | Sin pruebas instrumentadas de Room/DAO/migraciones | `androidTest` casi vacío | #28 |
| 18 | Rendimiento | Baja hoy | `leer()` carga todas las tablas en cada operación | `AlmacenRoom.kt:25-38`, `CacheRoom.kt:30-52` | #29 |
| 19 | Accesibilidad | Baja | Correcto/incorrecto solo por color en desafíos; íconos sin `contentDescription` | `DesafiosScreen.kt:198-226` | #30 |
| 20 | Documentación | Baja | Faltan CONTRIBUTING, plantillas de PR/issue y CODEOWNERS | ausencia en `.github/` | #31 |

## Detalle por área

### Seguridad
- **Keystore versionado (#12).** La pauta pide subir la llave `.jks`, pero es material sensible: quien
  tenga el keystore *y* su contraseña puede firmar APKs suplantando `com.mpazpro3.app`. No hay
  contraseñas en el repo (correcto), pero conviene rotarla al terminar y no reutilizarla.
- **Hashing de contraseñas (#13).** SHA-256 + sal fija global no es un KDF. Adecuado para una demo con
  datos ficticios, inadecuado si el patrón se reutiliza. Recomendado: Argon2id/bcrypt con sal por usuario.
- **Cifrado en reposo (#14).** SharedPreferences (URL, cola offline) y Room (respuestas e informes) sin
  cifrar. Mitigado parcialmente por `allowBackup=false` y `data_extraction_rules.xml`.
- **Transporte (#15).** `base-config cleartextTrafficPermitted="true"` deja HTTP abierto a nivel de
  plataforma; la restricción real es de la app (interceptor). No hay pinning. Recomendado: cleartext
  `false` en release y permitido solo en un `network_security_config` de debug.

### Escalabilidad / arquitectura
- **Duplicación de reglas (#17).** La orquestación de reglas se repite en `RepositorioLocal`,
  `MpazProRepositorio` (conservado "de referencia"), `RepositorioSincronizado`+`CacheRoom` y `AlmacenRoom`.
  Es el mayor riesgo de divergencia entre modo local y servidor.
- **Room destructivo (#16).** Cambiar el esquema borra la base. Aceptable con datos de ejemplo; peligroso
  con datos reales. `exportSchema=false` impide versionar el esquema.
- **ViewModel monolítico (#19)** y **módulo único (#18).** Escala mal en equipo y en tamaño.
- **Rendimiento (#29).** Cargar tablas completas por operación es correcto hoy (datos pequeños) pero no
  escala.

### Calidad
- **Ruido en comentarios (#21)** y **textos hardcodeados (#22)**: sobre todo mantenibilidad.
- **Código muerto (#23)** y **duplicaciones (#20)**: confunden sobre dónde está la lógica "viva".
- **Errores silenciados (#24)**: sin logging, difícil diagnosticar en producción.

### CI, pruebas, accesibilidad, documentación
- **CI (#26)**, **gradlew (#25)**: automatización del build/test.
- **UI test deshabilitado (#27)** y **sin pruebas de Room (#28)**: huecos de cobertura en capas clave.
- **Accesibilidad (#30)**: color como única señal inmediata.
- **Documentación de contribución (#31)**.

## Lo que está bien (mantener)
- Reglas de negocio puras en `domain/` con pruebas JVM y cobertura alta.
- Inyección de dependencias por constructor (`DependenciasApp`) que permite probar el ViewModel sin emulador.
- Interceptor de token, redacción de `Authorization` en debug, y logs **solo** en debug.
- `allowBackup=false`, `data_extraction_rules.xml`, PendingIntent inmutable, restricción de `http`.
- README detallado y ahora `AGENTS.md` + documentación de seguimiento en `docs/`.

## Cómo usar esta auditoría
1. Elige un issue (#12–#31) acorde a la prioridad.
2. Lee la evidencia citada antes de tocar código.
3. Implementa, prueba y actualiza `docs/AVANCES.md`.
4. Cierra el issue con la referencia al PR.
