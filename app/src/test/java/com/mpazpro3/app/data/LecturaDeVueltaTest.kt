package com.mpazpro3.app.data

import com.mpazpro3.app.domain.ReglasDesafio
import com.mpazpro3.app.domain.ReglasEvaluacion
import com.mpazpro3.app.domain.ReglasProgreso
import com.mpazpro3.app.model.SeguimientoAvance
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Retroalimentación de la entrega 2, punto 1: lo que se guarda se LEE DE VUELTA y alimenta el
 * progreso (RF-11), la revisión de respuestas (RF-10) y los intentos de la evaluación (RF-09).
 * Cada prueba escribe con RepositorioLocal y luego vuelve a leer la base, igual que hace Room.
 */
class LecturaDeVueltaTest {

    private val almacen = AlmacenLocalMemoria()
    private val repo = RepositorioLocal(almacen, ahora = { 1_800_000_000_000L }, fechaDeHoy = { "29-11-2026" })

    private suspend fun seguimientoLeido(): SeguimientoAvance =
        almacen.leer().seguimientos.first { it.estudianteId == ESTUDIANTE && it.contenidoId == CONTENIDO }

    private suspend fun actividadesDelContenido() = almacen.leer().actividades.filter { it.contenidoId == CONTENIDO }

    @Test
    fun `el progreso se calcula con lo guardado material y desafio`() = runTest {
        repo.confirmarMaterialRevisado(ESTUDIANTE, CONTENIDO)
        repo.responderDesafio(ESTUDIANTE, "A1", 0)

        val avance = ReglasProgreso.progresoContenido(seguimientoLeido(), actividadesDelContenido())

        // (material 1 + desafío 1) / (1 + 3 desafíos + 1 evaluación)
        assertEquals(2f / 5, avance, 0.0001f)
    }

    @Test
    fun `la revision muestra la ultima respuesta guardada de cada desafio`() = runTest {
        repo.responderDesafio(ESTUDIANTE, "A1", 1)
        repo.responderDesafio(ESTUDIANTE, "A1", 0)

        val vigentes = ReglasProgreso.respuestasVigentes(seguimientoLeido().respuestas, actividadesDelContenido())

        assertEquals(1, vigentes.size)
        assertTrue(vigentes.single().esCorrecta)
        assertEquals(ReglasDesafio.siguienteNumeroIntento(1), vigentes.single().numeroIntento)
    }

    @Test
    fun `los intentos restantes salen de la evaluacion guardada`() = runTest {
        val r = repo.enviarEvaluacion(ESTUDIANTE, CONTENIDO, mapOf("E1" to 0, "E2" to 1))

        assertTrue(r.exito)
        assertEquals(1, ReglasEvaluacion.intentosRestantes(MAXIMO_AS1, seguimientoLeido().intentosEvaluacionUsados))
    }

    @Test
    fun `la revision de la evaluacion usa solo el ultimo intento guardado`() = runTest {
        repo.enviarEvaluacion(ESTUDIANTE, CONTENIDO, mapOf("E1" to 1, "E2" to 1))
        repo.enviarEvaluacion(ESTUDIANTE, CONTENIDO, mapOf("E1" to 0, "E2" to 0))

        val evaluacion = ReglasProgreso.respuestasVigentes(seguimientoLeido().respuestas, actividadesDelContenido())

        assertEquals(listOf("E1", "E2"), evaluacion.map { it.actividadId })
        assertTrue(evaluacion.all { it.esCorrecta && it.numeroIntento == 2 })
    }

    @Test
    fun `sin intentos guardados disponibles no se registra un tercer envio`() = runTest {
        repeat(MAXIMO_AS1) { repo.enviarEvaluacion(ESTUDIANTE, CONTENIDO, mapOf("E1" to 0, "E2" to 0)) }

        val tercero = repo.enviarEvaluacion(ESTUDIANTE, CONTENIDO, mapOf("E1" to 0, "E2" to 0))

        assertFalse(tercero.exito)
        assertEquals(ReglasEvaluacion.MENSAJE_SIN_INTENTOS, tercero.mensaje)
        assertEquals(MAXIMO_AS1, seguimientoLeido().intentosEvaluacionUsados)
    }

    private companion object {
        const val ESTUDIANTE = "EST-001"
        const val CONTENIDO = "C2"
        const val MAXIMO_AS1 = 2
    }
}