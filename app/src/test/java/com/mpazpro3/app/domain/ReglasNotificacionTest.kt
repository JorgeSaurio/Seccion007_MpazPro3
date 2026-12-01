package com.mpazpro3.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Segundo recurso nativo: notificación de logro con su permiso (retroalimentación de la entrega 2, punto 2). */
class ReglasNotificacionTest {

    @Test
    fun `desde Android 13 se requiere permiso y antes no`() {
        assertTrue(ReglasNotificacion.requierePermiso(ANDROID_13))
        assertTrue(ReglasNotificacion.requierePermiso(ANDROID_15))
        assertFalse(ReglasNotificacion.requierePermiso(ANDROID_12))
        assertFalse(ReglasNotificacion.requierePermiso(ANDROID_7))
    }

    @Test
    fun `sin permiso concedido en Android 13 se ofrece activar los avisos`() {
        assertEquals(EstadoAvisos.OFRECER, ReglasNotificacion.estadoTarjeta(ANDROID_13, concedido = false, rechazado = false))
    }

    @Test
    fun `con permiso concedido o en Android 12 la tarjeta se oculta`() {
        assertEquals(EstadoAvisos.OCULTA, ReglasNotificacion.estadoTarjeta(ANDROID_13, concedido = true, rechazado = false))
        assertEquals(EstadoAvisos.OCULTA, ReglasNotificacion.estadoTarjeta(ANDROID_12, concedido = false, rechazado = false))
    }

    @Test
    fun `si el estudiante rechaza el permiso no se vuelve a insistir`() {
        assertEquals(EstadoAvisos.RECHAZADOS, ReglasNotificacion.estadoTarjeta(ANDROID_13, concedido = false, rechazado = true))
    }

    @Test
    fun `el aviso nombra la asignatura y conserva el mensaje del resultado`() {
        val mensaje = "¡Terminaste la evaluación! Respondiste bien 2 de 2. Intentos restantes: 1."

        val aviso = ReglasNotificacion.avisoEvaluacionTerminada("Matemática", mensaje)

        assertEquals("¡Terminaste la evaluación de Matemática!", aviso.titulo)
        assertEquals(mensaje, aviso.texto)
    }

    @Test
    fun `sin asignatura conocida se usa un titulo generico`() {
        assertEquals(ReglasNotificacion.TITULO_GENERICO, ReglasNotificacion.avisoEvaluacionTerminada(null, "x").titulo)
        assertEquals(ReglasNotificacion.TITULO_GENERICO, ReglasNotificacion.avisoEvaluacionTerminada("  ", "x").titulo)
    }

    @Test
    fun `el id de la notificacion es estable por contenido y nunca negativo`() {
        assertEquals(ReglasNotificacion.idNotificacion("C2"), ReglasNotificacion.idNotificacion("C2"))
        assertNotEquals(ReglasNotificacion.idNotificacion("C1"), ReglasNotificacion.idNotificacion("C2"))
        assertTrue(listOf("C1", "C2", "C3", "C4", "contenido-muy-largo-123").all { ReglasNotificacion.idNotificacion(it) >= 0 })
    }

    private companion object {
        const val ANDROID_7 = 24
        const val ANDROID_12 = 32
        const val ANDROID_13 = 33
        const val ANDROID_15 = 35
    }
}