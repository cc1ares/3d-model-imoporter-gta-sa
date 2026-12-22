package com.xkisaport.modelimporter.importer

import android.graphics.Bitmap
import com.xkisaport.modelimporter.model.ImportedModel
import com.xkisaport.modelimporter.model.MaterialDef
import com.xkisaport.modelimporter.model.Triangle
import com.xkisaport.modelimporter.model.Vec2
import com.xkisaport.modelimporter.model.Vec3
import java.io.InputStream

object PlyParser {
    fun parse(
        inputStream: InputStream,
        sourceName: String,
        companionTextures: Map<String, Bitmap> = emptyMap()
    ): ImportedModel {
        val lines = inputStream.bufferedReader().readLines()
        var vertexCount = 0
        var faceCount = 0
        var headerEnd = 0
        val vertexProps = ArrayList<String>()
        var inVertexSection = false

        for ((idx, raw) in lines.withIndex()) {
            val line = raw.trim()
            if (line.startsWith("element vertex")) {
                vertexCount = line.substringAfterLast(' ').toIntOrNull() ?: 0
                inVertexSection = true
            } else if (line.startsWith("element face")) {
                faceCount = line.substringAfterLast(' ').toIntOrNull() ?: 0
                inVertexSection = false
            } else if (line.startsWith("property") && inVertexSection) {
                vertexProps.add(line.substringAfterLast(' '))
            } else if (line == "end_header") {
                headerEnd = idx + 1
                break
            }
        }

        val ix = vertexProps.indexOf("x").takeIf { it >= 0 } ?: 0
        val iy = vertexProps.indexOf("y").takeIf { it >= 0 } ?: 1
        val iz = vertexProps.indexOf("z").takeIf { it >= 0 } ?: 2
        val inx = vertexProps.indexOf("nx")
        val iny = vertexProps.indexOf("ny")
        val inz = vertexProps.indexOf("nz")
        val iu = vertexProps.indexOfFirst { it == "s" || it == "u" || it == "texture_u" }
        val iv = vertexProps.indexOfFirst { it == "t" || it == "v" || it == "texture_v" }

        val vertices = ArrayList<Vec3>(vertexCount)
        val normals = ArrayList<Vec3>(vertexCount)
        val uvs = ArrayList<Vec2>(vertexCount)
        val triangles = ArrayList<Triangle>()

        var cursor = headerEnd
        for (i in 0 until vertexCount) {
            if (cursor >= lines.size) break
            val t = lines[cursor++].trim().split(Regex("\\s+"))
            val x = t.getOrNull(ix)?.toFloatOrNull() ?: 0f
            val y = t.getOrNull(iy)?.toFloatOrNull() ?: 0f
            val z = t.getOrNull(iz)?.toFloatOrNull() ?: 0f
            vertices.add(Vec3(x, y, z))

            if (inx >= 0 && iny >= 0 && inz >= 0) {
                normals.add(
                    ObjParser.normalize(
                        Vec3(
                            t.getOrNull(inx)?.toFloatOrNull() ?: 0f,
                            t.getOrNull(iny)?.toFloatOrNull() ?: 0f,
                            t.getOrNull(inz)?.toFloatOrNull() ?: 1f
                        )
                    )
                )
            } else {
                normals.add(Vec3(0f, 0f, 1f))
            }

            if (iu >= 0 && iv >= 0) {
                uvs.add(
                    Vec2(
                        t.getOrNull(iu)?.toFloatOrNull() ?: 0f,
                        t.getOrNull(iv)?.toFloatOrNull() ?: 0f
                    )
                )
            } else {
                uvs.add(Vec2(x * 0.5f + 0.5f, y * 0.5f + 0.5f))
            }
        }

        for (i in 0 until faceCount) {
            if (cursor >= lines.size) break
            val t = lines[cursor++].trim().split(Regex("\\s+"))
            val n = t.getOrNull(0)?.toIntOrNull() ?: continue
            if (n < 3 || t.size < n + 1) continue
            val indices = (1..n).mapNotNull { t[it].toIntOrNull() }
            for (j in 1 until indices.size - 1) {
                triangles.add(Triangle(indices[0], indices[j], indices[j + 1], 0))
            }
        }

        val finalNormals = if (inx < 0 && triangles.isNotEmpty()) {
            ObjParser.computeVertexNormals(vertices, triangles)
        } else normals

        val firstTex = companionTextures.entries.firstOrNull()
        val mat = MaterialDef(
            name = "ply_default",
            textureName = firstTex?.key?.substringBeforeLast('.')?.take(28),
            textureBitmap = firstTex?.value
        )

        return ImportedModel(
            sourceName = sourceName,
            format = "PLY",
            vertices = vertices,
            normals = finalNormals,
            uvs = uvs,
            triangles = triangles,
            materials = listOf(mat)
        )
    }
}
