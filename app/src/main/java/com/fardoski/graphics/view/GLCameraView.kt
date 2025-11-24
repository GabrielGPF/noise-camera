package com.fardoski.graphics.view
import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import com.fardoski.graphics.renderer.CameraGlRenderer

class GLCameraView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    private val onSurfaceTextureAvailable: ((android.graphics.SurfaceTexture) -> Unit)? = null
) : GLSurfaceView(context, attrs) {

    val renderer: CameraGlRenderer

    init {
        setEGLContextClientVersion(2)
        renderer = CameraGlRenderer(
            context = context,
            onSurfaceTextureAvailable = { st ->
                onSurfaceTextureAvailable?.invoke(st)
            },
            onFrameAvailableRequestRender = {
                this.requestRender()
            }
        )
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }
}