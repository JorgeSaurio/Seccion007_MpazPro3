package com.mpazpro3.app.data

import android.util.Log
import com.mpazpro3.app.BuildConfig

/**
 * Registro central de errores internos. Escribe en Logcat con una etiqueta fija para poder
 * diagnosticar fallos que se muestran al usuario como un mensaje genérico.
 *
 * La escritura solo ocurre en builds depurables: en release queda desactivada, así que no expone
 * información en producción. No registra datos personales ni claves, solo la causa técnica del fallo.
 *
 * `error` nunca lanza: el registro es auxiliar y jamás debe provocar que la app falle (por ejemplo,
 * si `android.util.Log` no está disponible en un entorno de pruebas JVM).
 */
object Registro {
    private const val ETIQUETA = "MpazPro3"

    fun error(contexto: String, causa: Throwable) {
        if (!BuildConfig.DEBUG) return
        try {
            android.util.Log.e(ETIQUETA, contexto, causa)
        } catch (_: Throwable) {
            // El registro es best-effort: si falla, se ignora.
        }
    }
}
