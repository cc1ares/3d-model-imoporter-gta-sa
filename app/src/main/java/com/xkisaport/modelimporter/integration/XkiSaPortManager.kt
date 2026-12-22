package com.xkisaport.modelimporter.integration

import android.content.Context
import android.os.Build
import android.os.Environment
import com.xkisaport.modelimporter.converter.DffWriter
import com.xkisaport.modelimporter.converter.TxdWriter
import com.xkisaport.modelimporter.model.ConversionOptions
import com.xkisaport.modelimporter.model.ConversionResult
import com.xkisaport.modelimporter.model.ImportedModel
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class XkiSaPortStatus(
    val hasStoragePermission: Boolean,
    val rootExists: Boolean,
    val modloaderExists: Boolean,
    val rootPath: String,
    val modloaderPath: String,
    val installedMods: List<String>
)

object XkiSaPortManager {
    private fun rootDir(): File = File(Environment.getExternalStorageDirectory(), "XkiSaPort")
    private fun modloaderDir(): File = File(rootDir(), "modloader")

    fun hasAllFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun getStatus(): XkiSaPortStatus {
        val root = rootDir()
        val ml = modloaderDir()
        val hasPerm = hasAllFilesPermission()
        val mods = if (hasPerm && ml.exists() && ml.isDirectory) {
            ml.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted().orEmpty()
        } else emptyList()

        return XkiSaPortStatus(
            hasStoragePermission = hasPerm,
            rootExists = hasPerm && root.exists(),
            modloaderExists = hasPerm && ml.exists(),
            rootPath = root.absolutePath,
            modloaderPath = ml.absolutePath,
            installedMods = mods
        )
    }

    fun convertAndInstall(
        context: Context,
        model: ImportedModel,
        options: ConversionOptions
    ): ConversionResult {
        val safeTarget = options.targetName
            .trim()
            .ifBlank { "custom_char" }
            .replace(Regex("[^a-zA-Z0-9_]"), "_")
        val safeFolder = options.modFolderName
            .trim()
            .ifBlank { "${options.roleType.folderHint}_$safeTarget" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

        val dffBytes = DffWriter.write(model, options)
        val txdBytes = TxdWriter.write(model, options.maxTextureSize)

        val exportDir = File(context.cacheDir, "exports/$safeFolder").apply {
            deleteRecursively()
            mkdirs()
        }
        val dffFile = File(exportDir, "$safeTarget.dff").apply { writeBytes(dffBytes) }
        val txdFile = File(exportDir, "$safeTarget.txd").apply { writeBytes(txdBytes) }
        val infoFile = File(exportDir, "README_XKISAPORT.txt").apply {
            writeText(
                buildString {
                    appendLine("Mod dibuat oleh XkiSaPort 3D Model Importer")
                    appendLine("Target Role : ${options.roleType.label}")
                    appendLine("Target File : $safeTarget.dff & $safeTarget.txd")
                    appendLine("Format Asal : ${model.format} (${model.sourceName})")
                    appendLine("Vertices    : ${model.vertexCount}")
                    appendLine("Triangles   : ${model.triangleCount}")
                    appendLine("Textures    : ${model.textureCount}")
                    appendLine()
                    appendLine("Cara pasang manual jika diperlukan:")
                    appendLine("Salin folder '$safeFolder' ke /sdcard/XkiSaPort/modloader/")
                    appendLine()
                    appendLine("Catatan Rigging Karakter:")
                    appendLine("File .dff/.txd yang diekspor adalah mesh RenderWare 3.6 PC 1.0 (0x1803FFFF).")
                    appendLine("Untuk animasi tulang penuh MC/NPC (SkinPLG/HAnimPLG), rig mesh ke skeleton GTA:SA di Blender + DragonFF.")
                }
            )
        }

        val zipFile = File(context.cacheDir, "exports/${safeFolder}_XkiSaPort.zip")
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            listOf(dffFile, txdFile, infoFile).forEach { file ->
                zos.putNextEntry(ZipEntry("$safeFolder/${file.name}"))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }

        var installedPath: String? = null
        var statusMsg: String

        if (options.installToXkiSaPort && hasAllFilesPermission()) {
            val destFolder = File(modloaderDir(), safeFolder)
            destFolder.mkdirs()
            dffFile.copyTo(File(destFolder, dffFile.name), overwrite = true)
            txdFile.copyTo(File(destFolder, txdFile.name), overwrite = true)
            infoFile.copyTo(File(destFolder, infoFile.name), overwrite = true)
            installedPath = destFolder.absolutePath
            statusMsg = "Berhasil dikonversi & dipasang langsung ke $installedPath"
        } else {
            statusMsg = if (options.installToXkiSaPort) {
                "Berhasil dikonversi ke ZIP. Aktifkan izin All Files Access agar langsung terpasang ke /sdcard/XkiSaPort/modloader/."
            } else {
                "Berhasil dikonversi ke format RW 3.6 PC 1.0 (.dff + .txd + .zip)."
            }
        }

        return ConversionResult(
            success = true,
            dffPath = dffFile.absolutePath,
            txdPath = txdFile.absolutePath,
            modFolderPath = installedPath,
            zipPath = zipFile.absolutePath,
            vertexCount = model.vertexCount,
            triangleCount = model.triangleCount,
            textureCount = model.textureCount,
            message = statusMsg
        )
    }
}
