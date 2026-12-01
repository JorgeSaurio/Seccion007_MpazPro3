package com.mpazpro3.app.data.remote

import java.net.InetAddress
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * E3-T1: el ApiService REAL (Retrofit + OkHttp + Gson) contra un servidor simulado (MockWebServer).
 * Comprueba rutas, métodos, cuerpos, encabezados y la traducción de cada error a un mensaje en español.
 */
class ApiServiceMockWebServerTest {

    private lateinit var servidor: MockWebServer
    private lateinit var sesion: SesionApi
    private lateinit var api: ApiService

    @Before
    fun preparar() {
        servidor = MockWebServer()
        servidor.start(InetAddress.getByName(LOOPBACK), 0)
        sesion = SesionApi()
        // Dirección fija de bucle local: servidor.url() puede anunciar el nombre del equipo, que la
        // protección http (correctamente) trata como servidor público.
        api = ApiClient.crearServicio("http://$LOOPBACK:${servidor.port}/", sesion, conexionSeg = 2, lecturaSeg = 1)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    private fun json(codigo: Int, cuerpo: String) = MockResponse()
        .setResponseCode(codigo)
        .setHeader("Content-Type", "application/json; charset=utf-8")
        .setBody(cuerpo)

    /** Igual que el repositorio: sin excepciones, siempre un ApiResult. */
    private fun <T> llamar(bloque: suspend (ApiService) -> T): ApiResult<T> = runBlocking { llamarApi { bloque(api) } }

    @Test
    fun `salud lee el JSON de GET health`() {
        servidor.enqueue(json(200, """{"estado":"ok","servicio":"mpazpro3","version":"1.0.0","hora":"x"}"""))

        val r = llamar { it.salud() }

        assertEquals("ok", (r as ApiResult.Exito).datos.estado)
        val peticion = servidor.takeRequest()
        assertEquals("GET", peticion.method)
        assertEquals("/health", peticion.path)
    }

    @Test
    fun `login envia usuario y clave por POST y lee token y perfil`() {
        servidor.enqueue(json(200, """{"token":"tok-1","usuario":{"id":"U1","nombre":"UTP","usuario":"utp@mpazpro3.cl","perfil":"UTP"}}"""))

        val r = llamar { it.login(LoginRequest("utp@mpazpro3.cl", "utp123")) }

        val datos = (r as ApiResult.Exito).datos
        assertEquals("tok-1", datos.token)
        assertEquals("UTP", datos.usuario.perfil)
        val peticion = servidor.takeRequest()
        assertEquals("POST", peticion.method)
        assertEquals("/auth/login", peticion.path)
        assertEquals("""{"usuario":"utp@mpazpro3.cl","clave":"utp123"}""", peticion.body.readUtf8())
    }

    @Test
    fun `contenidos envia el filtro y una lista vacia es Exito`() {
        servidor.enqueue(json(200, "[]"))

        val r = llamar { it.contenidos("MATEMATICA", null) }

        assertEquals(ApiResult.Exito(emptyList<ContenidoDto>()), r)
        assertEquals("/contenidos?asignatura=MATEMATICA", servidor.takeRequest().path)
    }

    @Test
    fun `asignar codifica el curso en la ruta y envia el cuerpo`() {
        servidor.enqueue(json(200, """{"mensaje":"ok","asignaciones":[]}"""))

        llamar { it.asignar("3°A", AsignarRequest(listOf("C2"), 3)) }

        val peticion = servidor.takeRequest()
        assertEquals("PUT", peticion.method)
        assertEquals("/cursos/3%C2%B0A/asignaciones", peticion.path)
        assertEquals("""{"contenidoIds":["C2"],"maxIntentos":3}""", peticion.body.readUtf8())
    }

    @Test
    fun `con sesion se agrega el encabezado Bearer y sin sesion no`() {
        servidor.enqueue(json(200, "[]"))
        servidor.enqueue(json(200, "[]"))

        sesion.token = "abc"
        llamar { it.asignaciones(null) }
        sesion.limpiar()
        llamar { it.asignaciones(null) }

        assertEquals("Bearer abc", servidor.takeRequest().getHeader("Authorization"))
        assertNull(servidor.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `el logout conserva su propio encabezado aunque haya otra sesion`() {
        servidor.enqueue(MockResponse().setResponseCode(204))
        sesion.token = "nuevo"

        llamar { it.logout("Bearer viejo") }

        assertEquals("Bearer viejo", servidor.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `400 usa el mensaje del servidor`() {
        servidor.enqueue(json(400, """{"error":"Falta la clave","campo":"clave"}"""))

        assertEquals(ApiResult.Error(400, "Falta la clave", "clave"), llamar { it.salud() })
    }

    @Test
    fun `401 es sesion invalida`() {
        servidor.enqueue(json(401, ""))

        assertEquals(ApiResult.Error(401, ErroresApi.MSG_SESION_EXPIRADA), llamar { it.salud() })
    }

    @Test
    fun `403 sin cuerpo usa el mensaje generico de permiso`() {
        servidor.enqueue(MockResponse().setResponseCode(403))

        assertEquals(ApiResult.Error(403, ErroresApi.MSG_SIN_PERMISO), llamar { it.informes(null) })
    }

    @Test
    fun `404 es no encontrado`() {
        servidor.enqueue(json(404, """{"error":"No existe el contenido"}"""))

        assertEquals(ApiResult.Error(404, "No existe el contenido"), llamar { it.contenido("C9") })
    }

    @Test
    fun `409 de una regla de negocio trae mensaje y campo`() {
        servidor.enqueue(json(409, """{"error":"Ya hay una unidad aprobada","campo":"asignatura"}"""))

        val r = llamar { it.aprobarContenido("C1", ObservacionRequest("")) }

        assertEquals(ApiResult.Error(409, "Ya hay una unidad aprobada", "asignatura"), r)
    }

    @Test
    fun `422 con campo`() {
        servidor.enqueue(json(422, """{"error":"Máximo fuera de rango","campo":"maxIntentos"}"""))

        assertEquals(ApiResult.Error(422, "Máximo fuera de rango", "maxIntentos"), llamar { it.asignar("A", AsignarRequest()) })
    }

    @Test
    fun `500 con HTML usa el mensaje generico sin lanzar`() {
        servidor.enqueue(MockResponse().setResponseCode(500).setBody("<html>Error</html>"))

        assertEquals(ApiResult.Error(500, ErroresApi.MSG_SERVIDOR), llamar { it.salud() })
    }

    @Test
    fun `200 con JSON mal formado es respuesta invalida`() {
        servidor.enqueue(json(200, "{no es json"))

        assertEquals(ApiResult.Error(0, ErroresApi.MSG_RESPUESTA_INVALIDA), llamar { it.salud() })
    }

    @Test
    fun `un servidor que no responde termina por tiempo agotado`() {
        servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

        assertEquals(ApiResult.SinConexion(ErroresApi.MSG_TIEMPO_AGOTADO), llamar { it.salud() })
    }

    @Test
    fun `servidor apagado es sin conexion`() {
        servidor.shutdown()

        assertEquals(ApiResult.SinConexion(ErroresApi.MSG_SIN_CONEXION), llamar { it.salud() })
    }

    @Test
    fun `resultados CSV devuelve el texto tal cual`() {
        val csv = "Curso;Estudiante ID;Estudiante\r\n3° básico A;EST-001;Estudiante 1\r\n"
        servidor.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "text/csv; charset=utf-8").setBody(csv))

        assertEquals(ApiResult.Exito(csv), llamar { it.resultadosCsv("3° básico A").string() })
    }

    @Test
    fun `http hacia un servidor publico se rechaza sin enviar nada`() {
        val publico = ApiClient.crearServicio("http://ejemplo.com/", sesion)

        val r = runBlocking { llamarApi { publico.salud() } }

        assertEquals(ApiResult.Error(0, UrlServidor.MSG_HTTP_PUBLICO), r)
        assertEquals(0, servidor.requestCount)
    }

    @Test
    fun `el cliente usa los tiempos de espera configurados`() {
        val cliente = ApiClient.crearOkHttp(SesionApi(), conexionSeg = 7, lecturaSeg = 9)

        assertEquals(7_000, cliente.connectTimeoutMillis)
        assertEquals(9_000, cliente.readTimeoutMillis)
        assertTrue(cliente.interceptors.first() is ProteccionHttpInterceptor)
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
    }
}