package com.mpazpro3.app.data.remote

import com.google.gson.JsonSyntaxException
import com.mpazpro3.app.data.errorHttp
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** E3-T2: traducción de fallos HTTP, de red y de formato a mensajes en español (sin red real). */
class ErroresApiTest {

    @Test
    fun `cada codigo HTTP del contrato tiene su mensaje generico`() {
        assertEquals(ErroresApi.MSG_SOLICITUD, ErroresApi.mensajePorCodigo(400))
        assertEquals(ErroresApi.MSG_SESION_EXPIRADA, ErroresApi.mensajePorCodigo(401))
        assertEquals(ErroresApi.MSG_SIN_PERMISO, ErroresApi.mensajePorCodigo(403))
        assertEquals(ErroresApi.MSG_NO_ENCONTRADO, ErroresApi.mensajePorCodigo(404))
        assertEquals(ErroresApi.MSG_CONFLICTO, ErroresApi.mensajePorCodigo(409))
        assertEquals(ErroresApi.MSG_DATOS_INVALIDOS, ErroresApi.mensajePorCodigo(422))
        assertEquals(ErroresApi.MSG_SERVIDOR, ErroresApi.mensajePorCodigo(500))
        assertEquals(ErroresApi.MSG_SERVIDOR, ErroresApi.mensajePorCodigo(503))
        assertEquals(ErroresApi.MSG_INESPERADO, ErroresApi.mensajePorCodigo(302))
    }

    @Test
    fun `el cuerpo del servidor aporta mensaje y campo`() {
        assertEquals(
            ApiResult.Error(409, "Sin intentos", "respuestas"),
            ErroresApi.errorDeCuerpo(409, """{"error":"Sin intentos","campo":"respuestas"}""")
        )
    }

    @Test
    fun `un cuerpo vacio HTML o sin error usa el mensaje del codigo sin lanzar`() {
        assertEquals(ApiResult.Error(500, ErroresApi.MSG_SERVIDOR), ErroresApi.errorDeCuerpo(500, "<html>caído</html>"))
        assertEquals(ApiResult.Error(404, ErroresApi.MSG_NO_ENCONTRADO), ErroresApi.errorDeCuerpo(404, ""))
        assertEquals(ApiResult.Error(403, ErroresApi.MSG_SIN_PERMISO), ErroresApi.errorDeCuerpo(403, null))
        assertEquals(ApiResult.Error(400, ErroresApi.MSG_SOLICITUD), ErroresApi.errorDeCuerpo(400, """{"otro":"x"}"""))
    }

    @Test
    fun `HttpException se traduce con el mensaje del servidor`() {
        val resultado = ErroresApi.traducir(errorHttp(422, """{"error":"Motivo muy corto","campo":"observacion"}"""))

        assertEquals(ApiResult.Error(422, "Motivo muy corto", "observacion"), resultado)
    }

    @Test
    fun `el tiempo agotado se distingue de la falta de red`() {
        assertEquals(ApiResult.SinConexion(ErroresApi.MSG_TIEMPO_AGOTADO), ErroresApi.traducir(SocketTimeoutException()))
        assertEquals(ApiResult.SinConexion(ErroresApi.MSG_SIN_CONEXION), ErroresApi.traducir(IOException()))
        assertEquals(ApiResult.SinConexion(ErroresApi.MSG_SIN_CONEXION), ErroresApi.traducir(UnknownHostException()))
    }

    @Test
    fun `JSON mal formado es respuesta invalida`() {
        assertEquals(ApiResult.Error(0, ErroresApi.MSG_RESPUESTA_INVALIDA), ErroresApi.traducir(JsonSyntaxException("x")))
    }

    @Test
    fun `una conexion no permitida es Error con su mensaje y no SinConexion`() {
        assertEquals(ApiResult.Error(0, "solo https"), ErroresApi.traducir(ConexionNoPermitidaException("solo https")))
    }

    @Test
    fun `lo inesperado tiene mensaje generico y la cancelacion se vuelve a lanzar`() {
        assertEquals(ApiResult.Error(0, ErroresApi.MSG_INESPERADO), ErroresApi.traducir(RuntimeException("x")))
        assertThrows(CancellationException::class.java) { ErroresApi.traducir(CancellationException("cancelada")) }
    }

    @Test
    fun `llamarApi devuelve Exito o el fallo traducido`() = runTest {
        assertEquals(ApiResult.Exito(5), llamarApi { 5 })
        assertEquals(ApiResult.SinConexion(ErroresApi.MSG_SIN_CONEXION), llamarApi { throw IOException() })
    }
}
