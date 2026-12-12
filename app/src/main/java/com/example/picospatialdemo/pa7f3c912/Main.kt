package com.example.picospatialdemo.pa7f3c912

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.platform.SpatialApplication
import com.example.picospatialdemo.pa7f3c912.ui.voice.MascotStageScreen
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoicePanelScreen
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.platform.resize.ContainerResizeType

const val MAIN_WINDOW_ID = "YourPlanarWindowContainer"
const val PANEL_WINDOW_ID = "NaiwaPanelWindow"
const val PANEL_WINDOW_TAG = "naiwa-panel"

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        val voiceViewModel = (context.applicationContext as SpatialApplication).voiceViewModel

        DefaultWindowContainer {
            PicoTheme {
                MascotStageScreen(
                    viewModel = voiceViewModel,
                    modifier = Modifier.windowConstraints(minWidth = 420.dp, minHeight = 560.dp, minDepth = 320.dp),
                )
            }
        }

        WindowContainer(
            id = PANEL_WINDOW_ID,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = 760.dp, height = 620.dp),
            resizeType = ContainerResizeType.ContentMinSize,
            enableMaterialBackground = true,
            placement = {
                val main = containers.firstOrNull { it.id == MAIN_WINDOW_ID }
                if (main != null) Placement.right(main, offset = 56.dp)
                else Placement.none()
            },
        ) {
            PicoTheme {
                VoicePanelScreen(
                    viewModel = voiceViewModel,
                    modifier = Modifier.windowConstraints(minWidth = 640.dp, minHeight = 480.dp),
                )
            }
        }
    }
