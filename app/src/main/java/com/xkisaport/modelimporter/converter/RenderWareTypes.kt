package com.xkisaport.modelimporter.converter

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object RenderWareTypes {
    // GTA: San Andreas PC 1.0 RenderWare 3.6.0.3 version stamp
    const val RW_VERSION_GTASA = 0x1803FFFF

    const val RW_STRUCT = 0x0001
    const val RW_STRING = 0x0002
    const val RW_EXTENSION = 0x0003
    const val RW_TEXTURE = 0x0006
    const val RW_MATERIAL = 0x0007
    const val RW_MATERIALLIST = 0x0008
    const val RW_FRAMELIST = 0x000E
    const val RW_GEOMETRY = 0x000F
    const val RW_CLUMP = 0x0010
    const val RW_ATOMIC = 0x0014
    const val RW_TEXTURENATIVE = 0x0015
    const val RW_TEXDICTIONARY = 0x0016
    const val RW_GEOMETRYLIST = 0x001A
    const val RW_BINMESHPLG = 0x050E

    fun section(type: Int, payload: ByteArray, version: Int = RW_VERSION_GTASA): ByteArray {
        val buf = ByteBuffer.allocate(12 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(type)
        buf.putInt(payload.size)
        buf.putInt(version)
        buf.put(payload)
        return buf.array()
    }

    fun rwString(value: String): ByteArray {
        val raw = value.toByteArray(Charsets.US_ASCII)
        val paddedLen = ((raw.size + 1) + 3) and 3.inv()
        val buf = ByteArray(paddedLen)
        raw.copyInto(buf, 0, 0, raw.size.coerceAtMost(paddedLen - 1))
        return section(RW_STRING, buf)
    }

    fun concat(vararg chunks: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (c in chunks) out.write(c)
        return out.toByteArray()
    }

    fun emptyExtension(): ByteArray = section(RW_EXTENSION, ByteArray(0))
}
