package com.example.eduprofile.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * BroadcastReceiver nhận sự kiện báo thức hàng ngày từ AlarmManager
 * (đã được hẹn giờ qua [ReminderHelper.scheduleDailyReminder]) và kích hoạt thông báo nhắc học.
 */
class ReminderReceiver : BroadcastReceiver() {
    /**
     * Được hệ thống Android gọi khi đến giờ hẹn nhắc nhở; hiển thị thông báo ôn tập từ vựng.
     */
    override fun onReceive(context: Context, intent: Intent?) {
        ReminderHelper.showReminderNotification(context)
    }
}
