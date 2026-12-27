# Índice de issues de la auditoría

Estado al **2026-12-27** (verificado con `gh issue list`). Actualiza esta tabla cuando cambie el estado
de un issue (`OPEN` → `CLOSED`) o aparezcan nuevos.

- **Total:** 20 issues (#12–#31). **10 cerrados** por las tandas 1 y 2 (#15, #16, #20, #21, #23,
  #24, #25, #26, #28, #30); **10 abiertos** (#12, #13, #14, #17, #18, #19, #22, #27, #29, #31).
- Los issues se marcan por título con un prefijo de área: `[Seguridad]`, `[Escalabilidad]`, `[Calidad]`,
  `[CI]`, `[Pruebas]`, `[Rendimiento]`, `[Accesibilidad]`, `[Documentación]`.
- Etiquetas disponibles: `seguridad`, `escalabilidad`, `calidad`, `pruebas`, `ci`, `accesibilidad`,
  `deuda-tecnica`, `rendimiento`, `documentation`, `bug`, `enhancement`, etc.

## Listado

| Issue | Título | Etiquetas | Estado |
|---|---|---|---|
| #12 | [Seguridad] La llave de firma (mpazpro3-entrega.jks) se versiona en el repositorio | seguridad, deuda-tecnica | OPEN |
| #13 | [Seguridad] Claves con SHA-256 y sal fija de demostración | seguridad, deuda-tecnica | OPEN |
| #14 | [Seguridad] Datos de la app sin cifrar en reposo (SharedPreferences y Room) | seguridad | OPEN |
| #15 | [Seguridad] TLS: cleartext habilitado globalmente y sin fijado de certificado | seguridad | CLOSED |
| #16 | [Escalabilidad] fallbackToDestructiveMigration() borra la base sin migraciones reales | escalabilidad, deuda-tecnica | CLOSED |
| #17 | [Escalabilidad] Lógica de negocio duplicada en 5 capas de almacenamiento | escalabilidad, calidad, deuda-tecnica | OPEN |
| #18 | [Escalabilidad] App monolítica en un solo módulo y dominio acoplado a la UI | escalabilidad | OPEN |
| #19 | [Escalabilidad] MpazProViewModel monolítico (~500 líneas) para todos los perfiles | escalabilidad, calidad | OPEN |
| #20 | [Calidad] Duplicación de utilidades (fechaDeHoy / idInforme) entre repositorios | calidad, deuda-tecnica | CLOSED |
| #21 | [Calidad] Comentarios excesivos y referencias internas (E3-n, TODO) que agregan ruido | documentation, calidad | CLOSED |
| #22 | [Calidad] Textos de la interfaz hardcodeados en lugar de strings.xml | calidad | OPEN |
| #23 | [Calidad] Código muerto: métodos de escritura de MpazProRepositorio sin uso | calidad, deuda-tecnica | CLOSED |
| #24 | [Calidad] Errores silenciados con catch genérico y sin registro (logging) | calidad | CLOSED |
| #25 | [CI] gradlew sin bit de ejecución en el repositorio | calidad, ci | CLOSED |
| #26 | [CI] Falta integración continua (workflow de build/test/lint en PRs) | ci | CLOSED |
| #27 | [Pruebas] LoginUiTest deshabilitado (@Ignore) con TODOs pendientes | pruebas | OPEN |
| #28 | [Pruebas] Sin pruebas de instrumentación ni de DAO/Room reales | pruebas | CLOSED |
| #29 | [Rendimiento] Lecturas completas de todas las tablas en cada operación | escalabilidad, rendimiento | OPEN |
| #30 | [Accesibilidad] Correcto/incorrecto se comunica solo por color en los desafíos | accesibilidad | CLOSED |
| #31 | [Documentación] Falta CONTRIBUTING, plantillas de PR/issue y CODEOWNERS | documentation | OPEN |

## Orden sugerido de abordaje

1. **Rápidos y de alto valor (bajo esfuerzo):** #25 (chmod `gradlew`), #20, #23, #21, #22.
2. **Seguridad (importante):** #12, #13, #15, #14.
3. **Infraestructura de calidad:** #26 (CI), #27, #28.
4. **Refactor estructural (mayor esfuerzo):** #17, #19, #16, #18, #29.
5. **Accesibilidad y documentación:** #30, #31.

> Recordatorio: cada arreglo debe compilar, pasar `testDebugUnitTest` y actualizar `docs/AVANCES.md`.
