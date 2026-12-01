package com.mpazpro3.app.data.remote

import com.mpazpro3.app.model.Resultado

const val MSG_OTRO_SERVIDOR = "Hay un servidor en esa dirección, pero no es el de la app."
private const val ESTADO_OK = "ok"
private const val HTTP_NO_ENCONTRADO = 404

/**
 * "Probar conexión" de la pantalla Servidor: consulta GET /health y explica el resultado en español (E3-10c).
 * Un 404 o un estado distinto de "ok" significan que en esa dirección responde otro servidor.
 */
suspend fun probarServidor(servicio: ApiService): Resultado =
    when (val r = llamarApi { servicio.salud() }) {
        is ApiResult.Exito ->
            if (r.datos.estado.equals(ESTADO_OK, ignoreCase = true)) {
                val version = r.datos.version.takeIf { it.isNotBlank() }?.let { " (versión $it)" }.orEmpty()
                Resultado.ok("Conexión exitosa con el servidor$version.")
            } else {
                Resultado.error(MSG_OTRO_SERVIDOR)
            }
        is ApiResult.Error -> Resultado.error(if (r.codigo == HTTP_NO_ENCONTRADO) MSG_OTRO_SERVIDOR else r.mensaje)
        is ApiResult.SinConexion -> Resultado.error(r.mensaje)
    }