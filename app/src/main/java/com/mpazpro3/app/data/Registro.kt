package com.mpazpro3.app.data

import android.util.Log
import com.mpazpro3.app.BuildConfig

/**
 * Registro central de errores internos. Escribe en Logcat con una etiqueta fija para poder
 * diagnosticar fallos que se muestran al usuario como un mensaje genérico.
 *
 * La escritura solo ocurre en builds depurables: en release R8 elimina la llamada (Log está en la
 * lista de métodos vaciados por `proguard-android-optimize.txt`), así que no expone información en
 * producción. No registra datos personales ni claves, solo la causa técnica del fallo.
 */
object Registro {
    private const val ETIQUETA = "MpazPro3"

    fun error(contexto: String, causa: Throwable) {
        if (BuildConfig.DEBUG) Log.e(ETIQUETA, contexto, causa)
    }
}
