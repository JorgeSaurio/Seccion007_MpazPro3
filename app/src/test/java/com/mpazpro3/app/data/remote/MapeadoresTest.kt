package com.mpazpro3.app.data.remote

import com.mpazpro3.app.data.DatosIniciales
import com.mpazpro3.app.model.EstadoValidacion
import com.mpazpro3.app.model.InformeDocente
import com.mpazpro3.app.model.Perfil
import com.mpazpro3.app.model.RecursoDidactico
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** E3-T3: los mapeadores DTO <-> modelo hacen ida y vuelta sin perder datos. */
class MapeadoresTest {

    @Test
    fun `contenido ida y vuelta con y sin codigo OA`() {
        DatosIniciales.contenidos.forEach { contenido ->
            assertEquals(contenido, contenido.aDto().aDominio())
            assertEquals(contenido.copy(codigoOA = null), contenido.copy(codigoOA = null).aDto().aDominio())
        }
    }

    @Test
    fun `actividad conserva alternativas dificultad orden y tipo`() {
        DatosIniciales.actividades.forEach { assertEquals(it, it.aDto().aDominio()) }
        val e1 = DatosIniciales.actividades.first { it.id == "E1" }.aDto()
        assertEquals(true, e1.esEvaluacionFinal)
        assertEquals("MEDIO", e1.dificultad)
    }

    @Test
    fun `seguimiento conserva material intentos estado y respuestas`() {
        DatosIniciales.seguimientos.forEach { assertEquals(it, it.aDto().aDominio()) }
    }

    @Test
    fun `informe conserva listas y estado`() {
        val informe = InformeDocente(
            id = "INF-EST-002", estudianteId = "EST-002", rendimiento = "5 de 6 correctas",
            fortalezas = listOf("Respondió bien centenas"), aspectosAReforzar = listOf("Practicar comparar números"),
            fecha = "29-11-2026", estado = EstadoValidacion.VALIDADO
        )

        assertEquals(informe, informe.aDto().aDominio())
        assertEquals("VALIDADO", informe.aDto().estado)
    }

    @Test
    fun `usuario usa el hash recibido y el perfil y nunca envia la clave`() {
        val usuario = UsuarioDto("U2", "Docente", "docente@mpazpro3.cl", "DOCENTE", "3° básico A").aDominio("hash-local")

        assertEquals(Perfil.DOCENTE, usuario.perfil)
        assertEquals("hash-local", usuario.claveHash)
        assertEquals(UsuarioDto("U2", "Docente", "docente@mpazpro3.cl", "DOCENTE", "3° básico A"), usuario.aDto())
    }

    @Test
    fun `recurso asignacion y estudiante ida y vuelta`() {
        val recurso = RecursoDidactico("R1", "C2", "t", "e", "ej", "i", null, true)
        assertEquals(recurso, recurso.aDto().aDominio())
        DatosIniciales.asignaciones.forEach { assertEquals(it, it.aDto().aDominio()) }
        DatosIniciales.estudiantes.forEach { assertEquals(it, it.aDto().aDominio()) }
    }

    @Test
    fun `un valor desconocido del servidor es respuesta invalida y no cierra la app`() {
        assertThrows(IllegalArgumentException::class.java) { ContenidoDto(asignatura = "ARTE", estado = "PENDIENTE").aDominio() }
        assertThrows(IllegalArgumentException::class.java) { SeguimientoDto(estado = "ARCHIVADO").aDominio() }

        val resultado = ApiResult.Exito(ContenidoDto(asignatura = "MATEMATICA", estado = "ARCHIVADO")).transformar { it.aDominio() }

        assertEquals(ApiResult.Error(0, ErroresApi.MSG_RESPUESTA_INVALIDA), resultado)
    }
}