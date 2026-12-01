package com.mpazpro3.app.domain

import com.mpazpro3.app.model.Actividad

/**
 * Reglas de los desafíos de práctica (RF-08) como funciones PURAS: reciben datos y devuelven un
 * resultado, sin Room, sin pantallas y sin Android.
 */
object ReglasDesafio {

    /**
     * Desafíos de un contenido, SIN la evaluación final, en dificultad progresiva: primero por
     * dificultad (FACIL, MEDIO, DIFICIL) y, dentro de cada una, por "orden".
     */
    fun desafiosDe(actividades: List<Actividad>, contenidoId: String?): List<Actividad> =
        actividades
            .filter { it.contenidoId == contenidoId && !it.esEvaluacionFinal }
            .sortedWith(compareBy<Actividad>({ it.dificultad.ordinal }, { it.orden }))

    /** Preguntas de la evaluación final de un contenido, ordenadas (RF-09). */
    fun evaluacionFinalDe(actividades: List<Actividad>, contenidoId: String?): List<Actividad> =
        actividades
            .filter { it.contenidoId == contenidoId && it.esEvaluacionFinal }
            .sortedBy { it.orden }

    /**
     * ¿La alternativa elegida es la correcta?
     *  - true: correcta; false: incorrecta;
     *  - null: el índice no existe (por ejemplo 5 cuando hay 3 alternativas): no se debe registrar.
     */
    fun esRespuestaCorrecta(actividad: Actividad, indiceAlternativa: Int): Boolean? =
        actividad.alternativas.getOrNull(indiceAlternativa)?.esCorrecta

    /** Reintentos permitidos: el próximo intento es el número de respuestas previas más uno. */
    fun siguienteNumeroIntento(intentosPrevios: Int): Int = intentosPrevios + 1

    /**
     * Avance de la barra de progreso de los desafíos (0.0 a 1.0): desafíos ya superados más el
     * actual si ya fue respondido, sobre el total. Sin desafíos el avance es 0.
     */
    fun fraccionAvance(indiceActual: Int, actualRespondido: Boolean, total: Int): Float {
        if (total <= 0) return 0f
        val completados = indiceActual.coerceIn(0, total) + if (actualRespondido) 1 else 0
        return (completados.toFloat() / total).coerceIn(0f, 1f)
    }
}
