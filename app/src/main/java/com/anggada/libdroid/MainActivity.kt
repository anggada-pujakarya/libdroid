package com.anggada.libdroid

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.anggada.libdroid.ui.AppViewModel
import com.anggada.libdroid.ui.LibDroidApp
import com.anggada.libdroid.ui.theme.LibDroidTheme

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val appViewModel: AppViewModel = viewModel(factory = AppViewModel.Factory)
            val windowSizeClass = calculateWindowSizeClass(this)
            val foldingFeature by rememberFoldingFeature(this)
            LibDroidTheme {
                LibDroidApp(
                    viewModel = appViewModel,
                    windowSizeClass = windowSizeClass,
                    foldingFeature = foldingFeature,
                )
            }
        }
    }
}

/** Live hinge/fold info from Jetpack WindowManager (Galaxy Z Fold posture changes). */
@Composable
private fun rememberFoldingFeature(activity: Activity): State<FoldingFeature?> =
    produceState<FoldingFeature?>(initialValue = null, activity) {
        WindowInfoTracker.getOrCreate(activity)
            .windowLayoutInfo(activity)
            .collect { info ->
                value = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
            }
    }
