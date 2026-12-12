package com.example.picospatialdemo.pa7f3c912.platform

import android.app.Application
import com.example.picospatialdemo.pa7f3c912.data.repository.BridgeVoiceRepository
import com.example.picospatialdemo.pa7f3c912.mainApp
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceViewModel
import com.pico.spatial.ui.foundation.dsl.launch

class SpatialApplication : Application() {
    val voiceViewModel: VoiceViewModel by lazy { VoiceViewModel(BridgeVoiceRepository()) }

    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
