package com.mpazpro3.app.domain

/** Estado visual de un campo de formulario: decide qué ícono y qué color lo acompañan. */
enum class EstadoCampo { NEUTRO, VALIDO, ERROR }

/** Validación visual por campo (login y formularios) como función PURA, probada en ReglasFormularioTest. */
object ReglasFormulario {

    /**
     * ERROR si el campo tiene un mensaje de error; VALIDO si ya tiene contenido sin errores;
     * NEUTRO si todavía está vacío (no se marca en rojo un campo que el usuario aún no escribe).
     */
    fun estadoCampo(valor: String, error: String?): EstadoCampo = when {
        error != null -> EstadoCampo.ERROR
        valor.isNotBlank() -> EstadoCampo.VALIDO
        else -> EstadoCampo.NEUTRO
    }
}