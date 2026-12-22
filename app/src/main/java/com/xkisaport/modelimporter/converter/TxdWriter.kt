package com.xkisaport.modelimporter.converter

import android.graphics.Bitmap
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_STRUCT
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_TEXDICTIONARY
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_TEXTURENATIVE
import com.xkisaport.modelimporter.converter.RenderWareTypes.concat
import com.xkisaport.modelimporter.converter.RenderWareTypes.emptyExtension
import com.xkisaport.modelimporter.converter.RenderWareTypes.rwString
import com.xkisaport.modelimporter.converter.RenderWareTypes.section
import com.xkisaport.modelimporter.model.ImportedModel
import java.nio.ByteBuffer
import java.nio.ByteOrder

object TxdWriter {
    private const val D3D9_PLATFORM_ID = 9
    private const val RASTER_FORMAT_8888 = 0x0500
    private const val D3DFMT_A8R8G8B8 = 21

    fun write(model: ImportedModel, maxTextureSize: Int = 512): ByteArray {
        val textures = model.materials
            .filter { !it.textureName.isNullOrBlank() && it.textureBitmap != null }
            .distinctBy { it.textureName }

        val header = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(textures.size.toShort())
            .putShort(2.toShort())
            .array()

        val texChunks = textures.map { mat ->
            val resized = resizeToPowerOfTwo(mat.textureBitmap!!, maxTextureSize)
            val w = resized.width
            val h = resized.height
            val pixels = IntArray(w * h)
            resized.getPixels(pixels, 0, w, 0, 0, w, h)

            val dataSize = w * h * 4
            val buf = ByteBuffer.allocate(88 + 4 + dataSize).order(ByteOrder.LITTLE_ENDIAN)

            buf.putInt(D3D9_PLATFORM_ID)
            buf.putShort(0x1106.toShort())
            buf.put(0)
            buf.put(0)

            val nameBytes = ByteArray(32)
            val rawName = mat.textureName!!.toByteArray(Charsets.US_ASCII)
            rawName.copyInto(nameBytes, 0, 0, rawName.size.coerceAtMost(31))
            buf.put(nameBytes)

            buf.put(ByteArray(32))

            buf.putInt(RASTER_FORMAT_8888)
            buf.putInt(D3DFMT_A8R8G8B8)
            buf.putShort(w.toShort())
            buf.putShort(h.toShort())
            buf.put(32.toByte())
            buf.put(1.toByte())
            buf.put(4.toByte())
            buf.put(0x01.toByte())

            buf.putInt(dataSize)
            for (argb in pixels) {
                val a = (argb ushr 24) and 0xFF
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                buf.put(b.toByte())
                buf.put(g.toByte())
                buf.put(r.toByte())
                buf.put(a.toByte())
            }

            section(RW_TEXTURENATIVE, concat(section(RW_STRUCT, buf.array()), emptyExtension()))
        }

        return section(
            RW_TEXDICTIONARY,
            concat(section(RW_STRUCT, header), *texChunks.toTypedArray(), emptyExtension())
        )
    }

    private fun resizeToPowerOfTwo(src: Bitmap, maxDim: Int): Bitmap {
        val targetW = nearestPow2(src.width.coerceIn(16, maxDim))
        val targetH = nearestPow2(src.height.coerceIn(16, maxDim))
        return if (src.width == targetW && src.height == targetH) {
            src
        } else {
            Bitmap.createScaledBitmap(src, targetW, targetH, true)
        }
    }

    private fun nearestPow2(value: Int): Int {
        var p = 16
        while (p < value && p < 2048) p *= 2
        return p
    }
}
