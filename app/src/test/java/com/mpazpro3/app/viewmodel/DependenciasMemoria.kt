package com.mpazpro3.app.viewmodel

import com.mpazpro3.app.data.AlmacenLocal
import com.mpazpro3.app.data.AlmacenLocalMemoria
import com.mpazpro3.app.data.DatosIniciales
import com.mpazpro3.app.data.DatosLocales
import com.mpazpro3.app.data.DependenciasApp
import com.mpazpro3.app.data.FakeApiService
import com.mpazpro3.app.data.FuenteFalsa
import com.mpazpro3.app.data.LecturasFalsas
import com.mpazpro3.app.data.LecturasObservables
import com.mpazpro3.app.data.PreferenciaModoMemoria
import com.mpazpro3.app.data.RepositorioLocal
import com.mpazpro3.app.data.SelectorFuente
import com.mpazpro3.app.data.remote.AlmacenUrl
import com.mpazpro3.app.data.remote.ApiService
import com.mpazpro3.app.data.remote.ConfiguracionServidor
import com.mpazpro3.app.model.Actividad
import com.mpazpro3.app.model.Asignacion
import com.mpazpro3.app.model.Contenido
import com.mpazpro3.app.model.EstadoAprobacion
import com.mpazpro3.app.model.Estudiante
import com.mpazpro3.app.model.InformeDocente
import com.mpazpro3.app.model.RecursoDidactico
import com.mpazpro3.app.model.Resultado
import com.mpazpro3.app.model.SeguimientoAvance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Base local en memoria que además AVISA cada cambio, como hace Room con sus Flow: así el ViewModel
 * de las pruebas recibe los datos nuevos igual que en la app (escribir -> base -> StateFlow -> pantalla).
 */
class AlmacenObservable(private val interno: AlmacenLocalMemoria = AlmacenLocalMemoria()) :
    AlmacenLocal by interno, LecturasObservables {

    private val flujo = MutableStateFlow(interno.datos)

    private suspend fun <T> yAvisar(bloque: suspend () -> T): T = bloque().also { flujo.value = interno.datos }

    override suspend fun actualizarContenido(contenidoId: String, estado: EstadoAprobacion, observacion: String) =
        yAvisar { interno.actualizarContenido(contenidoId, estado, observacion) }

    override suspend fun reemplazarAsignacionesDelCurso(curso: String, asignaciones: List<Asignacion>) =
        yAvisar { interno.reemplazarAsignacionesDelCurso(curso, asignaciones) }

    override suspend fun guardarSeguimiento(seguimiento: SeguimientoAvance) =
        yAvisar { interno.guardarSeguimiento(seguimiento) }

    override suspend fun guardarInforme(informe: InformeDocente) = yAvisar { interno.guardarInforme(informe) }

    override suspend fun restablecer() = yAvisar { interno.restablecer() }

    private fun <T> de(selector: (DatosLocales) -> List<T>): Flow<List<T>> = flujo.map(selector)

    override fun contenidos(): Flow<List<Contenido>> = de { it.contenidos }
    override fun recursos(): Flow<List<RecursoDidactico>> = flowOf(DatosIniciales.recursos)
    override fun actividades(): Flow<List<Actividad>> = de { it.actividades }
    override fun asignaciones(): Flow<List<Asignacion>> = de { it.asignaciones }
    override fun estudiantes(): Flow<List<Estudiante>> = de { it.estudiantes }
    override fun informes(): Flow<List<InformeDocente>> = de { it.informes }
    override fun seguimientos(): Flow<List<SeguimientoAvance>> = de { it.seguimientos }
}

/** Dirección del servidor guardada en memoria (en la app es SharedPreferences). */
class AlmacenUrlMemoria : AlmacenUrl {
    private var url: String? = null
    override fun leer(): String? = url
    override fun guardar(url: String?) {
        this.url = url
    }
}

/**
 * Dependencias del ViewModel sin Android: modo local con RepositorioLocal sobre [AlmacenObservable] y un
 * servidor falso que solo anota lo que le piden (para comprobar que en modo local no se usa).
 */
class DependenciasMemoria(modoLocal: Boolean = true) : DependenciasApp {
    val almacen = AlmacenObservable()
    val repositorioLocal = RepositorioLocal(almacen, ahora = { 1_800_000_000_000L }, fechaDeHoy = { "29-11-2026" })
    val servidor = FuenteFalsa("servidor")
    val apiDePrueba = FakeApiService()
    var sembrados = 0

    override val preferencia = PreferenciaModoMemoria(local = modoLocal)
    override val configuracion = ConfiguracionServidor(AlmacenUrlMemoria(), "http://10.0.2.2:3000/")
    override val fuente = SelectorFuente(preferencia, servidor, repositorioLocal, LecturasFalsas("S1"), almacen)

    override suspend fun sembrarSiEstaVacia() {
        sembrados++
    }

    override suspend fun restablecerDatosLocales(): Resultado = repositorioLocal.restablecerDatos()

    override fun servicioDePrueba(url: String): ApiService = apiDePrueba
}