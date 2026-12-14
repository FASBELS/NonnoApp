package com.example.nonnoapp.core.network

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.R
import com.example.nonnoapp.features.emergency.telephony.enqueueIncomingEmergency
import com.example.nonnoapp.features.emergency.telephony.enqueueEmergencyRecovery
import com.example.nonnoapp.features.emergency.telephony.showEmergencyConfirmationNotification
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

suspend fun registerPushIfConfigured(app: NonnoApplication) {
    if (FirebaseApp.getApps(app).isEmpty()) return
    val owner = app.sessions.current()?.user?.id ?: return
    val token =
        suspendCancellableCoroutine<String> { continuation ->
            FirebaseMessaging.getInstance()
                .token
                .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                .addOnFailureListener {
                    if (continuation.isActive) continuation.resumeWithException(it)
                }
        }
    app.api.request("POST", "/v1/devices", mapOf("token" to token), expectedOwner = owner)
}

class NonnoMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val app = applicationContext as NonnoApplication
        enqueueEmergencyRecovery(app)
    }

    override fun onDeletedMessages() {
        enqueueEmergencyRecovery(applicationContext as NonnoApplication)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val app = applicationContext as NonnoApplication
        if (message.data["kind"] == "CONTACT_REQUEST") {
            val user = app.sessions.remembered()?.user ?: return
            if (user.role != "ELDER" || message.data["recipient"] != user.id) return
            val id = message.data["challengeId"]?.let { runCatching { java.util.UUID.fromString(it).toString() }.getOrNull() } ?: return
            app.pushChanges.tryEmit(id)
            val manager = getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
                NotificationChannel("nonno_contacts", "Personas de confianza", NotificationManager.IMPORTANCE_HIGH),
            )
            if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
            val intent = android.content.Intent(this, com.example.nonnoapp.emergency.EmergencyActivity::class.java)
                .setAction(com.example.nonnoapp.emergency.EmergencyActivity.actionFor(
                    com.example.nonnoapp.features.emergency.presentation.EmergencyEntry.CONTACTS))
                .putExtra("contact_request", id).putExtra("contact_owner", user.id)
                .setData(android.net.Uri.parse("nonno://contact-request/$id"))
            val pending = PendingIntent.getActivity(this, id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notice = NotificationCompat.Builder(this, "nonno_contacts")
                .setSmallIcon(R.drawable.adulto_agenda).setContentTitle("NONNO · Nueva solicitud de contacto")
                .setContentText("Una persona quiere ser tu contacto de confianza.")
                .setStyle(NotificationCompat.BigTextStyle().bigText("Una persona quiere ser tu contacto de confianza. Abre Nonno para revisar quién es."))
                .setContentIntent(pending).addAction(0, "Ver solicitud", pending)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH).build()
            try { NotificationManagerCompat.from(this).notify(id.hashCode(), notice) } catch (_: SecurityException) {}
            return
        }
        if (message.data["kind"] == "EMERGENCY") {
            val user = app.sessions.remembered()?.user ?: return
            val alert = message.data["alertId"] ?: return
            if (user.role == "VOLUNTEER" && message.data["recipient"] == user.id)
                enqueueIncomingEmergency(app, user.id, alert, message.priority == RemoteMessage.PRIORITY_HIGH)
            return
        }
        if (message.data["kind"] == "EMERGENCY_CONFIRMED") {
            val user = app.sessions.remembered()?.user ?: return
            if (user.role == "ELDER" && message.data["recipient"] == user.id) {
                showEmergencyConfirmationNotification(
                    app,
                    user.id,
                    message.data["alertId"] ?: return,
                    message.data["volunteerName"],
                )
            }
            return
        }
        if (app.sessions.current() == null) return
        app.pushChanges.tryEmit(message.data["requestId"] ?: "*")
        if (
            Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
        )
            return
        if (Build.VERSION.SDK_INT >= 26)
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel(
                        "nonno_community",
                        "Ayuda comunitaria",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
        val builder =
            NotificationCompat.Builder(this, "nonno_community")
                .setSmallIcon(R.drawable.adulto_agenda)
                .setContentTitle("NONNO")
                .setContentText(when(message.data["kind"]) {
                    "REQUEST_CREATED" -> "Publicamos tu solicitud. Si nadie la acepta en 2 horas, se cancelará automáticamente y te avisaremos."
                        "VOLUNTEER_CANCELLED" -> "El voluntario canceló su ayuda. Tu solicitud volvió a publicarse para que otro voluntario pueda aceptarla."
                        "REQUEST_ACCEPTED" -> "La solicitud de ayuda fue aceptada. Abre Nonno para ver los detalles y coordinar."
                    "REQUEST_CANCELLED" -> "La solicitud fue cancelada. Abre Nonno para revisar su estado."
                    "REQUEST_EXPIRED" -> "Tu solicitud se canceló automáticamente porque no fue aceptada en 2 horas. Puedes crear otra."
                    "REQUEST_FINISHED" -> "La ayuda se marcó como finalizada. Gracias por participar."
                    "NEARBY_REQUEST" -> "Hay una nueva solicitud de ayuda cerca de tu zona. Ábrela para ver sus detalles."
                    else -> "Hay novedades en tu solicitud. Abre Nonno para revisarlas."
                })
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
        packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            builder.setContentIntent(
                PendingIntent.getActivity(
                    this,
                    4100,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        val notice = builder.build()
        try {
            NotificationManagerCompat.from(this)
                .notify(message.data["requestId"]?.hashCode() ?: 4100, notice)
        } catch (_: SecurityException) {}
    }
}
