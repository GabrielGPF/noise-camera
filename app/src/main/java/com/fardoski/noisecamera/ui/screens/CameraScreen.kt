package com.fardoski.noisecamera.ui.screens
import android.graphics.SurfaceTexture
import android.view.Surface
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.fardoski.graphics.view.GLCameraView

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // hold the SurfaceTexture once renderer creates it (null until available)
    var surfaceTexture by remember { mutableStateOf<SurfaceTexture?>(null) }

    // create the GL view and listen for the surface texture
    val glView = remember {
        GLCameraView(context) { st ->
            surfaceTexture = st
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(factory = { glView }, modifier = Modifier.fillMaxSize())

        // bind camera once surfaceTexture is available
        if (surfaceTexture != null) {
            LaunchedEffect(surfaceTexture) {
                val st = surfaceTexture!!
                // set the buffer size to something reasonable (match preview/resolution)
                st.setDefaultBufferSize(1280, 720)
                val surface = Surface(st)

                val cameraProvider = ProcessCameraProvider.getInstance(context).get()
                val preview = Preview.Builder()
                    .build().apply {
                        setSurfaceProvider { request ->
                            request.provideSurface(surface, ContextCompat.getMainExecutor(context)) {}
                        }
                    }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        var glitchValue by remember { mutableStateOf(0.5f) }

        // Somewhere in the Box overlay:
        Slider(
            value = glitchValue,
            onValueChange = {
                glitchValue = it
                glView.renderer.setGlitchIntensity(it)
            },
            valueRange = 0f..1f,
            modifier = Modifier
                .fillMaxWidth()         // make it stretch horizontally
                .padding(horizontal = 16.dp, vertical = 32.dp) // add padding
        )

        Button(
            onClick = {
                glView.queueEvent {
                    glView.renderer.captureFrame(width = glView.width, height = glView.height)
                }
            },
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.BottomCenter) // position at bottom
        ) {
            Text("Take Picture")
        }
    }
}