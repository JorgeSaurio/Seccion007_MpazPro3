package com.mpazpro3.app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Utilidades de fecha compartidas por la capa de datos. Centraliza el formato que usa el servidor
 * para los informes (dd-MM-aaaa en zona es-CL) para que no se duplique en cada repositorio.
 */
object Fechas {

    private const val PATRON = "dd-MM-yyyy"

    /** Fecha de hoy en el formato del servidor: `dd-MM-aaaa`. */
    fun hoy(): String =
        SimpleDateFormat(PATRON, Locale.forLanguageTag("es-CL")).format(Date())
}
