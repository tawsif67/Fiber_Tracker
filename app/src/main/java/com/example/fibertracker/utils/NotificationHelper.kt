package com.example.fibertracker.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.fibertracker.R

object NotificationHelper {
    private const val CHANNEL_ID = "SLA_ALERTS"
    private const val CHANNEL_NAME = "SLA Threshold Alerts"

    fun showSlaAlert(context: Context, hop: String, hours: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH)
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("SLA Threshold Crossed!")
            .setContentText("HOP $hop has been down for $hours hours.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        manager.notify(hop.hashCode() + hours, notification)
    }
}
