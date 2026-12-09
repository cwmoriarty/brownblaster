package com.cwmoriarty.brownblaster

import android.app.Application
import com.cwmoriarty.brownblaster.audio.BrownNoiseEngine

class BrownBlasterApplication : Application() {
    lateinit var engine: BrownNoiseEngine
        private set

    override fun onCreate() {
        super.onCreate()
        engine = BrownNoiseEngine(this)
    }
}
