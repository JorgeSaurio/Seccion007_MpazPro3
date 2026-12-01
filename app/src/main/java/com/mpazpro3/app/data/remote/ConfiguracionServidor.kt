package com.mpazpro3.app.data.remote

/** Dónde se guarda la dirección elegida por el usuario (SharedPreferences en la app; memoria en pruebas). */
interface AlmacenUrl {
    fun leer(): String?
    fun guardar(url: String?)
}

/**
 * Dirección del servidor: la que el usuario guardó en la pantalla "Servidor" o, si no hay,
 * la de API_BASE_URL (gradle.properties).
 */
class ConfiguracionServidor(
    private val almacen: AlmacenUrl,
    private val urlPorDefecto: String
) {
    /** URL por defecto normalizada (o la del emulador si API_BASE_URL no es válida). */
    val porDefecto: String get() = UrlServidor.normalizarOEmulador(urlPorDefecto)

    /** URL en uso (siempre normalizada y válida). */
    val url: String get() = UrlServidor.normalizar(almacen.leer().orEmpty()) ?: porDefecto

    /** Valida la dirección escrita y, solo si es válida, la guarda ya normalizada (E3-10a). */
    fun guardar(entrada: String): UrlServidor.Validacion {
        val validacion = UrlServidor.validar(entrada)
        if (validacion is UrlServidor.Validacion.Valida) almacen.guardar(validacion.url)
        return validacion
    }

    /** Borra la dirección guardada y vuelve a la de API_BASE_URL (E3-10b). */
    fun restablecer(): String {
        almacen.guardar(null)
        return porDefecto
    }
}