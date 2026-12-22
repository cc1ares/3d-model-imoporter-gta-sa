package com.xkisaport.modelimporter.importer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.xkisaport.modelimporter.model.ImportedModel
import com.xkisaport.modelimporter.model.MaterialDef
import com.xkisaport.modelimporter.model.Triangle
import com.xkisaport.modelimporter.model.Vec2
import com.xkisaport.modelimporter.model.Vec3
import java.io.InputStream
import kotlin.math.sqrt

object ObjParser {
    fun parse(
        inputStream: InputStream,
        sourceName: String,
        companionTextures: Map<String, Bitmap> = emptyMap(),
        mtlStream: InputStream? = null
    ): ImportedModel {
        val rawPositions = ArrayList<Vec3>()
        val rawNormals = ArrayList<Vec3>()
        val rawUvs = ArrayList<Vec2>()

        val parsedMaterials = linkedMapOf<String, MaterialDef>()
        if (mtlStream != null) {
            parsedMaterials.putAll(parseMtl(mtlStream, companionTextures))
        }
        if (parsedMaterials.isEmpty()) {
            val firstTex = companionTextures.entries.firstOrNull()
            parsedMaterials["default"] = MaterialDef(
                name = "default",
                textureName = firstTex?.key?.substringBeforeLast('.')?.take(28),
                textureBitmap = firstTex?.value
            )
        }

        val outVertices = ArrayList<Vec3>()
        val outNormals = ArrayList<Vec3>()
        val outUvs = ArrayList<Vec2>()
        val outTriangles = ArrayList<Triangle>()
        val vertexCache = HashMap<String, Int>()

        val matList = parsedMaterials.values.toMutableList()
        val matIndexMap = matList.mapIndexed { idx, m -> m.name to idx }.toMap().toMutableMap()
        var currentMatIdx = 0

        fun resolveVertex(token: String): Int {
            vertexCache[token]?.let { return it }
            val parts = token.split("/")
            val pIdx = parseObjIndex(parts[0], rawPositions.size)
            val tIdx = if (parts.size > 1 && parts[1].isNotEmpty()) parseObjIndex(parts[1], rawUvs.size) else -1
            val nIdx = if (parts.size > 2 && parts[2].isNotEmpty()) parseObjIndex(parts[2], rawNormals.size) else -1

            val pos = if (pIdx in rawPositions.indices) rawPositions[pIdx] else Vec3(0f, 0f, 0f)
            val uv = if (tIdx in rawUvs.indices) rawUvs[tIdx] else Vec2(0f, 0f)
            val nrm = if (nIdx in rawNormals.indices) rawNormals[nIdx] else Vec3(0f, 1f, 0f)

            val idx = outVertices.size
            outVertices.add(pos)
            outUvs.add(uv)
            outNormals.add(nrm)
            vertexCache[token] = idx
            return idx
        }

        inputStream.bufferedReader().useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val tokens = line.split(Regex("\\s+"))
                when (tokens[0]) {
                    "v" -> if (tokens.size >= 4) {
                        rawPositions.add(
                            Vec3(
                                tokens[1].toFloatOrNull() ?: 0f,
                                tokens[2].toFloatOrNull() ?: 0f,
                                tokens[3].toFloatOrNull() ?: 0f
                            )
                        )
                    }
                    "vt" -> if (tokens.size >= 3) {
                        rawUvs.add(
                            Vec2(
                                tokens[1].toFloatOrNull() ?: 0f,
                                tokens[2].toFloatOrNull() ?: 0f
                            )
                        )
                    }
                    "vn" -> if (tokens.size >= 4) {
                        rawNormals.add(
                            normalize(
                                Vec3(
                                    tokens[1].toFloatOrNull() ?: 0f,
                                    tokens[2].toFloatOrNull() ?: 0f,
                                    tokens[3].toFloatOrNull() ?: 0f
                                )
                            )
                        )
                    }
                    "usemtl" -> if (tokens.size >= 2) {
                        val mName = tokens.drop(1).joinToString(" ")
                        currentMatIdx = matIndexMap.getOrPut(mName) {
                            val tex = companionTextures[mName] ?: companionTextures.entries.firstOrNull()?.value
                            val texName = if (tex != null) mName.replace(Regex("[^a-zA-Z0-9_]"), "_").take(28) else null
                            matList.add(
                                MaterialDef(
                                    name = mName,
                                    textureName = texName,
                                    textureBitmap = tex
                                )
                            )
                            matList.lastIndex
                        }
                    }
                    "f" -> if (tokens.size >= 4) {
                        val faceVerts = tokens.drop(1).map { resolveVertex(it) }
                        for (i in 1 until faceVerts.size - 1) {
                            outTriangles.add(
                                Triangle(
                                    v0 = faceVerts[0],
                                    v1 = faceVerts[i],
                                    v2 = faceVerts[i + 1],
                                    materialIndex = currentMatIdx
                                )
                            )
                        }
                    }
                }
            }
        }

        if (rawNormals.isEmpty() && outTriangles.isNotEmpty()) {
            val computed = computeVertexNormals(outVertices, outTriangles)
            outNormals.clear()
            outNormals.addAll(computed)
        }

        return ImportedModel(
            sourceName = sourceName,
            format = "OBJ",
            vertices = outVertices,
            normals = outNormals,
            uvs = outUvs,
            triangles = outTriangles,
            materials = matList
        )
    }

    private fun parseMtl(
        mtlStream: InputStream,
        companionTextures: Map<String, Bitmap>
    ): Map<String, MaterialDef> {
        val result = linkedMapOf<String, MaterialDef>()
        var currentName: String? = null
        var r = 255; var g = 255; var b = 255; var a = 255
        var texName: String? = null
        var texBmp: Bitmap? = null

        fun flush() {
            val name = currentName ?: return
            result[name] = MaterialDef(
                name = name,
                diffuseR = r,
                diffuseG = g,
                diffuseB = b,
                diffuseA = a,
                textureName = texName,
                textureBitmap = texBmp
            )
        }

        mtlStream.bufferedReader().useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val tokens = line.split(Regex("\\s+"))
                when (tokens[0]) {
                    "newmtl" -> {
                        flush()
                        currentName = tokens.drop(1).joinToString(" ")
                        r = 255; g = 255; b = 255; a = 255
                        texName = null; texBmp = null
                    }
                    "Kd" -> if (tokens.size >= 4) {
                        r = ((tokens[1].toFloatOrNull() ?: 1f) * 255f).toInt().coerceIn(0, 255)
                        g = ((tokens[2].toFloatOrNull() ?: 1f) * 255f).toInt().coerceIn(0, 255)
                        b = ((tokens[3].toFloatOrNull() ?: 1f) * 255f).toInt().coerceIn(0, 255)
                    }
                    "d" -> if (tokens.size >= 2) {
                        a = ((tokens[1].toFloatOrNull() ?: 1f) * 255f).toInt().coerceIn(0, 255)
                    }
                    "map_Kd" -> if (tokens.size >= 2) {
                        val fileName = tokens.last().substringAfterLast('/').substringAfterLast('\\')
                        texName = fileName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_]"), "_").take(28)
                        texBmp = companionTextures.entries.firstOrNull {
                            it.key.equals(fileName, ignoreCase = true)
                        }?.value
                    }
                }
            }
        }
        flush()
        return result
    }

    private fun parseObjIndex(raw: String, size: Int): Int {
        val v = raw.toIntOrNull() ?: return -1
        return if (v > 0) v - 1 else size + v
    }

    fun normalize(v: Vec3): Vec3 {
        val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
        return if (len > 1e-6f) Vec3(v.x / len, v.y / len, v.z / len) else Vec3(0f, 0f, 1f)
    }

    fun computeVertexNormals(vertices: List<Vec3>, triangles: List<Triangle>): List<Vec3> {
        val accum = Array(vertices.size) { FloatArray(3) }
        for (tri in triangles) {
            if (tri.v0 !in vertices.indices || tri.v1 !in vertices.indices || tri.v2 !in vertices.indices) continue
            val p0 = vertices[tri.v0]
            val p1 = vertices[tri.v1]
            val p2 = vertices[tri.v2]
            val ux = p1.x - p0.x; val uy = p1.y - p0.y; val uz = p1.z - p0.z
            val vx = p2.x - p0.x; val vy = p2.y - p0.y; val vz = p2.z - p0.z
            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx
            for (vi in intArrayOf(tri.v0, tri.v1, tri.v2)) {
                accum[vi][0] += nx
                accum[vi][1] += ny
                accum[vi][2] += nz
            }
        }
        return accum.map { normalize(Vec3(it[0], it[1], it[2])) }
    }
}
