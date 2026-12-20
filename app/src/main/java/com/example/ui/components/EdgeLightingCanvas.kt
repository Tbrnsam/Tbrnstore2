package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.ResolvedEdgeConfig
import com.example.service.EdgeLightingOverlayView

/**
 * Shared Compose host backed by EdgeLightingOverlayView so all previews, wake displays,
 * and system overlays render pixel-identical 20-effect animations with zero duplicate logic.
 */
@Composable
fun EdgeLightingCanvas(
    config: ResolvedEdgeConfig,
    modifier: Modifier = Modifier,
    scaleFactor: Float = 1f,
    cornerRadiusScale: Float = 1f,
    active: Boolean = true,
) {
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            EdgeLightingOverlayView(context).apply {
                updateConfig(
                    newConfig = config,
                    scaleFactor = scaleFactor,
                    cornerRadiusScale = cornerRadiusScale,
                    isActive = active,
                )
            }
        },
        update = { view ->
            view.updateConfig(
                newConfig = config,
                scaleFactor = scaleFactor,
                cornerRadiusScale = cornerRadiusScale,
                isActive = active,
            )
        },
        onRelease = { view ->
            view.stopAndReset()
        },
    )
}
