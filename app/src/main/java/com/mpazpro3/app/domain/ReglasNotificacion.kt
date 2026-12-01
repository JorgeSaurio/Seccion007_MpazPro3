package com.mpazpro3.app.domain

/** Qué muestra la tarjeta "Avisos de logros" del inicio del estudiante. */
enum class EstadoAvisos { OCULTA, OFRECER, RECHAZADOS }

/** Título y texto de una notificación de logro. */
data class AvisoLogro(val titulo: String, val texto: String)

/**
 * Reglas del segundo recurso nativo, la notificación de logro, como funciones PURAS (sin Android),
 * probadas en ReglasNotificacionTest. La parte de Android está en ui/components/Notificaciones.kt.
 */
object ReglasNotificacion {

    /** Desde Android 13 (API 33) mostrar notificaciones exige el permiso POST_NOTIFICATIONS en tiempo de ejecución. */
    const val SDK_CON_PERMISO = 33

    const val ID_CANAL = "logros"
    const val NOMBRE_CANAL = "Logros de aprendizaje"
    const val DESCRIPCION_CANAL = "Avisa cuando terminas una evaluación final."

    const val TITULO_GENERICO = "¡Terminaste la evaluación!"

    fun requierePermiso(sdk: Int): Boolean = sdk >= SDK_CON_PERMISO

    /**
     * La tarjeta se oculta si el sistema no pide permiso o si ya está concedido; si el estudiante
     * lo rechazó se explica cómo activarlo después, sin volver a insistir.
     */
    fun estadoTarjeta(sdk: Int, concedido: Boolean, rechazado: Boolean): EstadoAvisos = when {
        !requierePermiso(sdk) || concedido -> EstadoAvisos.OCULTA
        rechazado -> EstadoAvisos.RECHAZADOS
        else -> EstadoAvisos.OFRECER
    }

    /** Aviso al terminar la evaluación final: confirma la finalización (RF-11) sin notas ni juicios (RF-14). */
    fun avisoEvaluacionTerminada(asignatura: String?, mensajeResultado: String): AvisoLogro =
        AvisoLogro(
            titulo = if (asignatura.isNullOrBlank()) TITULO_GENERICO else "¡Terminaste la evaluación de $asignatura!",
            texto = mensajeResultado
        )

    /** Un id estable por contenido: un nuevo intento reemplaza el aviso anterior en vez de acumularlos. */
    fun idNotificacion(contenidoId: String): Int = contenidoId.hashCode() and Int.MAX_VALUE
}