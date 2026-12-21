package com.example.eduprofile.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.eduprofile.FlashcardActivity
import com.example.eduprofile.R
import com.example.eduprofile.data.AppDatabaseHelper
import java.util.Calendar

/**
 * Tiện ích quản lý thông báo nhắc nhở học từ vựng hàng ngày (Offline).
 * Chịu trách nhiệm tạo kênh thông báo, kiểm tra quyền, đặt/hủy lịch báo thức lặp lại theo ngày
 * và hiển thị thông báo nhắc ôn tập Flashcard SM-2.
 */
object ReminderHelper {

    /** Mã định danh kênh thông báo nhắc học SM-2. */
    const val CHANNEL_ID = "cassavas_sm2_reminder"

    /** ID cố định của thông báo nhắc nhở (dùng để cập nhật/ghi đè thông báo cũ). */
    private const val NOTIFICATION_ID = 2026

    /** Mã request code cho PendingIntent của AlarmManager. */
    private const val REQUEST_CODE_ALARM = 3001

    /**
     * Tạo NotificationChannel cho thông báo nhắc nhở ôn tập (bắt buộc từ Android 8.0+).
     * Nếu kênh đã tồn tại thì bỏ qua.
     */
    fun createNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Nhắc nhở ôn tập từ vựng",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Thông báo nhắc nhở học từ vựng hàng ngày offline theo lịch SM-2"
            enableLights(true)
            lightColor = Color.parseColor("#8B5CF6")
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Kiểm tra ứng dụng đã được cấp quyền POST_NOTIFICATIONS (Android 13+) hay chưa.
     */
    fun hasNotificationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Lên lịch báo thức nhắc nhở lặp lại hàng ngày vào đúng giờ [hour]:[minute].
     * Khi đến giờ, hệ thống sẽ gửi broadcast tới [ReminderReceiver].
     */
    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        createNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Thiết lập mốc thời gian kích hoạt tiếp theo; nếu giờ hôm nay đã qua thì dời sang ngày mai
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Đặt lịch lặp lại mỗi ngày (tiết kiệm pin với setInexactRepeating)
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    /**
     * Hủy lịch nhắc nhở ôn tập hàng ngày đã đặt trước đó trong AlarmManager.
     */
    fun cancelDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    /**
     * Tạo và hiển thị thông báo nhắc ôn tập ngay lập tức.
     * Đọc số từ đến hạn ôn từ SQLite để hiển thị nội dung phù hợp; khi bấm vào sẽ mở [FlashcardActivity].
     */
    fun showReminderNotification(context: Context) {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) return

        // Truy vấn số từ vựng đến hạn ôn tập SM-2 trong cơ sở dữ liệu offline
        val dueCount = try {
            AppDatabaseHelper.getInstance(context).getDueReviewCount()
        } catch (_: Exception) {
            5
        }

        // Khi người dùng nhấn vào thông báo sẽ mở thẳng màn hình ôn tập Flashcard
        val tapIntent = Intent(context, FlashcardActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (dueCount > 0) {
            "Bạn có $dueCount từ vựng cần ôn tập hôm nay. Mở Flashcard SM-2 ngay!"
        } else {
            "Đã đến giờ ôn tập 5 phút mỗi ngày để giữ vững chuỗi Streak!"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("CassavaS - Nhắc nhở học từ vựng")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Bỏ qua nếu quyền thông báo bị thu hồi tại thời điểm phát
        }
    }
}
