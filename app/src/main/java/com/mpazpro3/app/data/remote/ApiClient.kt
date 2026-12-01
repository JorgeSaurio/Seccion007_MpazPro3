package com.mpazpro3.app.data.remote

import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Agrega "Authorization: Bearer <token>" a cada petición cuando hay una sesión activa (E3-2a).
 * El login y /health van sin token; un encabezado ya presente (el del logout) no se reemplaza.
 */
class TokenInterceptor(private val sesion: SesionApi) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val peticion = chain.request()
        val token = sesion.token
        if (token.isNullOrBlank() || peticion.header(ENCABEZADO) != null) return chain.proceed(peticion)
        return chain.proceed(peticion.newBuilder().header(ENCABEZADO, "Bearer $token").build())
    }

    private companion object {
        const val ENCABEZADO = "Authorization"
    }
}

/**
 * Impide enviar tráfico sin cifrar (http) hacia servidores que no sean locales. Complementa a
 * network_security_config, que no puede expresar rangos de red privados.
 */
class ProteccionHttpInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val url = chain.request().url
        if (!url.isHttps && !UrlServidor.hostPermiteHttp(url.host)) {
            throw ConexionNoPermitidaException(UrlServidor.MSG_HTTP_PUBLICO)
        }
        return chain.proceed(chain.request())
    }
}

/** Construye el ApiService de Retrofit para una URL base. */
object ApiClient {

    const val TIEMPO_CONEXION_SEG = 10L
    const val TIEMPO_LECTURA_SEG = 20L

    /**
     * Cliente OkHttp con tiempos de espera (así una llamada nunca queda colgada) y, en este orden, la
     * protección http, el token y los [extras] (en debug, el registro de peticiones). (E3-2b)
     */
    fun crearOkHttp(
        sesion: SesionApi,
        extras: List<Interceptor> = emptyList(),
        conexionSeg: Long = TIEMPO_CONEXION_SEG,
        lecturaSeg: Long = TIEMPO_LECTURA_SEG
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(conexionSeg, TimeUnit.SECONDS)
        .readTimeout(lecturaSeg, TimeUnit.SECONDS)
        .writeTimeout(lecturaSeg, TimeUnit.SECONDS)
        .addInterceptor(ProteccionHttpInterceptor())
        .addInterceptor(TokenInterceptor(sesion))
        .apply { extras.forEach { addInterceptor(it) } }
        .build()

    /** baseUrl debe estar normalizada (termina en "/"); ver UrlServidor.normalizar. */
    fun crearServicio(
        baseUrl: String,
        sesion: SesionApi,
        extras: List<Interceptor> = emptyList(),
        conexionSeg: Long = TIEMPO_CONEXION_SEG,
        lecturaSeg: Long = TIEMPO_LECTURA_SEG
    ): ApiService = crearServicio(baseUrl, crearOkHttp(sesion, extras, conexionSeg, lecturaSeg))

    /** Retrofit con conversión JSON por Gson y la implementación de ApiService (E3-2c). */
    fun crearServicio(baseUrl: String, cliente: OkHttpClient): ApiService =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
}

/**
 * Entrega el ApiService para la URL configurada en este momento. Si el usuario cambia el servidor
 * desde la pantalla "Servidor", la siguiente llamada ya usa la nueva dirección (sin recompilar).
 */
class ProveedorApi(
    private val urlActual: () -> String,
    private val fabrica: (String) -> ApiService
) {
    private var urlCreada: String? = null
    private var servicio: ApiService? = null

    @Synchronized
    fun obtener(): ApiService {
        val url = UrlServidor.normalizarOEmulador(urlActual())
        val existente = servicio
        if (existente != null && url == urlCreada) return existente
        return fabrica(url).also {
            servicio = it
            urlCreada = url
        }
    }
}