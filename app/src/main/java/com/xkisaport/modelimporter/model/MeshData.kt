package com.xkisaport.modelimporter.model

import android.graphics.Bitmap

data class Vec3(val x: Float, val y: Float, val z: Float)
data class Vec2(val u: Float, val v: Float)

data class MaterialDef(
    val name: String,
    val diffuseR: Int = 255,
    val diffuseG: Int = 255,
    val diffuseB: Int = 255,
    val diffuseA: Int = 255,
    val textureName: String? = null,
    val textureBitmap: Bitmap? = null
)

data class Triangle(
    val v0: Int,
    val v1: Int,
    val v2: Int,
    val materialIndex: Int = 0
)

data class ImportedModel(
    val sourceName: String,
    val format: String,
    val vertices: List<Vec3>,
    val normals: List<Vec3>,
    val uvs: List<Vec2>,
    val triangles: List<Triangle>,
    val materials: List<MaterialDef>
) {
    val vertexCount: Int get() = vertices.size
    val triangleCount: Int get() = triangles.size
    val textureCount: Int get() = materials.count { it.textureBitmap != null }
}

data class ConversionOptions(
    val targetName: String,
    val modFolderName: String,
    val roleType: CharacterRole,
    val scale: Float = 1.0f,
    val yUpToZUp: Boolean = true,
    val flipV: Boolean = true,
    val maxTextureSize: Int = 512,
    val installToXkiSaPort: Boolean = true
)

enum class CharacterRole(val label: String, val folderHint: String) {
    MC("MC (Player / CJ / Skin)", "mc_skin"),
    NPC("NPC (Ped / Warga)", "npc_ped")
}

data class ConversionResult(
    val success: Boolean,
    val dffPath: String? = null,
    val txdPath: String? = null,
    val modFolderPath: String? = null,
    val zipPath: String? = null,
    val vertexCount: Int = 0,
    val triangleCount: Int = 0,
    val textureCount: Int = 0,
    val message: String = ""
)
