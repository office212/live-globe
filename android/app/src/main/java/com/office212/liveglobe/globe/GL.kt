package com.office212.liveglobe.globe

import android.graphics.Bitmap
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

internal object GL {
    fun program(vs: String, fs: String): Int {
        val p = glCreateProgram()
        glAttachShader(p, shader(GL_VERTEX_SHADER, vs))
        glAttachShader(p, shader(GL_FRAGMENT_SHADER, fs))
        glLinkProgram(p)
        val ok = IntArray(1); glGetProgramiv(p, GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) error("link: " + glGetProgramInfoLog(p))
        return p
    }

    private fun shader(type: Int, src: String): Int {
        val s = glCreateShader(type)
        glShaderSource(s, src); glCompileShader(s)
        val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) { val log = glGetShaderInfoLog(s); Log.e("LiveGlobe", "shader: $log\n$src"); error("shader: $log") }
        return s
    }

    fun floats(n: Int): FloatBuffer = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    fun floats(a: FloatArray): FloatBuffer = floats(a.size).apply { put(a); position(0) }
    fun shorts(a: ShortArray): ShortBuffer = ByteBuffer.allocateDirect(a.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(a); position(0) }

    fun buffer(target: Int, data: java.nio.Buffer, bytes: Int, usage: Int = GL_STATIC_DRAW): Int {
        val b = IntArray(1); glGenBuffers(1, b, 0)
        glBindBuffer(target, b[0]); glBufferData(target, bytes, data, usage)
        return b[0]
    }

    /** Uploads a bitmap with mipmaps and the best filtering the GPU offers. */
    fun texture(bmp: Bitmap, existing: Int = 0, repeatS: Boolean = true): Int {
        val t = if (existing != 0) existing else IntArray(1).also { glGenTextures(1, it, 0) }[0]
        glBindTexture(GL_TEXTURE_2D, t)
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bmp, 0)
        glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, if (repeatS) GL_REPEAT else GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        if (anisotropy > 1f) glTexParameterf(GL_TEXTURE_2D, 0x84FE /* TEXTURE_MAX_ANISOTROPY_EXT */, anisotropy)
        return t
    }

    var anisotropy = 0f
    fun detectAnisotropy() {
        val ext = glGetString(GL_EXTENSIONS) ?: ""
        if (ext.contains("GL_EXT_texture_filter_anisotropic")) {
            val m = FloatArray(1); glGetFloatv(0x84FF /* MAX_TEXTURE_MAX_ANISOTROPY_EXT */, m, 0)
            anisotropy = minOf(8f, m[0])
        }
    }
}
