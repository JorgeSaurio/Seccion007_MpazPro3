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
