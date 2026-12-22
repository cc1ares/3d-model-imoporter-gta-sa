package com.xkisaport.modelimporter.importer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.xkisaport.modelimporter.model.ImportedModel
import com.xkisaport.modelimporter.model.MaterialDef
import com.xkisaport.modelimporter.model.Triangle
import com.xkisaport.modelimporter.model.Vec2
import com.xkisaport.modelimporter.model.Vec3
import org.json.JSONObject
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object GlbGltfParser {
    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942  // "BIN\0"

    fun parseGlb(inputStream: InputStream, sourceName: String): ImportedModel {
        val data = inputStream.readBytes()
        require(data.size >= 20) { "File GLB terlalu kecil atau rusak." }
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        require(magic == GLB_MAGIC) { "Header file GLB tidak valid." }
        buf.int
        val totalLen = buf.int.coerceAtMost(data.size)

        var jsonText: String? = null
        var binChunk: ByteArray = ByteArray(0)

        while (buf.position() + 8 <= totalLen) {
            val chunkLen = buf.int
            val chunkType = buf.int
            if (buf.position() + chunkLen > data.size) break
            val chunkData = ByteArray(chunkLen)
            buf.get(chunkData)
            when (chunkType) {
                CHUNK_JSON -> jsonText = chunkData.toString(Charsets.UTF_8)
                CHUNK_BIN -> binChunk = chunkData
            }
        }

        val root = JSONObject(requireNotNull(jsonText) { "Chunk JSON tidak ditemukan di dalam GLB." })
        return parseGltfJson(root, binChunk, sourceName, "GLB")
    }

    fun parseGltf(inputStream: InputStream, sourceName: String): ImportedModel {
        val jsonText = inputStream.bufferedReader().readText()
        val root = JSONObject(jsonText)
        val buffers = root.optJSONArray("buffers")
        var binChunk = ByteArray(0)
        if (buffers != null && buffers.length() > 0) {
            val uri = buffers.getJSONObject(0).optString("uri", "")
            if (uri.startsWith("data:")) {
                val base64 = uri.substringAfter("base64,", "")
                if (base64.isNotEmpty()) {
                    binChunk = Base64.decode(base64, Base64.DEFAULT)
                }
            }
        }
        return parseGltfJson(root, binChunk, sourceName, "glTF")
    }

    private fun parseGltfJson(
        root: JSONObject,
        bin: ByteArray,
        sourceName: String,
        formatLabel: String
    ): ImportedModel {
        val bufferViews = root.optJSONArray("bufferViews")
        val accessors = root.optJSONArray("accessors")
        val meshes = root.optJSONArray("meshes")
        val materialsJson = root.optJSONArray("materials")
        val texturesJson = root.optJSONArray("textures")
        val imagesJson = root.optJSONArray("images")

        val decodedImages = HashMap<Int, Bitmap>()
        if (imagesJson != null && bufferViews != null) {
            for (i in 0 until imagesJson.length()) {
                val img = imagesJson.getJSONObject(i)
                val bvIdx = img.optInt("bufferView", -1)
                if (bvIdx >= 0 && bvIdx < bufferViews.length()) {
                    val bv = bufferViews.getJSONObject(bvIdx)
                    val offset = bv.optInt("byteOffset", 0)
                    val len = bv.optInt("byteLength", 0)
                    if (offset + len <= bin.size) {
                        BitmapFactory.decodeByteArray(bin, offset, len)?.let {
                            decodedImages[i] = it
                        }
                    }
                } else {
                    val uri = img.optString("uri", "")
                    if (uri.startsWith("data:")) {
                        val b64 = uri.substringAfter("base64,", "")
                        if (b64.isNotEmpty()) {
                            val rawImg = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(rawImg, 0, rawImg.size)?.let {
                                decodedImages[i] = it
                            }
                        }
                    }
                }
            }
        }

        val outMaterials = ArrayList<MaterialDef>()
        if (materialsJson != null && materialsJson.length() > 0) {
            for (i in 0 until materialsJson.length()) {
                val m = materialsJson.getJSONObject(i)
                val name = m.optString("name", "mat_$i").ifBlank { "mat_$i" }
                val pbr = m.optJSONObject("pbrMetallicRoughness")
                var r = 255; var g = 255; var b = 255; var a = 255
                var bmp: Bitmap? = null
                var texName: String? = null

                if (pbr != null) {
                    val bcf = pbr.optJSONArray("baseColorFactor")
                    if (bcf != null && bcf.length() >= 4) {
                        r = (bcf.getDouble(0) * 255.0).toInt().coerceIn(0, 255)
                        g = (bcf.getDouble(1) * 255.0).toInt().coerceIn(0, 255)
                        b = (bcf.getDouble(2) * 255.0).toInt().coerceIn(0, 255)
                        a = (bcf.getDouble(3) * 255.0).toInt().coerceIn(0, 255)
                    }
                    val bct = pbr.optJSONObject("baseColorTexture")
                    if (bct != null && texturesJson != null) {
                        val tIdx = bct.optInt("index", -1)
                        if (tIdx in 0 until texturesJson.length()) {
                            val srcIdx = texturesJson.getJSONObject(tIdx).optInt("source", -1)
                            bmp = decodedImages[srcIdx]
                            if (bmp != null) {
                                texName = name.replace(Regex("[^a-zA-Z0-9_]"), "_").take(24) + "_$i"
                            }
                        }
                    }
                }

                outMaterials.add(
                    MaterialDef(
                        name = name,
                        diffuseR = r, diffuseG = g, diffuseB = b, diffuseA = a,
                        textureName = texName,
                        textureBitmap = bmp
                    )
                )
            }
        }
        if (outMaterials.isEmpty()) {
            val firstBmp = decodedImages.values.firstOrNull()
            outMaterials.add(
                MaterialDef(
                    name = "gltf_default",
                    textureName = if (firstBmp != null) "char_tex0" else null,
                    textureBitmap = firstBmp
                )
            )
        }

        val outVertices = ArrayList<Vec3>()
        val outNormals = ArrayList<Vec3>()
        val outUvs = ArrayList<Vec2>()
        val outTriangles = ArrayList<Triangle>()

        if (meshes != null && accessors != null && bufferViews != null) {
            for (mi in 0 until meshes.length()) {
                val prims = meshes.getJSONObject(mi).optJSONArray("primitives") ?: continue
                for (pi in 0 until prims.length()) {
                    val prim = prims.getJSONObject(pi)
                    val attrs = prim.optJSONObject("attributes") ?: continue
                    val posAccIdx = attrs.optInt("POSITION", -1)
                    if (posAccIdx < 0) continue

                    val positions = readVec3Accessor(accessors.getJSONObject(posAccIdx), bufferViews, bin)
                    val nrmAccIdx = attrs.optInt("NORMAL", -1)
                    val normals = if (nrmAccIdx >= 0) {
                        readVec3Accessor(accessors.getJSONObject(nrmAccIdx), bufferViews, bin)
                    } else List(positions.size) { Vec3(0f, 1f, 0f) }

                    val uvAccIdx = attrs.optInt("TEXCOORD_0", -1)
                    val uvs = if (uvAccIdx >= 0) {
                        readVec2Accessor(accessors.getJSONObject(uvAccIdx), bufferViews, bin)
                    } else List(positions.size) { Vec2(0f, 0f) }

                    val baseVertex = outVertices.size
                    outVertices.addAll(positions)
                    for (i in positions.indices) {
                        outNormals.add(normals.getOrElse(i) { Vec3(0f, 1f, 0f) })
                        outUvs.add(uvs.getOrElse(i) { Vec2(0f, 0f) })
                    }

                    val matIdx = prim.optInt("material", 0).coerceIn(0, outMaterials.lastIndex)
                    val idxAccIdx = prim.optInt("indices", -1)
                    if (idxAccIdx >= 0) {
                        val indices = readIndexAccessor(accessors.getJSONObject(idxAccIdx), bufferViews, bin)
                        var i = 0
                        while (i + 2 < indices.size) {
                            outTriangles.add(
                                Triangle(
                                    baseVertex + indices[i],
                                    baseVertex + indices[i + 1],
                                    baseVertex + indices[i + 2],
                                    matIdx
                                )
                            )
                            i += 3
                        }
                    } else {
                        var i = 0
                        while (i + 2 < positions.size) {
                            outTriangles.add(
                                Triangle(baseVertex + i, baseVertex + i + 1, baseVertex + i + 2, matIdx)
                            )
                            i += 3
                        }
                    }
                }
            }
        }

        return ImportedModel(
            sourceName = sourceName,
            format = formatLabel,
            vertices = outVertices,
            normals = outNormals,
            uvs = outUvs,
            triangles = outTriangles,
            materials = outMaterials
        )
    }

    private fun readVec3Accessor(acc: JSONObject, bufferViews: org.json.JSONArray, bin: ByteArray): List<Vec3> {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return emptyList()
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val stride = bv.optInt("byteStride", 12).takeIf { it > 0 } ?: 12
        val start = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val buf = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        val list = ArrayList<Vec3>(count)
        for (i in 0 until count) {
            val pos = start + i * stride
            if (pos + 12 > bin.size) break
            list.add(Vec3(buf.getFloat(pos), buf.getFloat(pos + 4), buf.getFloat(pos + 8)))
        }
        return list
    }

    private fun readVec2Accessor(acc: JSONObject, bufferViews: org.json.JSONArray, bin: ByteArray): List<Vec2> {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return emptyList()
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val stride = bv.optInt("byteStride", 8).takeIf { it > 0 } ?: 8
        val start = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val buf = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        val list = ArrayList<Vec2>(count)
        for (i in 0 until count) {
            val pos = start + i * stride
            if (pos + 8 > bin.size) break
            list.add(Vec2(buf.getFloat(pos), buf.getFloat(pos + 4)))
        }
        return list
    }

    private fun readIndexAccessor(acc: JSONObject, bufferViews: org.json.JSONArray, bin: ByteArray): List<Int> {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return emptyList()
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val compType = acc.optInt("componentType", 5123)
        val start = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val buf = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        val list = ArrayList<Int>(count)
        for (i in 0 until count) {
            val value = when (compType) {
                5121 -> if (start + i < bin.size) bin[start + i].toInt() and 0xFF else 0
                5123 -> if (start + i * 2 + 2 <= bin.size) buf.getShort(start + i * 2).toInt() and 0xFFFF else 0
                5125 -> if (start + i * 4 + 4 <= bin.size) buf.getInt(start + i * 4) else 0
                else -> 0
            }
            list.add(value)
        }
        return list
    }
}
