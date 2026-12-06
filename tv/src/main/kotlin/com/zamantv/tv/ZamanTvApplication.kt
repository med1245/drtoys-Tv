package com.zamantv.tv

import android.app.Application
import android.util.Log
import com.zamantv.tv.control.ControlHub

class ZamanTvApplication : Application() {

    lateinit var hub: ControlHub
        private set

    override fun onCreate() {
        super.onCreate()
        hub = ControlHub(this)
        // Binding the control socket and registering the NSD advert are I/O that must
        // never run on the main thread: a slow or blocked network used to stall the
        // first frame (and could throw) while the TV was still starting.
        runCatching { hub.startAsync() }
            .onFailure { Log.e("ZamanTvApplication", "Control hub failed to start", it) }
    }
}
