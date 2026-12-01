package com.mpazpro3.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** E3-10a y E3-10b: guardar y restablecer la dirección del servidor sin recompilar. */
class ConfiguracionServidorTest {

    private class AlmacenUrlMemoria(var guardada: String? = null) : AlmacenUrl {
        override fun leer(): String? = guardada

        override fun guardar(url: String?) {
            guardada = url
        }
    }

    private val almacen = AlmacenUrlMemoria()
    private val configuracion = ConfiguracionServidor(almacen, URL_INICIAL)

    @Test
    fun `sin direccion guardada usa la inicial normalizada`() {
        assertEquals("http://10.0.2.2:3000/", configuracion.url)
    }

    @Test
    fun `guardar una direccion valida la normaliza y pasa a ser la direccion en uso`() {
        val resultado = configuracion.guardar("192.168.1.20:3000")

        assertEquals(UrlServidor.Validacion.Valida("http://192.168.1.20:3000/"), resultado)
        assertEquals("http://192.168.1.20:3000/", almacen.guardada)
        assertEquals("http://192.168.1.20:3000/", configuracion.url)
    }

    @Test
    fun `guardar una direccion invalida no cambia la direccion en uso`() {
        configuracion.guardar("https://miservidor.dev")

        val resultado = configuracion.guardar("ftp://x")

        assertTrue(resultado is UrlServidor.Validacion.Invalida)
        assertEquals("https://miservidor.dev/", configuracion.url)
    }

    @Test
    fun `restablecer borra lo guardado y devuelve la direccion inicial`() {
        configuracion.guardar("https://miservidor.dev")

        val url = configuracion.restablecer()

        assertNull(almacen.guardada)
        assertEquals(configuracion.porDefecto, url)
        assertEquals(configuracion.porDefecto, configuracion.url)
    }

    @Test
    fun `una direccion guardada que ya no es valida se ignora`() {
        almacen.guardada = "http://servidor-publico.dev/"

        assertEquals(configuracion.porDefecto, configuracion.url)
    }

    private companion object {
        const val URL_INICIAL = "http://10.0.2.2:3000"
    }
}