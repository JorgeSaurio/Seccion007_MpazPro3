package com.mpazpro3.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parte ya hecha: qué hosts pueden usar http (sin cifrar). Esta prueba pasa desde el inicio. */
class HostPermiteHttpTest {

    @Test
    fun permiteEmuladorLocalhostYRedesPrivadas() {
        assertTrue(UrlServidor.hostPermiteHttp("10.0.2.2"))
        assertTrue(UrlServidor.hostPermiteHttp("localhost"))
        assertTrue(UrlServidor.hostPermiteHttp("192.168.1.20"))
        assertTrue(UrlServidor.hostPermiteHttp("172.16.0.5"))
        assertTrue(UrlServidor.hostPermiteHttp("mi-pc.local"))
    }

    @Test
    fun rechazaServidoresPublicos() {
        assertFalse(UrlServidor.hostPermiteHttp("miservidor.dev"))
        assertFalse(UrlServidor.hostPermiteHttp("8.8.8.8"))
        assertFalse(UrlServidor.hostPermiteHttp("172.32.0.1"))
    }
}

/** E3-T4: validación y normalización de la dirección del servidor (UrlServidor.validar). */
class UrlServidorTest {

    private fun valida(url: String) = UrlServidor.Validacion.Valida(url)

    private fun invalida(mensaje: String) = UrlServidor.Validacion.Invalida(mensaje)

    @Test
    fun `vacia o solo espacios es invalida`() {
        assertEquals(invalida(UrlServidor.MSG_VACIA), UrlServidor.validar(""))
        assertEquals(invalida(UrlServidor.MSG_VACIA), UrlServidor.validar("   "))
    }

    @Test
    fun `sin esquema se completa con http en red local y con https en servidor publico`() {
        assertEquals(valida("http://192.168.1.20:3000/"), UrlServidor.validar("192.168.1.20:3000"))
        assertEquals(valida("https://miservidor.dev/"), UrlServidor.validar("miservidor.dev"))
    }

    @Test
    fun `https se normaliza a minusculas y con barra final unica`() {
        assertEquals(valida("https://miservidor.dev/api/"), UrlServidor.validar("https://MiServidor.dev/api"))
        assertEquals(valida("https://miservidor.dev/api/"), UrlServidor.validar("  HTTPS://miservidor.dev/api///  "))
    }

    @Test
    fun `http hacia servidor publico se rechaza y hacia el emulador se acepta`() {
        assertEquals(invalida(UrlServidor.MSG_HTTP_PUBLICO), UrlServidor.validar("http://miservidor.dev"))
        assertEquals(valida("http://10.0.2.2:3000/"), UrlServidor.validar("http://10.0.2.2:3000"))
    }

    @Test
    fun `esquema distinto de http o https se rechaza`() {
        assertEquals(invalida(UrlServidor.MSG_ESQUEMA), UrlServidor.validar("ftp://x"))
        assertEquals(invalida(UrlServidor.MSG_ESQUEMA), UrlServidor.validar("javascript://10.0.2.2"))
    }

    @Test
    fun `usuario parametros o fragmento se rechazan`() {
        assertEquals(invalida(UrlServidor.MSG_EXTRAS), UrlServidor.validar("http://usuario@10.0.2.2/"))
        assertEquals(invalida(UrlServidor.MSG_EXTRAS), UrlServidor.validar("http://10.0.2.2/?a=1"))
        assertEquals(invalida(UrlServidor.MSG_EXTRAS), UrlServidor.validar("http://10.0.2.2/#x"))
    }

    @Test
    fun `puerto fuera de rango o texto mal formado es invalido`() {
        assertEquals(invalida(UrlServidor.MSG_INVALIDA), UrlServidor.validar("http://10.0.2.2:70000/"))
        assertEquals(invalida(UrlServidor.MSG_INVALIDA), UrlServidor.validar("http://10.0.2.2 :3000"))
        assertEquals(invalida(UrlServidor.MSG_INVALIDA), UrlServidor.validar("http://"))
    }

    @Test
    fun `normalizarOEmulador usa la direccion del emulador si la entrada no sirve`() {
        assertEquals(UrlServidor.URL_EMULADOR, UrlServidor.normalizarOEmulador(null))
        assertEquals(UrlServidor.URL_EMULADOR, UrlServidor.normalizarOEmulador("???"))
        assertEquals("https://miservidor.dev/", UrlServidor.normalizarOEmulador("https://miservidor.dev"))
    }
}