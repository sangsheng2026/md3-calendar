package cn.sangsheng.calendar.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cn.sangsheng.calendar.data.CalendarRepository

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: return
        val note = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE).orEmpty()
        val time = intent.getStringExtra(ReminderScheduler.EXTRA_TIME).orEmpty()
        NotificationHelper.showEventReminder(context, title, note, time)

        // 重复日程：这次响完，接着排下一次
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_EVENT_ID)
        if (id != null) {
            val event = CalendarRepository.get(context).events.firstOrNull { it.id == id }
            if (event != null) ReminderScheduler.sync(context, event)
        }
    }
}