package com.example.shakelight

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        Store.init(this)
        Torch.init(this)
        Engine.init(this)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope.launch {
            combine(Store.config, Torch.lit) { c, l -> c to l }.collect {
                ServiceCtl.sync(this@App)
                Engine.refresh()
            }
        }

        val battery = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                Engine.refresh()
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(battery, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(battery, filter)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) ServiceCtl.sync(context)
    }
}
