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
<<<<<<<<<< FIN DEL CÓDIGO (no copies esta línea) <<<<<<<<<<

****************************************************************************************************
PASO 7 — ARCHIVO EXISTENTE (reemplazar completo)
Archivo: Seccion007_MpazPro3\app\src\main\java\com\mpazpro3\app\domain\ReglasProgreso.kt
****************************************************************************************************

QUÉ HACE:
Fórmula de avance y respuestas vigentes (RF-06, RF-10, RF-11).

POR QUÉ VA EN ESTA RUTA:
Regla de negocio pura: domain/.

QUÉ CAMBIÓ RESPECTO DEL ARCHIVO ANTERIOR:
Se elimina el operador "!!" (prohibido por la guía): "map { ...maxByOrNull{}!! }" pasa a
"mapNotNull { ...maxByOrNull{} }". Mismo resultado, sin riesgo de NullPointerException.

ACCIÓN: Abre el archivo, borra TODO su contenido y pega el código de abajo completo.

>>>>>>>>>> INICIO DEL CÓDIGO (no copies esta línea) >>>>>>>>>>
package com.mpazpro3.app.domain

import com.mpazpro3.app.model.Actividad
import com.mpazpro3.app.model.EstadoAvance
import com.mpazpro3.app.model.RespuestaEstudiante
import com.mpazpro3.app.model.SeguimientoAvance

/**
 * Reglas de progreso y de respuestas vigentes (RF-06, RF-10, RF-11) como funciones PURAS.
 *
 * Fórmula del avance de un contenido (queda documentada también en el README):
 *
 *   avance = (material revisado + desafíos distintos respondidos + evaluación rendida)
 *            / (1 + cantidad de desafíos + 1)
 *
 * Responder de nuevo un desafío NO suma otra vez; el valor se limita entre 0.0 y 1.0.
 * El avance general de un estudiante es el promedio del avance de los contenidos asignados a su curso.
 */
object ReglasProgreso {

    /**
     * Respuestas vigentes de un estudiante en un contenido:
     *  - de cada desafío, la última respuesta (el mayor numeroIntento);
     *  - de la evaluación final, las respuestas del ÚLTIMO intento rendido.
     * Salen primero los desafíos (por dificultad y orden) y luego la evaluación (por orden).
     */
    fun respuestasVigentes(
        respuestas: List<RespuestaEstudiante>,
        actividades: List<Actividad>
    ): List<RespuestaEstudiante> {
        val porId = actividades.associateBy { it.id }

        val desafios = respuestas
            .filter { porId[it.actividadId]?.esEvaluacionFinal == false }
            .groupBy { it.actividadId }
            .mapNotNull { (_, intentos) -> intentos.maxByOrNull { it.numeroIntento } }
            .sortedWith(
                compareBy<RespuestaEstudiante>(
                    { porId.getValue(it.actividadId).dificultad.ordinal },
                    { porId.getValue(it.actividadId).orden }
                )
            )

        val deEvaluacion = respuestas.filter { porId[it.actividadId]?.esEvaluacionFinal == true }
        val ultimoIntento = deEvaluacion.maxOfOrNull { it.numeroIntento }
        val evaluacion = deEvaluacion
            .filter { it.numeroIntento == ultimoIntento }
            .groupBy { it.actividadId }
            .map { (_, repetidas) -> repetidas.last() }
            .sortedBy { porId.getValue(it.actividadId).orden }

        return desafios + evaluacion
    }

    /** Avance (0.0 a 1.0) del estudiante en un contenido. */
    fun progresoContenido(seguimiento: SeguimientoAvance?, actividadesDelContenido: List<Actividad>): Float {
        if (seguimiento == null) return 0f
        val desafios = actividadesDelContenido.filter { !it.esEvaluacionFinal }
        val hayEvaluacion = actividadesDelContenido.any { it.esEvaluacionFinal }

        val pasosTotales = 1 + desafios.size + (if (hayEvaluacion) 1 else 0)
        val idsDesafios = desafios.map { it.id }.toSet()
        val desafiosRespondidos = seguimiento.respuestas
            .map { it.actividadId }
            .filter { it in idsDesafios }
            .toSet()
            .size
        val material = if (seguimiento.materialRevisado) 1 else 0
        val evaluacion = if (hayEvaluacion && seguimiento.intentosEvaluacionUsados > 0) 1 else 0

        return ((material + desafiosRespondidos + evaluacion).toFloat() / pasosTotales).coerceIn(0f, 1f)
    }

    /** Avance general: promedio de los avances por contenido (0 si no hay contenidos). */
    fun progresoGeneral(progresosPorContenido: List<Float>): Float =
        if (progresosPorContenido.isEmpty()) 0f else progresosPorContenido.average().toFloat().coerceIn(0f, 1f)

    /** Al trabajar un contenido por primera vez el estado pasa de NO_INICIADO a EN_PROGRESO; los demás no cambian. */
    fun estadoAlTrabajar(estado: EstadoAvance): EstadoAvance =
        if (estado == EstadoAvance.NO_INICIADO) EstadoAvance.EN_PROGRESO else estado

    /** Porcentaje entero (0 a 100) para mostrar el avance. */
    fun porcentaje(avance: Float): Int = (avance.coerceIn(0f, 1f) * 100f + 0.5f).toInt()

    /** Cantidad de respuestas correctas entre las vigentes. */
    fun contarCorrectas(vigentes: List<RespuestaEstudiante>): Int = vigentes.count { it.esCorrecta }
}