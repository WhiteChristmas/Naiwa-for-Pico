package com.example.picospatialdemo.pa7f3c912.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.example.picospatialdemo.pa7f3c912.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
