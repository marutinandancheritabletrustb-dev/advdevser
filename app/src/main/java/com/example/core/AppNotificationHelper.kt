package com.example.core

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
import com.example.MainActivity
import com.example.R
import com.example.data.AppNotification
import com.example.data.NotificationCategory

/**
 * Delivers native Android status-bar notifications whenever new Firestore notifications
 * arrive in real time for the signed-in Client, Advocate, Agent, or Super Admin.
 */
object AppNotificationHelper {
    private const val CHANNEL_PAYMENTS = "hire_advocate_payments"
    private const val CHANNEL_UPDATES = "hire_advocate_updates"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val paymentsChannel = NotificationChannel(
            CHANNEL_PAYMENTS,
            "Payments, Invoices & Escrow",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts for payment demands, Escrow funding, releases, refunds, and arbitration."
            enableVibration(true)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_UPDATES,
            "Legal Matters, Messages & Governance",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts for enquiries, digital agreements, milestones, messages, verification, and grievances."
        }

        manager.createNotificationChannel(paymentsChannel)
        manager.createNotificationChannel(updatesChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showSystemNotification(context: Context, item: AppNotification) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val category = NotificationCategory.fromWire(item.category)
        val channelId = if (
            category == NotificationCategory.PAYMENT ||
            category == NotificationCategory.DISPUTE ||
            category == NotificationCategory.GRIEVANCE
        ) {
            CHANNEL_PAYMENTS
        } else {
            CHANNEL_UPDATES
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, item.id.hashCode(), openIntent, pendingFlags)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(item.title.ifBlank { "Hire Advocate Update" })
            .setContentText(item.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
            .setPriority(
                if (channelId == CHANNEL_PAYMENTS) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(item.id.hashCode(), notification)
        }
    }
}
