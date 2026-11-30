package com.habitchain.tracker

import android.app.Application
import com.habitchain.tracker.data.AppDatabase
import com.habitchain.tracker.data.HabitRepository
import com.habitchain.tracker.notify.ReminderScheduler

class HabitApp : Application() {

    lateinit var repository: HabitRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = HabitRepository(AppDatabase.get(this).dao())
        ReminderScheduler.createChannel(this)
        ReminderScheduler.scheduleStreakGuard(this)
    }
}
