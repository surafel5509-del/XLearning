package com.englishmaster.academy

import android.app.Application
import com.englishmaster.academy.core.notifications.ReminderScheduler
import com.englishmaster.academy.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class EnglishMasterApp : Application() {

    lateinit var container: AppContainer
        private set

    val isContainerReady: Boolean get() = ::container.isInitialized

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderScheduler.ensureChannel(this)
        container.illustrationCatalog.preload()

        // Keep local reminders in sync with DataStore changes (and after boot/package replace).
        appScope.launch {
            container.preferences.preferences
                .map { it to ReminderSpec(it.remindersEnabled, it.reminderHour, it.reminderMinute, it.studyDaysMask) }
                .distinctUntilChanged { a, b -> a.second == b.second }
                .collect { (prefs, _) -> ReminderScheduler.reschedule(this@EnglishMasterApp, prefs) }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::container.isInitialized) container.illustrationBitmaps.trim(level)
    }

    private data class ReminderSpec(val enabled: Boolean, val hour: Int, val minute: Int, val daysMask: Int)
}
