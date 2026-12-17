package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AimFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid ?: return
        serviceScope.launch {
            saveFcmToken(applicationContext, uid, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        ensureNotificationChannels(applicationContext)
        val category = message.data["category"] ?: message.data["type"] ?: "announcement"
        val channelId = when (category) {
            "live", "live_reminder" -> CHANNEL_LIVE_REMINDERS
            "payment", "payment_success", "test" -> CHANNEL_PAYMENTS_TESTS
            else -> CHANNEL_ANNOUNCEMENTS
        }
        val title = message.notification?.title ?: message.data["title"] ?: "AIM CLASSES AND LIBRARY"
        val body = message.notification?.body ?: message.data["body"] ?: "New update available in your batch."

        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        NotificationManagerCompat.from(applicationContext)
            .notify(System.currentTimeMillis().toInt(), notification)
    }

    companion object {
        const val CHANNEL_LIVE_REMINDERS = "aim_live_reminders"
        const val CHANNEL_ANNOUNCEMENTS = "aim_announcements"
        const val CHANNEL_PAYMENTS_TESTS = "aim_payments_tests"

        fun ensureNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channels = listOf(
                    NotificationChannel(
                        CHANNEL_LIVE_REMINDERS,
                        "Live Class Reminders",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply { description = "Alerts when your live classes go live." },
                    NotificationChannel(
                        CHANNEL_ANNOUNCEMENTS,
                        "Course & Batch Announcements",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply { description = "Educator and academy updates." },
                    NotificationChannel(
                        CHANNEL_PAYMENTS_TESTS,
                        "Payments & Test Results",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply { description = "Order verification and test evaluation updates." }
                )
                channels.forEach { manager.createNotificationChannel(it) }
            }
        }

        suspend fun syncTokenAndSubscribeTopics(context: Context, userId: String) {
            ensureNotificationChannels(context)
            try {
                FirebaseMessaging.getInstance().subscribeToTopic("aim_all").await()
                val token = FirebaseMessaging.getInstance().token.await()
                if (token.isNotBlank()) {
                    saveFcmToken(context, userId, token)
                }
            } catch (e: Exception) {
                Log.w("AimFCM", "FCM token sync pending/unavailable: ${e.message}")
            }
        }

        private suspend fun saveFcmToken(context: Context, userId: String, token: String) {
            try {
                val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                db.collection("users")
                    .document(userId)
                    .collection("fcm_tokens")
                    .document("android_primary")
                    .set(
                        mapOf(
                            "userId" to userId,
                            "token" to token.take(512),
                            "platform" to "android",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            } catch (e: Exception) {
                Log.w("AimFCM", "Failed to store FCM token: ${e.message}")
            }
        }
    }
}
