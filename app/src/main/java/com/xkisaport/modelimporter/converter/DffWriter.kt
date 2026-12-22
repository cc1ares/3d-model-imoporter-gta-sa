package com.xkisaport.modelimporter.converter

import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_ATOMIC
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_BINMESHPLG
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_CLUMP
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_EXTENSION
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_FRAMELIST
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_GEOMETRY
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_GEOMETRYLIST
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_MATERIAL
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_MATERIALLIST
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_STRUCT
import com.xkisaport.modelimporter.converter.RenderWareTypes.RW_TEXTURE
import com.xkisaport.modelimporter.converter.RenderWareTypes.concat
import com.xkisaport.modelimporter.converter.RenderWareTypes.emptyExtension
import com.xkisaport.modelimporter.converter.RenderWareTypes.rwString
import com.xkisaport.modelimporter.converter.RenderWareTypes.section
import com.xkisaport.modelimporter.model.ConversionOptions
import com.xkisaport.modelimporter.model.ImportedModel
import com.xkisaport.modelimporter.model.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

object DffWriter {
    private const val RP_GEOMETRY_POSITIONS = 0x02
    private const val RP_GEOMETRY_TEXTURED = 0x04
    private const val RP_GEOMETRY_PRELIT = 0x08
    private const val RP_GEOMETRY_NORMALS = 0x10
    private const val RP_GEOMETRY_LIGHT = 0x20
    private const val RP_GEOMETRY_MODULATE_COLOR = 0x40

    fun write(model: ImportedModel, options: ConversionOptions): ByteArray {
        val verts = model.vertices.map { v ->
            val scaled = Vec3(v.x * options.scale, v.y * options.scale, v.z * options.scale)
            if (options.yUpToZUp) Vec3(scaled.x, -scaled.z, scaled.y) else scaled
        }
        val norms = model.normals.map { n ->
            if (options.yUpToZUp) Vec3(n.x, -n.z, n.y) else n
        }
        val uvs = model.uvs.map { uv ->
            if (options.flipV) uv.copy(v = 1f - uv.v) else uv
        }

        val numVerts = verts.size
        val numTris = model.triangles.size

        var cx = 0f; var cy = 0f; var cz = 0f
        if (numVerts > 0) {
            for (v in verts) { cx += v.x; cy += v.y; cz += v.z }
            cx /= numVerts; cy /= numVerts; cz /= numVerts
        }
        var maxR = 0.01f
        for (v in verts) {
            val dx = v.x - cx; val dy = v.y - cy; val dz = v.z - cz
            val r = sqrt(dx * dx + dy * dy + dz * dz)
            if (r > maxR) maxR = r
        }

        val clumpStruct = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(1)
            .putInt(0)
            .putInt(0)
            .array()

        val frameBuf = ByteBuffer.allocate(4 + 56).order(ByteOrder.LITTLE_ENDIAN)
        frameBuf.putInt(1)
        val identity = floatArrayOf(
            1f, 0f, 0f,
            0f, 1f, 0f,
            0f, 0f, 1f,
            0f, 0f, 0f
        )
        for (f in identity) frameBuf.putFloat(f)
        frameBuf.putInt(-1)
        frameBuf.putInt(0)
        val frameList = section(
            RW_FRAMELIST,
            concat(section(RW_STRUCT, frameBuf.array()), emptyExtension())
        )

        val flags = RP_GEOMETRY_POSITIONS or
            RP_GEOMETRY_TEXTURED or
            RP_GEOMETRY_PRELIT or
            RP_GEOMETRY_NORMALS or
            RP_GEOMETRY_LIGHT or
            RP_GEOMETRY_MODULATE_COLOR or
            (1 shl 16)

        val geoHeaderSize = 16
        val prelitSize = numVerts * 4
        val uvSize = numVerts * 8
        val triSize = numTris * 8
        val morphSize = 24 + numVerts * 12 + numVerts * 12
        val geoBuf = ByteBuffer.allocate(geoHeaderSize + prelitSize + uvSize + triSize + morphSize)
            .order(ByteOrder.LITTLE_ENDIAN)

        geoBuf.putInt(flags)
        geoBuf.putInt(numTris)
        geoBuf.putInt(numVerts)
        geoBuf.putInt(1)

        repeat(numVerts) {
            geoBuf.put(0xFF.toByte())
            geoBuf.put(0xFF.toByte())
            geoBuf.put(0xFF.toByte())
            geoBuf.put(0xFF.toByte())
        }

        for (uv in uvs) {
            geoBuf.putFloat(uv.u)
            geoBuf.putFloat(uv.v)
        }

        for (t in model.triangles) {
            geoBuf.putShort(t.v1.toShort())
            geoBuf.putShort(t.v0.toShort())
            geoBuf.putShort(t.materialIndex.toShort())
            geoBuf.putShort(t.v2.toShort())
        }

        geoBuf.putFloat(cx)
        geoBuf.putFloat(cy)
        geoBuf.putFloat(cz)
        geoBuf.putFloat(maxR)
        geoBuf.putInt(1)
        geoBuf.putInt(1)

        for (v in verts) {
            geoBuf.putFloat(v.x)
            geoBuf.putFloat(v.y)
            geoBuf.putFloat(v.z)
        }
        for (n in norms) {
            geoBuf.putFloat(n.x)
            geoBuf.putFloat(n.y)
            geoBuf.putFloat(n.z)
        }

        val matCount = model.materials.size
        val matListHeader = ByteBuffer.allocate(4 + matCount * 4).order(ByteOrder.LITTLE_ENDIAN)
        matListHeader.putInt(matCount)
        repeat(matCount) { matListHeader.putInt(-1) }

        val matChunks = model.materials.map { mat ->
            val hasTex = !mat.textureName.isNullOrBlank()
            val mStruct = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(0)
                .put(mat.diffuseR.toByte())
                .put(mat.diffuseG.toByte())
                .put(mat.diffuseB.toByte())
                .put(mat.diffuseA.toByte())
                .putInt(0)
                .putInt(if (hasTex) 1 else 0)
                .putFloat(1.0f)
                .putFloat(0.5f)
                .putFloat(1.0f)
                .array()

            val texChunk = if (hasTex) {
                val texStruct = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                    .putShort(0x1106.toShort())
                    .putShort(0)
                    .array()
                section(
                    RW_TEXTURE,
                    concat(
                        section(RW_STRUCT, texStruct),
                        rwString(mat.textureName!!),
                        rwString(""),
                        emptyExtension()
                    )
                )
            } else ByteArray(0)

            section(
                RW_MATERIAL,
                concat(section(RW_STRUCT, mStruct), texChunk, emptyExtension())
            )
        }

        val materialList = section(
            RW_MATERIALLIST,
            concat(section(RW_STRUCT, matListHeader.array()), *matChunks.toTypedArray())
        )

        val grouped = model.triangles.groupBy { it.materialIndex }.toSortedMap()
        val numSplits = grouped.size
        val totalIndices = model.triangles.size * 3
        val binHeaderSize = 12 + numSplits * 8 + totalIndices * 4
        val binBuf = ByteBuffer.allocate(binHeaderSize).order(ByteOrder.LITTLE_ENDIAN)
        binBuf.putInt(0)
        binBuf.putInt(numSplits)
        binBuf.putInt(totalIndices)
        for ((matIdx, tris) in grouped) {
            binBuf.putInt(tris.size * 3)
            binBuf.putInt(matIdx)
            for (t in tris) {
                binBuf.putInt(t.v0)
                binBuf.putInt(t.v1)
                binBuf.putInt(t.v2)
            }
        }
        val geoExtension = section(RW_EXTENSION, section(RW_BINMESHPLG, binBuf.array()))

        val geometry = section(
            RW_GEOMETRY,
            concat(section(RW_STRUCT, geoBuf.array()), materialList, geoExtension)
        )

        val geoList = section(
            RW_GEOMETRYLIST,
            concat(
                section(RW_STRUCT, ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(1).array()),
                geometry
            )
        )

        val atomicStruct = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(0)
            .putInt(0)
            .putInt(5)
            .putInt(0)
            .array()
        val atomic = section(RW_ATOMIC, concat(section(RW_STRUCT, atomicStruct), emptyExtension()))

        return section(
            RW_CLUMP,
            concat(section(RW_STRUCT, clumpStruct), frameList, geoList, atomic, emptyExtension())
        )
    }
}
