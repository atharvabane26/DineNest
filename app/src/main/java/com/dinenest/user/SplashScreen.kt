package com.dinenest.user

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView

// SIZE: 1.0 = full screen width (what you have now), smaller = smaller logo.
// Try 0.65 first. Use 0.55 for smaller or 0.75 for bigger.
private const val VIDEO_SIZE = 0.65f

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val finished = rememberUpdatedState(onFinished)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth(VIDEO_SIZE)
                .fillMaxHeight(VIDEO_SIZE),
            factory = { context ->
                VideoView(context).apply {
                    setVideoURI(
                        Uri.parse("android.resource://${context.packageName}/${R.raw.splash_video}")
                    )
                    setOnPreparedListener { player ->
                        player.isLooping = false
                        start()
                    }
                    // when the video ends, tell the app to move on
                    setOnCompletionListener { finished.value() }
                    // if the video fails to play, skip it so the app never gets stuck
                    setOnErrorListener { _, _, _ ->
                        finished.value()
                        true
                    }
                }
            }
        )
    }
}