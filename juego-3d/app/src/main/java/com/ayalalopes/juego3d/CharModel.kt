package com.ayalalopes.juego3d

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

/**
 * Personaje 3D con malla y textura reales (assets/man.bin, lucia.bin, personajes.jpg).
 * Formato .bin: int nVert, int nIdx, nVert * 9 floats (pos3, normal3, uv2, peso de pierna), nIdx shorts.
 * Las piernas se mueven en el shader girando cada lado alrededor de la cadera.
 */
class CharMesh(assets: AssetManager, name: String, val hip: Float) {
    val verts: FloatBuffer
    val idx: ShortBuffer
    val nIdx: Int

    init {
        val st = assets.open(name)
        val bytes = st.readBytes()
        st.close()
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val nv = bb.getInt(0)
        nIdx = bb.getInt(4)
        val vf = ByteBuffer.allocateDirect(nv * 36).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in 0 until nv * 9) vf.put(bb.getFloat(8 + i * 4))
        vf.position(0)
        verts = vf
        val io = ByteBuffer.allocateDirect(nIdx * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        val base = 8 + nv * 36
        for (i in 0 until nIdx) io.put(bb.getShort(base + i * 2))
        io.position(0)
        idx = io
    }
}

object CharTex {
    fun load(assets: AssetManager, name: String): Int {
        val st = assets.open(name)
        val bmp: Bitmap = BitmapFactory.decodeStream(st)
        st.close()
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return ids[0]
    }
}
