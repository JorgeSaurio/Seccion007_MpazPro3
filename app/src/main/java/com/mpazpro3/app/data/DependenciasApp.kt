package com.mpazpro3.app.data

import com.mpazpro3.app.data.remote.ApiService
import com.mpazpro3.app.data.remote.ConfiguracionServidor
import com.mpazpro3.app.model.Resultado

/**
 * Lo que el ViewModel necesita de la capa de datos. En la app lo entrega AppContenedor (Room, API y
 * preferencias reales); en las pruebas, una versión en memoria. Gracias a esta interfaz el ViewModel
 * se prueba con JUnit en la JVM, sin emulador.
 */
interface DependenciasApp {
    /** Única fuente de datos: elige modo local o servidor en cada operación. */
    val fuente: SelectorFuente

    /** Interruptor persistente "Modo local / Modo servidor". */
    val preferencia: PreferenciaModo

    /** Dirección del servidor guardada por el usuario (o la inicial). */
    val configuracion: ConfiguracionServidor

    /** Carga los datos de ejemplo la primera vez que se abre la app. */
    suspend fun sembrarSiEstaVacia()

    /** Borra lo creado en modo local y vuelve a los datos de ejemplo. */
    suspend fun restablecerDatosLocales(): Resultado

    /** Servicio con tiempos cortos para "Probar conexión", sin sesión. */
    fun servicioDePrueba(url: String): ApiService
}
