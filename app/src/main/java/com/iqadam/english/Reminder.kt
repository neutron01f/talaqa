package com.iqadam.english

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.util.Calendar

/** تذكير يومي في الوقت المختار إن لم يُنجز درس اليوم. */
object Reminder {
    fun schedule(c: Context) {
        val at = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, c.getSharedPreferences("p", Context.MODE_PRIVATE).getInt("hour", 20)); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        if (at.timeInMillis <= System.currentTimeMillis()) at.add(Calendar.DAY_OF_YEAR, 1)
        val pi = PendingIntent.getBroadcast(c, 1, Intent(c, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        c.getSystemService(AlarmManager::class.java).setInexactRepeating(AlarmManager.RTC_WAKEUP, at.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) return Reminder.schedule(c)
        if (LocalDate.now().dayOfWeek.value == 7) report(c) // مساء الأحد آخر الأسبوع
        // «day» يوم آخر تمرين من أي نوع: من تمرّن اليوم لا يُذكَّر
        val p = c.getSharedPreferences("p", Context.MODE_PRIVATE)
        if (maxOf(p.getLong("lastDone", 0), p.getLong("day", 0)) >= LocalDate.now().toEpochDay()) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("daily", "درس اليوم", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(1, Notification.Builder(c, "daily").setSmallIcon(R.drawable.ic_app).setContentTitle("درس الإنكليزية ينتظرك")
            .setContentText("عشرون دقيقة اليوم تحفظ سلسلتك").setContentIntent(open).setAutoCancel(true).setTimeoutAfter(3 * 3600_000L).build())
    }

    private fun report(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("weekly", "تقرير الأسبوع", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 4, Intent(c, MainActivity::class.java).putExtra("report", true), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        nm.notify(2, Notification.Builder(c, "weekly").setSmallIcon(R.drawable.ic_app).setContentTitle("تقرير أسبوعك جاهز")
            .setContentText("شوف أيامك وكلماتك ووين تحسنت").setContentIntent(open).setAutoCancel(true).build())
    }
}
