package com.example.aulavirtualr

import android.app.Application
import com.example.aulavirtualr.data.RepositoryProvider

class AulaVirtualApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RepositoryProvider.init(this)
    }
}
