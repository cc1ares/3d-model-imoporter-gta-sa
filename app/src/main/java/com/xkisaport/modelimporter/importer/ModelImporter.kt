package com.xkisaport.modelimporter.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.xkisaport.modelimporter.model.ImportedModel

object ModelImporter {
    fun getDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "model"
    }

    fun loadModel(
        context: Context,
        modelUri: Uri,
        mtlUri: Uri? = null,
        textureUris: List<Uri> = emptyList()
    ): ImportedModel {
        val name = getDisplayName(context, modelUri)
        val ext = name.substringAfterLast('.', "").lowercase()

        val textureMap = linkedMapOf<String, Bitmap>()
        for (tUri in textureUris) {
            val tName = getDisplayName(context, tUri)
            context.contentResolver.openInputStream(tUri)?.use { ins ->
                BitmapFactory.decodeStream(ins)?.let { bmp ->
                    textureMap[tName] = bmp
                }
            }
        }

        val modelStream = context.contentResolver.openInputStream(modelUri)
            ?: throw IllegalStateException("Tidak dapat membuka file model: $name")

        modelStream.use { ins ->
            return when (ext) {
                "obj" -> {
                    val mtlStream = mtlUri?.let { context.contentResolver.openInputStream(it) }
                    mtlStream.use { m ->
                        ObjParser.parse(ins, name, textureMap, m)
                    }
                }
                "glb" -> GlbGltfParser.parseGlb(ins, name)
                "gltf" -> GlbGltfParser.parseGltf(ins, name)
                "stl" -> StlParser.parse(ins, name, textureMap)
                "ply" -> PlyParser.parse(ins, name, textureMap)
                else -> throw IllegalArgumentException(
                    "Format .$ext belum didukung. Gunakan .obj, .glb, .gltf, .stl, atau .ply."
                )
            }
        }
    }
}
