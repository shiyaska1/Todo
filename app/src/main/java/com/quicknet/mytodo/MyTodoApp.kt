package com.quicknet.mytodo

import android.app.Application
import com.quicknet.mytodo.data.Prefs
import com.quicknet.mytodo.service.SyncWorker
import com.quicknet.mytodo.service.TodoForegroundService
import com.quicknet.mytodo.util.NotificationHelper

class MyTodoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        if (Prefs.isConfigured(this)) {
            SyncWorker.schedule(this)
            TodoForegroundService.startIfEnabled(this)
        }
    }
}
