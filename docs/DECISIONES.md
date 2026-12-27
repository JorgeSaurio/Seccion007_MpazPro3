# Registro de decisiones (ADR ligero)

Decisiones de arquitectura y producto, con su contexto y consecuencias. Agrega una entrada cuando tomes
una decisión relevante (y actualízala si cambia).

Formato: **D-NNN · Título · Fecha · Estado** (Propuesta / Aceptada / Reemplazada).

---

## D-001 · Arquitectura MVVM con dominio puro y doble modo (local/servidor)
- **Fecha:** 2026-12-27 · **Estado:** Aceptada (existente).
- **Contexto:** Caso académico que debe funcionar sin backend y también contra una API REST.
- **Decisión:** Un único `ViewModel` sobre `SelectorFuente`, que en cada operación elige entre
  `RepositorioLocal` (solo Room) y `RepositorioSincronizado` (API + copia Room + cola offline). Las
  reglas de negocio son funciones puras en `domain/`.
- **Consecuencias:** Fácil de probar en JVM; pero genera duplicación de orquestación (issue #17) y un
  ViewModel grande (issue #19).

## D-002 · Pruebas JVM con dobles en memoria en lugar de emulador
- **Fecha:** 2026-12-27 · **Estado:** Aceptada (existente).
- **Contexto:** Necesidad de correr pruebas rápido y sin emulador.
- **Decisión:** `DependenciasApp` inyecta dependencias; en pruebas se usan `Fakes`/`FakesLocal` y
  MockWebServer para la red.
- **Consecuencias:** Rápido y estable; no cubre Room real ni migraciones (issue #28) ni la UI (issue #27).

## D-003 · Permitir `http` solo hacia redes locales, controlado por la app
- **Fecha:** 2026-12-27 · **Estado:** Aceptada (existente, revisar).
- **Contexto:** El emulador (`10.0.2.2`) y redes locales usan `http` en la demo.
- **Decisión:** `network_security_config` habilita cleartext a nivel general y `UrlServidor` +
  `ProteccionHttpInterceptor` restringen `http` a hosts locales.
- **Consecuencias:** Funciona, pero la defensa real vive en la app; se recomienda endurecer TLS (issue #15).

## D-004 · Datos/datos de ejemplo cargados a la primera apertura
- **Fecha:** 2026-12-27 · **Estado:** Aceptada (existente).
- **Decisión:** `sembrarSiEstaVacia()` puebla las dos bases Room con `DatosIniciales` ficticios.
- **Consecuencias:** Demo autocontenida; `fallbackToDestructiveMigration` repuebla tras cambios de esquema
  (riesgo en datos reales, issue #16).
