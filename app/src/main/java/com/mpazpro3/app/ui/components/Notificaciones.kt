package com.mpazpro3.app.ui.components

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mpazpro3.app.MainActivity
import com.mpazpro3.app.R
import com.mpazpro3.app.domain.AvisoLogro
import com.mpazpro3.app.domain.ReglasNotificacion

/**
 * Segundo recurso nativo: notificación local de logro (sin servidor ni datos personales).
 * Respeta RNF-03: no usa cámara, GPS, micrófono ni biometría.
 */
fun permisoNotificacionesConcedido(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

/** Crear un canal que ya existe no hace nada, por eso se puede llamar antes de cada aviso. */
private fun crearCanal(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val canal = NotificationChannel(
        ReglasNotificacion.ID_CANAL,
        ReglasNotificacion.NOMBRE_CANAL,
        NotificationManager.IMPORTANCE_DEFAULT
    ).apply { description = ReglasNotificacion.DESCRIPCION_CANAL }
    context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(canal)
}

/**
 * Muestra el aviso solo si el permiso está concedido; si no, no hace nada (el estudiante igual ve
 * el diálogo de finalización en pantalla). El PendingIntent es explícito e inmutable (MASVS-PLATFORM).
 * El permiso se comprueba dentro de esta misma función para que Android Lint lo reconozca.
 */
fun notificarLogro(context: Context, idNotificacion: Int, aviso: AvisoLogro) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        return
    }
    crearCanal(context)
    val abrirApp = PendingIntent.getActivity(
        context,
        idNotificacion,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val notificacion = NotificationCompat.Builder(context, ReglasNotificacion.ID_CANAL)
        .setSmallIcon(R.drawable.ic_notificacion)
        .setContentTitle(aviso.titulo)
        .setContentText(aviso.texto)
        .setStyle(NotificationCompat.BigTextStyle().bigText(aviso.texto))
        .setContentIntent(abrirApp)
        .setAutoCancel(true)
        .build()
    NotificationManagerCompat.from(context).notify(idNotificacion, notificacion)
}