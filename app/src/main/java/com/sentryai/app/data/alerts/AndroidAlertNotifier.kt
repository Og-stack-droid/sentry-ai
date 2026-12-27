package com.sentryai.app.data.alerts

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
import com.sentryai.app.MainActivity
import com.sentryai.app.R
import com.sentryai.app.domain.alerts.AlertNotifier
import com.sentryai.app.domain.events.SceneEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidAlertNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : AlertNotifier {

    override fun show(event: SceneEvent): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false

        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Scene alerts", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_nav_camera)
            .setContentTitle("SENTRY AI")
            .setContentText(event.message)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            manager.notify((event.type.name + event.label).hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private companion object {
        const val CHANNEL = "scene_alerts"
    }
}
