package com.mpazpro3.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** Barra de progreso de los desafíos (retroalimentación de la entrega 2, punto 4). */
class ReglasDesafioAvanceTest {

    private val delta = 0.0001f

    @Test
    fun `al comenzar sin responder el avance es cero`() {
        assertEquals(0f, ReglasDesafio.fraccionAvance(indiceActual = 0, actualRespondido = false, total = 3), delta)
    }

    @Test
    fun `responder el desafio actual suma un paso`() {
        assertEquals(1f / 3, ReglasDesafio.fraccionAvance(indiceActual = 0, actualRespondido = true, total = 3), delta)
        assertEquals(2f / 3, ReglasDesafio.fraccionAvance(indiceActual = 1, actualRespondido = true, total = 3), delta)
    }

    @Test
    fun `responder el ultimo desafio completa la barra`() {
        assertEquals(1f, ReglasDesafio.fraccionAvance(indiceActual = 2, actualRespondido = true, total = 3), delta)
    }

    @Test
    fun `valores fuera de rango no superan el cien por ciento ni bajan de cero`() {
        assertEquals(1f, ReglasDesafio.fraccionAvance(indiceActual = 9, actualRespondido = true, total = 3), delta)
        assertEquals(0f, ReglasDesafio.fraccionAvance(indiceActual = -4, actualRespondido = false, total = 3), delta)
    }

    @Test
    fun `sin desafios el avance es cero`() {
        assertEquals(0f, ReglasDesafio.fraccionAvance(indiceActual = 0, actualRespondido = true, total = 0), delta)
    }
}