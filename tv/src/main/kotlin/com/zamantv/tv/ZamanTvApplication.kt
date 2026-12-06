package com.zamantv.tv

import android.app.Application
import com.zamantv.tv.control.ControlHub

class ZamanTvApplication : Application() {

    lateinit var hub: ControlHub
        private set

    override fun onCreate() {
        super.onCreate()
        hub = ControlHub(this)
        hub.start()
    }
}
