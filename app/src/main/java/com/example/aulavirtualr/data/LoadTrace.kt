package com.example.aulavirtualr.data

import android.content.pm.ApplicationInfo
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.ConcurrentHashMap

object LoadTrace {
    private val starts = ConcurrentHashMap<String, Long>()
    private var debug = false
    fun init(info: ApplicationInfo) {
        debug = info.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    }
    fun start(stage: String) {
        if (debug) starts[stage] = SystemClock.elapsedRealtime()
    }
    @Composable
    fun Frame(stage: String) {
        if (!debug) return
        val view = LocalView.current
        SideEffect {
            val start = starts.remove(stage) ?: return@SideEffect
            view.postOnAnimation {
                android.util.Log.d("TrazoLatency", "$stage ${SystemClock.elapsedRealtime() - start}ms")
            }
        }
    }
}
