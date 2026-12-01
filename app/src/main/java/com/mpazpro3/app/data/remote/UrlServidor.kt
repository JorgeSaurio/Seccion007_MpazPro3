package com.mpazpro3.app.data.remote

import java.net.URI
import java.net.URISyntaxException

/**
 * Validación y normalización de la dirección del servidor (pantalla "Servidor").
 *
 * Regla de seguridad: https siempre se acepta; http (sin cifrar) solo hacia el emulador
 * (10.0.2.2), localhost o una red privada. Las mismas reglas las aplica ProteccionHttpInterceptor
 * en cada petición, porque Android no permite expresar rangos de red en network_security_config.
 */
object UrlServidor {

    sealed class Validacion {
        data class Valida(val url: String) : Validacion()
        data class Invalida(val mensaje: String) : Validacion()
    }

    const val MSG_VACIA = "Escribe la dirección del servidor."
    const val MSG_ESQUEMA = "La dirección debe empezar con http:// o https://."
    const val MSG_INVALIDA = "La dirección no es válida. Ejemplo: http://192.168.1.20:3000/"
    const val MSG_HTTP_PUBLICO =
        "Una dirección http:// solo se permite para el emulador (10.0.2.2), localhost o una red local. " +
                "Para un servidor público usa https://."
    const val MSG_EXTRAS = "La dirección no debe llevar usuario, parámetros ni #."

    /** Dirección usada si la configurada no es válida. */
    const val URL_EMULADOR = "http://10.0.2.2:3000/"

    private const val ESQUEMA_HTTP = "http"
    private const val ESQUEMA_HTTPS = "https"
    private const val SIN_PUERTO = -1
    private val PUERTOS_VALIDOS = 1..65_535

    /**
     * Valida y normaliza lo que el usuario escribió en la pantalla "Servidor" (E3-1).
     *
     * Devuelve [Validacion.Valida] con esquema y host en minúsculas, el puerto si venía y la ruta
     * terminada siempre en "/"; o [Validacion.Invalida] con el mensaje que ve el usuario.
     */
    fun validar(entrada: String): Validacion {
        val limpia = entrada.trim()
        if (limpia.isEmpty()) return Validacion.Invalida(MSG_VACIA)

        val uri = try {
            URI(conEsquema(limpia))
        } catch (e: URISyntaxException) {
            return Validacion.Invalida(MSG_INVALIDA)
        }

        val esquema = uri.scheme?.lowercase()
        if (esquema != ESQUEMA_HTTP && esquema != ESQUEMA_HTTPS) return Validacion.Invalida(MSG_ESQUEMA)
        val host = uri.host?.lowercase() ?: return Validacion.Invalida(MSG_INVALIDA)
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
            return Validacion.Invalida(MSG_EXTRAS)
        }
        if (uri.port != SIN_PUERTO && uri.port !in PUERTOS_VALIDOS) return Validacion.Invalida(MSG_INVALIDA)
        if (esquema == ESQUEMA_HTTP && !hostPermiteHttp(host)) return Validacion.Invalida(MSG_HTTP_PUBLICO)

        val puerto = if (uri.port == SIN_PUERTO) "" else ":${uri.port}"
        val ruta = uri.rawPath.orEmpty().trimEnd('/')
        return Validacion.Valida("$esquema://$host$puerto$ruta/")
    }

    /** Sin "://" se completa el esquema: http solo si el host lo permite (red local), https en otro caso. */
    private fun conEsquema(entrada: String): String {
        if ("://" in entrada) return entrada
        val host = entrada.substringBefore('/').substringBefore(':')
        val esquema = if (hostPermiteHttp(host)) ESQUEMA_HTTP else ESQUEMA_HTTPS
        return "$esquema://$entrada"
    }

    /** La dirección normalizada, o null si no es válida. */
    fun normalizar(entrada: String): String? = (validar(entrada) as? Validacion.Valida)?.url

    /** Dirección normalizada o, si no sirve, la del emulador. */
    fun normalizarOEmulador(entrada: String?): String = entrada?.let { normalizar(it) } ?: URL_EMULADOR

    /**
     * ¿Se puede usar http (sin cifrar) con este host? Sí para localhost, el emulador (10.0.2.2),
     * direcciones de bucle y rangos privados (10.x, 172.16-31.x, 192.168.x, 169.254.x), IPv6 local y
     * nombres terminados en ".local".
     */
    fun hostPermiteHttp(hostEntrada: String): Boolean {
        val host = hostEntrada.trim().lowercase().removePrefix("[").removeSuffix("]")
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true
        if (host == "::1" || host.startsWith("fe80:") || host.startsWith("fc") && host.contains(':') ||
            host.startsWith("fd") && host.contains(':')
        ) return true
        val partes = host.split('.')
        if (partes.size != 4) return false
        val n = partes.map { it.toIntOrNull() ?: return false }
        if (n.any { it !in 0..255 }) return false
        return n[0] == 127 || n[0] == 10 ||
                (n[0] == 172 && n[1] in 16..31) ||
                (n[0] == 192 && n[1] == 168) ||
                (n[0] == 169 && n[1] == 254)
    }
}