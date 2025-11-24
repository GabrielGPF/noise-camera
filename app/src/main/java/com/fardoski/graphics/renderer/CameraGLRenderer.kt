package com.fardoski.graphics.renderer

import android.graphics.SurfaceTexture
import android.opengl.GLES20
import android.opengl.GLES11Ext
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import android.graphics.Bitmap
import android.content.Context
import android.net.Uri
import java.nio.IntBuffer

class CameraGlRenderer(
    val context: Context,
    private val onSurfaceTextureAvailable: (SurfaceTexture) -> Unit,
    private val onFrameAvailableRequestRender: () -> Unit
) : android.opengl.GLSurfaceView.Renderer {

    private var oesTextureId: Int = -1
    lateinit var surfaceTexture: SurfaceTexture
        private set

    private var program = 0
    private var aPositionLoc = 0
    private var aTexCoordLoc = 0
    private var uTextureLoc = 0
    private var uMvpLoc = 0
    private var uTexMatrixLoc = 0
    private var uGlitchIntensityLoc = 0

    private val vertexData = floatArrayOf(
        -1f, -1f, 0f, 1f,
        1f, -1f, 1f, 1f,
        -1f,  1f, 0f, 0f,
        1f,  1f, 1f, 0f
    )
    private val vertexBuffer = java.nio.ByteBuffer.allocateDirect(vertexData.size * 4)
        .order(java.nio.ByteOrder.nativeOrder())
        .asFloatBuffer().apply { put(vertexData); position(0) }

    private val mvpMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val transformMatrix = FloatArray(16)
    private var glitchIntensity = 0.5f // default

    fun setGlitchIntensity(value: Float) {
        glitchIntensity = value
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)

        oesTextureId = createOesTexture()
        surfaceTexture = SurfaceTexture(oesTextureId)

        // notify Compose
        onSurfaceTextureAvailable(surfaceTexture)

        // request render on each frame
        surfaceTexture.setOnFrameAvailableListener { onFrameAvailableRequestRender() }

        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPositionLoc = GLES20.glGetAttribLocation(program, "a_Position")
        aTexCoordLoc = GLES20.glGetAttribLocation(program, "a_TexCoord")
        uTextureLoc = GLES20.glGetUniformLocation(program, "u_Texture")
        uMvpLoc = GLES20.glGetUniformLocation(program, "u_MVP")
        uTexMatrixLoc = GLES20.glGetUniformLocation(program, "u_TexMatrix")
        uGlitchIntensityLoc = GLES20.glGetUniformLocation(program, "u_GlitchIntensity")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(transformMatrix)

        GLES20.glUseProgram(program)

        vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(aPositionLoc, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)
        GLES20.glEnableVertexAttribArray(aPositionLoc)

        vertexBuffer.position(2)
        GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)
        GLES20.glEnableVertexAttribArray(aTexCoordLoc)

        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uTexMatrixLoc, 1, false, transformMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES20.glUniform1i(uTextureLoc, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)

        GLES20.glUniform1f(uGlitchIntensityLoc, glitchIntensity)

    }

    private fun createOesTexture(): Int {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        val id = tex[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, id)
        GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
        GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
        GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE.toFloat())
        GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE.toFloat())
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        return id
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = loadShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = loadShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, v)
        GLES20.glAttachShader(program, f)
        GLES20.glLinkProgram(program)
        return program
    }

    private fun loadShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap, filename: String = "NoiseCam_${System.currentTimeMillis()}.png") {
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "DCIM/NoiseCamera")
            }
        }

        val resolver = context.contentResolver
        val uri: Uri? = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

        if (uri != null) {
            resolver.openOutputStream(uri)?.let { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
    }

    fun captureFrame(width: Int, height: Int) {
        val buffer = IntArray(width * height)
        val intBuffer = IntBuffer.wrap(buffer)
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, intBuffer)

        // Swap R <-> B
        for (i in buffer.indices) {
            val pixel = buffer[i]
            val a = (pixel shr 24) and 0xFF
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            buffer[i] = (a shl 24) or (b shl 16) or (g shl 8) or r
        }

        // Create bitmap
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(buffer, 0, width, 0, 0, width, height)

        val matrix = android.graphics.Matrix().apply {
            preScale(1f, -1f)  // flips vertically
        }

        // Vertical flip
        val flipped = Bitmap.createBitmap(bitmap, 0, 0, width, height, matrix, true)

        saveBitmapToGallery(context, flipped)
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 a_Position;
            attribute vec2 a_TexCoord;
            varying vec2 v_TexCoord;
            uniform mat4 u_MVP;
            uniform mat4 u_TexMatrix;
            void main() {
                gl_Position = u_MVP * a_Position;
                v_TexCoord = vec2(
                    1.0 - (u_TexMatrix * vec4(a_TexCoord, 0.0, 1.0)).x, 
                    (u_TexMatrix * vec4(a_TexCoord, 0.0, 1.0)).y
                );
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            
            varying vec2 v_TexCoord;
            uniform samplerExternalOES u_Texture;
            uniform float u_GlitchIntensity; // 0.0 = no effect, 1.0 = full effect
            
            void main() {
                vec2 uv = v_TexCoord;
            
                // Example glitch: small horizontal displacement
                uv.x += sin(uv.y * 50.0) * 0.02 * u_GlitchIntensity;
                
                vec4 color = texture2D(u_Texture, uv);
            
                gl_FragColor = color;
            }
        """
    }
}