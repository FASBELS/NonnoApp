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
import com.example.nonnoapp.features.emergency.telephony.showEmergencyNotification
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

suspend fun registerPushIfConfigured(app: NonnoApplication) {
    if (FirebaseApp.getApps(app).isEmpty() || app.sessions.current() == null) return
    val token =
        suspendCancellableCoroutine<String> { continuation ->
            FirebaseMessaging.getInstance()
                .token
                .addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
                .addOnFailureListener {
                    if (continuation.isActive) continuation.resumeWithException(it)
                }
        }
    app.api.request("POST", "/v1/devices", mapOf("token" to token))
}

class NonnoMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val app = applicationContext as NonnoApplication
        if (app.sessions.current() != null)
            app.backgroundScope.launch {
                runCatching { app.api.request("POST", "/v1/devices", mapOf("token" to token)) }
            }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val app = applicationContext as NonnoApplication
        if (message.data["kind"] == "EMERGENCY") {
            val user = app.sessions.remembered()?.user ?: return
            val alert = message.data["alertId"] ?: return
            if (user.role == "VOLUNTEER" && message.data["recipient"] == user.id)
                showEmergencyNotification(app, user.id, alert, message.data["elderName"])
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
                .setContentText("Tienes una actualización de ayuda comunitaria.")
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
