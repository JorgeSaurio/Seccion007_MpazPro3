package com.mpazpro3.app.data.remote

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

/** El destino no está permitido (por ejemplo, http:// hacia un servidor público). No es un problema de red. */
class ConexionNoPermitidaException(mensaje: String) : IOException(mensaje)

/**
 * Traduce los fallos de red, HTTP y de formato a mensajes en español para el usuario.
 *
 * Los textos son el contrato que verifican las pruebas (ErroresApiTest).
 */
object ErroresApi {

    const val MSG_SIN_CONEXION = "No se pudo conectar con el servidor. Revisa tu conexión y la dirección del servidor."
    const val MSG_TIEMPO_AGOTADO = "El servidor tardó demasiado en responder. Inténtalo de nuevo."
    const val MSG_RESPUESTA_INVALIDA = "El servidor respondió con datos que la app no entiende."
    const val MSG_SESION_EXPIRADA = "Tu sesión expiró. Cierra sesión y vuelve a ingresar."
    const val MSG_SIN_PERMISO = "No tienes permiso para realizar esta acción."
    const val MSG_NO_ENCONTRADO = "No se encontró lo que se pidió."
    const val MSG_CONFLICTO = "La acción no se puede realizar con el estado actual de los datos."
    const val MSG_DATOS_INVALIDOS = "Hay datos que el servidor no aceptó. Revísalos."
    const val MSG_SOLICITUD = "La solicitud no es válida."
    const val MSG_SERVIDOR = "El servidor tuvo un problema. Inténtalo de nuevo en un momento."
    const val MSG_INESPERADO = "Ocurrió un error inesperado. Inténtalo de nuevo."
    const val MSG_SIN_SESION_REMOTA =
        "Ingresaste sin conexión: cierra sesión y vuelve a ingresar con conexión para sincronizar."

    private val gson = Gson()

    /** Mensaje genérico para un código HTTP, si el servidor no envió uno propio (E3-3a). */
    fun mensajePorCodigo(codigo: Int): String = when (codigo) {
        HTTP_SOLICITUD -> MSG_SOLICITUD
        HTTP_NO_AUTORIZADO -> MSG_SESION_EXPIRADA
        HTTP_PROHIBIDO -> MSG_SIN_PERMISO
        HTTP_NO_ENCONTRADO -> MSG_NO_ENCONTRADO
        HTTP_CONFLICTO -> MSG_CONFLICTO
        HTTP_DATOS_INVALIDOS -> MSG_DATOS_INVALIDOS
        in HTTP_SERVIDOR -> MSG_SERVIDOR
        else -> MSG_INESPERADO
    }

    /**
     * Lee el cuerpo de error { "error": "...", "campo": "..." } (E3-3b). Si está vacío, no es JSON o no
     * trae "error", se usa el mensaje genérico del código. Nunca lanza excepciones.
     */
    fun errorDeCuerpo(codigo: Int, cuerpo: String?): ApiResult.Error {
        val dto = try {
            cuerpo?.takeIf { it.isNotBlank() }?.let { gson.fromJson(it, ErrorDto::class.java) }
        } catch (e: JsonParseException) {
            null
        }
        val mensaje = dto?.error?.takeIf { it.isNotBlank() } ?: mensajePorCodigo(codigo)
        return ApiResult.Error(codigo, mensaje, dto?.campo)
    }

    /**
     * Convierte la excepción de una llamada en el ApiResult que corresponde (E3-3c). El orden importa:
     * SocketTimeoutException es InterruptedIOException, que a su vez es IOException.
     */
    fun traducir(t: Throwable): ApiResult<Nothing> = when (t) {
        is CancellationException -> throw t
        is HttpException -> errorDeCuerpo(t.code(), t.response()?.errorBody()?.string())
        is ConexionNoPermitidaException -> ApiResult.Error(0, t.message ?: MSG_INESPERADO)
        is JsonParseException, is MalformedJsonException, is EOFException -> ApiResult.Error(0, MSG_RESPUESTA_INVALIDA)
        is InterruptedIOException -> ApiResult.SinConexion(MSG_TIEMPO_AGOTADO)
        is IOException -> ApiResult.SinConexion(MSG_SIN_CONEXION)
        else -> ApiResult.Error(0, MSG_INESPERADO)
    }

    private const val HTTP_SOLICITUD = 400
    private const val HTTP_NO_AUTORIZADO = 401
    private const val HTTP_PROHIBIDO = 403
    private const val HTTP_NO_ENCONTRADO = 404
    private const val HTTP_CONFLICTO = 409
    private const val HTTP_DATOS_INVALIDOS = 422
    private val HTTP_SERVIDOR = 500..599
}

/**
 * Ejecuta una llamada a la API y devuelve su resultado sin lanzar excepciones, salvo la cancelación de
 * la corrutina, que siempre se propaga (E3-3d).
 */
suspend fun <T> llamarApi(bloque: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Exito(bloque())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ErroresApi.traducir(e)
    }