package com.mpazpro3.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** Validación por campo con íconos (retroalimentación de la entrega 2, punto 3). */
class ReglasFormularioTest {

    @Test
    fun `campo con mensaje de error queda en estado ERROR aunque tenga texto`() {
        assertEquals(EstadoCampo.ERROR, ReglasFormulario.estadoCampo("est001", "Usuario o clave incorrectos"))
        assertEquals(EstadoCampo.ERROR, ReglasFormulario.estadoCampo("", ReglasAcceso.MENSAJE_USUARIO_VACIO))
    }

    @Test
    fun `campo con texto y sin error queda VALIDO`() {
        assertEquals(EstadoCampo.VALIDO, ReglasFormulario.estadoCampo("est001", null))
    }

    @Test
    fun `campo vacio o solo con espacios y sin error queda NEUTRO`() {
        assertEquals(EstadoCampo.NEUTRO, ReglasFormulario.estadoCampo("", null))
        assertEquals(EstadoCampo.NEUTRO, ReglasFormulario.estadoCampo("   ", null))
    }

    @Test
    fun `el formulario de login marca cada campo vacio con su propio error`() {
        val errores = ReglasAcceso.validarCampos(usuario = "  ", clave = "")

        assertEquals(EstadoCampo.ERROR, ReglasFormulario.estadoCampo("  ", errores.usuario))
        assertEquals(EstadoCampo.ERROR, ReglasFormulario.estadoCampo("", errores.clave))
    }
}