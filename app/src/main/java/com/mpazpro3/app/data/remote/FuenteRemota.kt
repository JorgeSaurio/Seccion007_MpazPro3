package com.mpazpro3.app.data.remote

import com.mpazpro3.app.data.Instantanea
import com.mpazpro3.app.model.Perfil
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Fuente de datos remota: la única clase que habla con el ApiService. El repositorio le pide datos y
 * recibe siempre un ApiResult (nunca excepciones), ya con los textos de error en español.
 *
 * Se arma en AppContenedor y solo se usa en modo servidor (interruptor "Modo local" apagado).
 */
class FuenteRemota(
    private val api: () -> ApiService,
    private val conectividad: Conectividad,
    private val sesion: SesionApi
) {

    /**
     * Ejecuta una llamada si hay red (y sesión, salvo en el login). Nunca lanza excepciones (E3-5a).
     * Sin red no se intenta la llamada: el aviso es inmediato en vez de esperar el tiempo agotado.
     */
    suspend fun <T> llamar(requiereSesion: Boolean = true, llamada: suspend (ApiService) -> T): ApiResult<T> = when {
        !conectividad.hayRed() -> ApiResult.SinConexion(ErroresApi.MSG_SIN_CONEXION)
        requiereSesion && !sesion.activa -> ApiResult.SinConexion(ErroresApi.MSG_SIN_SESION_REMOTA)
        else -> llamarApi { llamada(api()) }
    }

    /**
     * Descarga en paralelo lo que el servidor entrega al perfil y lo convierte al modelo (E3-5b).
     * Estudiantes y seguimientos no se piden para UTP; informes, solo para DOCENTE (el servidor responde
     * 403 a los demás). Si una petición falla se devuelve ese fallo y nunca una copia a medias.
     */
    suspend fun descargarInstantanea(perfil: Perfil): ApiResult<Instantanea> = coroutineScope {
        val contenidos = async { llamar { api -> api.contenidos(null, null).map { it.aDominio() } } }
        val recursos = async { llamar { api -> api.recursos(null).map { it.aDominio() } } }
        val actividades = async { llamar { api -> api.actividades(null, null).map { it.aDominio() } } }
        val asignaciones = async { llamar { api -> api.asignaciones(null).map { it.aDominio() } } }
        val estudiantes = async {
            if (perfil == Perfil.UTP) vacio() else llamar { api -> api.estudiantes(null).map { it.aDominio() } }
        }
        val seguimientos = async {
            if (perfil == Perfil.UTP) vacio() else llamar { api -> api.seguimientos(null, null).map { it.aDominio() } }
        }
        val informes = async {
            if (perfil != Perfil.DOCENTE) vacio() else llamar { api -> api.informes(null).map { it.aDominio() } }
        }
        val resultados = listOf(contenidos, recursos, actividades, asignaciones, estudiantes, seguimientos, informes).awaitAll()
        resultados.firstOrNull { !it.esExito }?.let { fallo ->
            @Suppress("UNCHECKED_CAST") // Error y SinConexion no llevan datos: el cast es seguro.
            return@coroutineScope fallo as ApiResult<Instantanea>
        }
        ApiResult.Exito(
            Instantanea(
                contenidos = contenidos.await().datos(),
                recursos = recursos.await().datos(),
                actividades = actividades.await().datos(),
                asignaciones = asignaciones.await().datos(),
                estudiantes = estudiantes.await().datos(),
                seguimientos = seguimientos.await().datos(),
                informes = informes.await().datos()
            )
        )
    }

    private fun <T> vacio(): ApiResult<List<T>> = ApiResult.Exito(emptyList())

    private fun <T> ApiResult<List<T>>.datos(): List<T> = datosONull().orEmpty()
}