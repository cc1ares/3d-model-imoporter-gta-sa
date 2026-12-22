package com.xkisaport.modelimporter.importer

import android.graphics.Bitmap
import com.xkisaport.modelimporter.model.ImportedModel
import com.xkisaport.modelimporter.model.MaterialDef
import com.xkisaport.modelimporter.model.Triangle
import com.xkisaport.modelimporter.model.Vec2
import com.xkisaport.modelimporter.model.Vec3
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object StlParser {
    fun parse(
        inputStream: InputStream,
        sourceName: String,
        companionTextures: Map<String, Bitmap> = emptyMap()
    ): ImportedModel {
        val bytes = inputStream.readBytes()
        val isBinary = bytes.size >= 84 && run {
            val triCount = ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int
            triCount > 0 && 84L + triCount.toLong() * 50L == bytes.size.toLong()
        }

        val vertices = ArrayList<Vec3>()
        val normals = ArrayList<Vec3>()
        val uvs = ArrayList<Vec2>()
        val triangles = ArrayList<Triangle>()

        if (isBinary) {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            buf.position(80)
            val triCount = buf.int
            for (i in 0 until triCount) {
                val nx = buf.float; val ny = buf.float; val nz = buf.float
                val n = ObjParser.normalize(Vec3(nx, ny, nz))
                val base = vertices.size
                for (j in 0 until 3) {
                    val x = buf.float; val y = buf.float; val z = buf.float
                    vertices.add(Vec3(x, y, z))
                    normals.add(n)
                    uvs.add(Vec2(x * 0.5f + 0.5f, z * 0.5f + 0.5f))
                }
                buf.short
                triangles.add(Triangle(base, base + 1, base + 2, 0))
            }
        } else {
            val text = bytes.toString(Charsets.UTF_8)
            var currentNormal = Vec3(0f, 0f, 1f)
            val faceVerts = ArrayList<Vec3>(3)
            for (rawLine in text.lineSequence()) {
                val line = rawLine.trim()
                when {
                    line.startsWith("facet normal") -> {
                        val p = line.split(Regex("\\s+"))
                        if (p.size >= 5) {
                            currentNormal = ObjParser.normalize(
                                Vec3(p[2].toFloatOrNull() ?: 0f, p[3].toFloatOrNull() ?: 0f, p[4].toFloatOrNull() ?: 1f)
                            )
                        }
                    }
                    line.startsWith("vertex") -> {
                        val p = line.split(Regex("\\s+"))
                        if (p.size >= 4) {
                            faceVerts.add(
                                Vec3(p[1].toFloatOrNull() ?: 0f, p[2].toFloatOrNull() ?: 0f, p[3].toFloatOrNull() ?: 0f)
                            )
                        }
                    }
                    line.startsWith("endfacet") -> {
                        if (faceVerts.size >= 3) {
                            val base = vertices.size
                            for (v in faceVerts.take(3)) {
                                vertices.add(v)
                                normals.add(currentNormal)
                                uvs.add(Vec2(v.x * 0.5f + 0.5f, v.z * 0.5f + 0.5f))
                            }
                            triangles.add(Triangle(base, base + 1, base + 2, 0))
                        }
                        faceVerts.clear()
                    }
                }
            }
        }

        val firstTex = companionTextures.entries.firstOrNull()
        val mat = MaterialDef(
            name = "stl_default",
            textureName = firstTex?.key?.substringBeforeLast('.')?.take(28),
            textureBitmap = firstTex?.value
        )

        return ImportedModel(
            sourceName = sourceName,
            format = "STL",
            vertices = vertices,
            normals = normals,
            uvs = uvs,
            triangles = triangles,
            materials = listOf(mat)
        )
    }
}
