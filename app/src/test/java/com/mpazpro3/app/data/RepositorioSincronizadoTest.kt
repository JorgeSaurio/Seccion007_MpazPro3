package com.mpazpro3.app.data

import com.mpazpro3.app.data.remote.ActividadDto
import com.mpazpro3.app.data.remote.AlternativaDto
import com.mpazpro3.app.data.remote.ColaPendientesMemoria
import com.mpazpro3.app.data.remote.ContenidoDto
import com.mpazpro3.app.data.remote.ContenidoResponse
import com.mpazpro3.app.data.remote.DesafioResponse
import com.mpazpro3.app.data.remote.EstudianteDto
import com.mpazpro3.app.data.remote.FuenteRemota
import com.mpazpro3.app.data.remote.InformeDto
import com.mpazpro3.app.data.remote.InformeResponse
import com.mpazpro3.app.data.remote.LoginResponse
import com.mpazpro3.app.data.remote.MaterialResponse
import com.mpazpro3.app.data.remote.OperacionPendiente
import com.mpazpro3.app.data.remote.SeguimientoDto
import com.mpazpro3.app.data.remote.SesionApi
import com.mpazpro3.app.data.remote.UsuarioDto
import com.mpazpro3.app.domain.ReglasAcceso
import com.mpazpro3.app.domain.ReglasContenido
import com.mpazpro3.app.model.EstadoAprobacion
import com.mpazpro3.app.model.EstadoValidacion
import com.mpazpro3.app.model.Perfil
import com.mpazpro3.app.model.Resultado
import com.mpazpro3.app.model.Usuario
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * E3-T5: el repositorio del modo servidor contra un ApiService falso. La API manda y la copia local
 * (aquí en memoria) la sigue; sin conexión nada se registra a medias.
 */
class RepositorioSincronizadoTest {

    private val api = FakeApiService()
    private val cache = FakeCacheLocal()
    private val cola = ColaPendientesMemoria()
    private val red = FakeConectividad()
    private val sesion = SesionApi()
    private val repo = RepositorioSincronizado(FuenteRemota({ api }, red, sesion), cache, cola, red, sesion)

    private val docente = Usuario("U2", "Docente", "docente.3basicoA@mpazpro3.cl", "h", Perfil.DOCENTE, "3° básico A")
    private val c2 = ContenidoDto(
        id = "C2", asignatura = "MATEMATICA", unidad = "U1", objetivoAprendizaje = "OA",
        ejeCurricular = "Números", recursoReferencia = "Bases", estado = "APROBADO"
    )
    private val seguimiento = SeguimientoDto(estudianteId = "EST-001", contenidoId = "C2", estado = "EN_PROGRESO")
    private val informe = InformeDto(id = "INF-EST-001", estudianteId = "EST-001", rendimiento = "1 de 1", estado = "VALIDADO")

    private fun programarDescargaCompleta() {
        api.programar("contenidos") { listOf(c2) }
        api.programar("recursos") { emptyList<Any>() }
        api.programar("actividades") {
            listOf(ActividadDto("A1", "C2", "¿?", listOf(AlternativaDto("3", true)), "FACIL", 1, false))
        }
        api.programar("asignaciones") { emptyList<Any>() }
        api.programar("estudiantes") { listOf(EstudianteDto("EST-001", "Estudiante 1", "3° básico A")) }
        api.programar("seguimientos") { listOf(seguimiento) }
        api.programar("informes") { emptyList<Any>() }
    }

    // ------------------------------------------------------------------ sincronizar (API -> copia local)

    @Test
    fun `sincronizar con servidor reemplaza la copia con exactamente lo recibido`() = runTest {
        sesion.token = "tok"
        programarDescargaCompleta()

        val estado = repo.sincronizar(docente)

        assertEquals(EstadoSync.Ok, estado)
        assertEquals(1, cache.reemplazos)
        assertEquals(listOf("C2"), cache.instantanea?.contenidos?.map { it.id })
        assertEquals(listOf("EST-001"), cache.instantanea?.estudiantes?.map { it.id })
    }

    @Test
    fun `sincronizar sin red no llama a la API ni toca la copia`() = runTest {
        sesion.token = "tok"
        red.hayRed = false

        val estado = repo.sincronizar(docente)

        assertTrue(estado is EstadoSync.SinConexion)
        assertTrue(api.llamadas.isEmpty())
        assertEquals(0, cache.reemplazos)
    }

    @Test
    fun `sincronizar con un error 500 no deja una copia a medias`() = runTest {
        sesion.token = "tok"
        programarDescargaCompleta()
        api.programar("informes") { throw errorServidor(500, "falla interna") }

        val estado = repo.sincronizar(docente)

        assertEquals(EstadoSync.Error("falla interna"), estado)
        assertEquals(0, cache.reemplazos)
    }

    @Test
    fun `sincronizar pide solo lo que el perfil puede ver`() = runTest {
        sesion.token = "tok"
        programarDescargaCompleta()

        repo.sincronizar(docente.copy(perfil = Perfil.UTP))
        assertEquals(0, api.cantidad("estudiantes") + api.cantidad("informes") + api.cantidad("seguimientos"))

        api.llamadas.clear()
        repo.sincronizar(docente.copy(perfil = Perfil.ESTUDIANTE))
        assertEquals(6, api.llamadas.size)
        assertEquals(0, api.cantidad("informes"))

        api.llamadas.clear()
        repo.sincronizar(docente)
        assertEquals(7, api.llamadas.size)
    }

    @Test
    fun `si Room falla al guardar la copia el estado es Error`() = runTest {
        sesion.token = "tok"
        programarDescargaCompleta()
        cache.fallarAlGuardar = true

        assertEquals(EstadoSync.Error(RepositorioSincronizado.MSG_COPIA_NO_GUARDADA), repo.sincronizar(docente))
    }

    // ------------------------------------------------------------------ acceso (RF-00)

    @Test
    fun `login correcto guarda el token y el usuario en la copia local`() = runTest {
        api.programar("login") {
            LoginResponse("tok-123", UsuarioDto("U1", "UTP", "utp@mpazpro3.cl", "UTP"))
        }

        val r = repo.iniciarSesion("  utp@mpazpro3.cl ", "utp123")

        assertTrue(r is ResultadoLogin.Exito && r.enLinea)
        assertEquals("tok-123", sesion.token)
        assertEquals("utp@mpazpro3.cl", api.ultimoLogin?.usuario)
        assertEquals(ReglasAcceso.hashClave("utp123"), cache.usuarios.single().claveHash)
    }

    @Test
    fun `login con clave incorrecta es Rechazado con el mensaje del servidor y sin token`() = runTest {
        api.programar("login") { throw errorServidor(401, "Usuario o clave incorrectos") }

        val r = repo.iniciarSesion("utp@mpazpro3.cl", "mala")

        assertEquals(ResultadoLogin.Rechazado("Usuario o clave incorrectos", null), r)
        assertFalse(sesion.activa)
    }

    @Test
    fun `login sin red entra con los datos guardados y si no hay datos falla`() = runTest {
        red.hayRed = false
        assertTrue(repo.iniciarSesion("utp@mpazpro3.cl", "utp123") is ResultadoLogin.Falla)

        cache.usuarios += Usuario("U1", "UTP", "utp@mpazpro3.cl", ReglasAcceso.hashClave("utp123"), Perfil.UTP)
        val r = repo.iniciarSesion("UTP@mpazpro3.cl", "utp123")

        assertTrue(r is ResultadoLogin.Exito && !r.enLinea)
        assertFalse(sesion.activa)
    }

    @Test
    fun `cerrar sesion limpia el token aunque el servidor no responda`() = runTest {
        sesion.token = "tok"
        api.programar("logout") { throw IOException("caído") }

        repo.cerrarSesion()

        assertFalse(sesion.activa)
        assertEquals("Bearer tok", api.ultimoLogout)
    }

    // ------------------------------------------------------------------ escrituras

    @Test
    fun `aprobar con 409 de RN-04 muestra el mensaje del servidor y no cambia la copia`() = runTest {
        sesion.token = "tok"
        api.programar("aprobarContenido") { throw errorServidor(409, "Ya existe una unidad aprobada para esta asignatura.") }

        val r = repo.aprobarContenido("C1", "")

        assertEquals(Resultado.error("Ya existe una unidad aprobada para esta asignatura."), r)
        assertTrue(cache.contenidos.isEmpty())
    }

    @Test
    fun `aprobar correcto refleja el nuevo estado en la copia`() = runTest {
        sesion.token = "tok"
        api.programar("aprobarContenido") { ContenidoResponse("Contenido aprobado", c2) }

        val r = repo.aprobarContenido("C2", "Listo")

        assertEquals(Resultado.ok("Contenido aprobado"), r)
        assertEquals(EstadoAprobacion.APROBADO, cache.contenidos.single().estado)
        assertEquals("Listo", api.ultimaObservacion?.observacion)
    }

    @Test
    fun `rechazar sin motivo no llama al servidor`() = runTest {
        sesion.token = "tok"

        val r = repo.rechazarContenido("C1", "  ")

        assertEquals(Resultado.error(ReglasContenido.MENSAJE_MOTIVO_OBLIGATORIO), r)
        assertEquals(0, api.cantidad("rechazarContenido"))
    }

    @Test
    fun `asignar un contenido no autorizado no cambia la copia`() = runTest {
        sesion.token = "tok"
        api.programar("asignar") { throw errorServidor(409, "El contenido C1 no está autorizado por UTP") }

        val r = repo.asignarAlCurso("3° básico A", listOf("C1", "C1"), 2)

        assertEquals(Resultado.error("El contenido C1 no está autorizado por UTP"), r)
        assertTrue(cache.asignaciones.isEmpty())
        assertEquals(listOf("C1"), api.ultimaAsignacion?.contenidoIds)
    }

    @Test
    fun `evaluacion sin intentos o sin red nunca registra un intento`() = runTest {
        sesion.token = "tok"
        api.programar("enviarEvaluacion") { throw errorServidor(409, "Ya usaste todos tus intentos de esta evaluación.") }

        val sinIntentos = repo.enviarEvaluacion("EST-001", "C2", mapOf("E1" to 0))
        red.hayRed = false
        val sinRed = repo.enviarEvaluacion("EST-001", "C2", mapOf("E1" to 0))

        assertEquals(Resultado.error("Ya usaste todos tus intentos de esta evaluación."), sinIntentos)
        assertFalse(sinRed.exito)
        assertTrue(sinRed.mensaje.contains(RepositorioSincronizado.MSG_EVALUACION_SIN_CONEXION))
        assertTrue(cache.seguimientos.isEmpty())
        assertEquals(1, api.cantidad("enviarEvaluacion"))
    }

    @Test
    fun `responder desafio devuelve lo que dice el servidor`() = runTest {
        sesion.token = "tok"
        api.programar("responderDesafio") { DesafioResponse(esCorrecta = true, numeroIntento = 1, seguimiento = seguimiento) }

        assertEquals(RespuestaDesafio(true), repo.responderDesafio("EST-001", "A1", 0))
        assertEquals(1, cache.seguimientos.size)

        api.programar("responderDesafio") { throw errorServidor(403, "Este contenido no está asignado a tu curso.") }
        assertEquals(RespuestaDesafio(null, "Este contenido no está asignado a tu curso."), repo.responderDesafio("EST-001", "A1", 0))
    }

    @Test
    fun `informe ya validado es conflicto y validar refleja el estado`() = runTest {
        sesion.token = "tok"
        api.programar("generarInforme") { throw errorServidor(409, "Este informe ya fue validado y no se puede regenerar.") }
        api.programar("validarInforme") { InformeResponse("Informe validado", informe) }

        val generar = repo.generarInforme("EST-001")
        val validar = repo.validarInforme("INF-EST-001")

        assertEquals(Resultado.error("Este informe ya fue validado y no se puede regenerar."), generar)
        assertEquals(Resultado.ok("Informe validado"), validar)
        assertEquals(EstadoValidacion.VALIDADO, cache.informes.single().estado)
    }

    @Test
    fun `una respuesta del servidor con datos desconocidos no cierra la app`() = runTest {
        sesion.token = "tok"
        api.programar("aprobarContenido") { ContenidoResponse("ok", c2.copy(estado = "ARCHIVADO")) }

        val r = repo.aprobarContenido("C2", "")

        assertFalse(r.exito)
        assertTrue(cache.contenidos.isEmpty())
    }

    // ------------------------------------------------------------------ sin conexión: cola de pendientes

    @Test
    fun `material revisado sin red queda en la cola y se envia al sincronizar`() = runTest {
        red.hayRed = false

        val r = repo.confirmarMaterialRevisado("EST-001", "C2")

        assertTrue(r.exito)
        assertEquals(RepositorioSincronizado.MSG_GUARDADO_SIN_CONEXION, r.mensaje)
        assertEquals(OperacionPendiente.Tipo.MATERIAL_REVISADO, cola.todas().single().tipo)

        red.hayRed = true
        sesion.token = "tok"
        programarDescargaCompleta()
        api.programar("materialRevisado") { MaterialResponse("Material revisado", seguimiento) }
        repo.sincronizar(docente.copy(id = "EST-001", perfil = Perfil.ESTUDIANTE))

        assertEquals(1, api.cantidad("materialRevisado"))
        assertTrue(cola.todas().isEmpty())
    }

    @Test
    fun `desafio sin red se guarda en el dispositivo y si no es valido no se encola`() = runTest {
        red.hayRed = false

        val guardada = repo.responderDesafio("EST-001", "A1", 0)
        cache.respuestaLocal = null
        val invalida = repo.responderDesafio("EST-001", "A9", 0)

        assertEquals(RespuestaDesafio(true, RepositorioSincronizado.MSG_GUARDADO_SIN_CONEXION, guardadaSinConexion = true), guardada)
        assertNull(invalida.esCorrecta)
        assertEquals(1, cola.todas().size)
    }

    @Test
    fun `una operacion pendiente rechazada por el servidor se descarta con aviso`() = runTest {
        cola.agregar(OperacionPendiente(tipo = OperacionPendiente.Tipo.MATERIAL_REVISADO, estudianteId = "EST-001", contenidoId = "C4"))
        sesion.token = "tok"
        programarDescargaCompleta()
        api.programar("materialRevisado") { throw errorServidor(403, "Este contenido no está asignado a tu curso.") }

        repo.sincronizar(docente.copy(id = "EST-001", perfil = Perfil.ESTUDIANTE))

        assertTrue(cola.todas().isEmpty())
        assertTrue(repo.aviso.value.orEmpty().contains("no está asignado"))
    }
}