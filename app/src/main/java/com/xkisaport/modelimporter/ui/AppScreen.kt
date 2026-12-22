package com.xkisaport.modelimporter.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.xkisaport.modelimporter.importer.ModelImporter
import com.xkisaport.modelimporter.integration.XkiSaPortManager
import com.xkisaport.modelimporter.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var modelUri by remember { mutableStateOf<Uri?>(null) }
    var mtlUri by remember { mutableStateOf<Uri?>(null) }
    var textureUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var loadedModel by remember { mutableStateOf<ImportedModel?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var conversionResult by remember { mutableStateOf<ConversionResult?>(null) }

    var roleType by remember { mutableStateOf(CharacterRole.MC) }
    var targetName by remember { mutableStateOf("player") }
    var modFolderName by remember { mutableStateOf("mc_custom_skin") }
    var scaleText by remember { mutableStateOf("1.0") }
    var yUpToZUp by remember { mutableStateOf(true) }
    var flipV by remember { mutableStateOf(true) }
    var installDirectly by remember { mutableStateOf(true) }
    var statusState by remember { mutableStateOf(XkiSaPortManager.getStatus()) }

    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            modelUri = uri
            conversionResult = null
            errorMsg = null
            scope.launch {
                isBusy = true
                runCatching {
                    withContext(Dispatchers.IO) {
                        ModelImporter.loadModel(context, uri, mtlUri, textureUris)
                    }
                }.onSuccess { loadedModel = it }
                 .onFailure { errorMsg = it.message ?: "Gagal membaca model 3D." }
                isBusy = false
            }
        }
    }

    val mtlPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            mtlUri = uri
            val m = modelUri
            if (m != null) {
                scope.launch {
                    isBusy = true
                    runCatching {
                        withContext(Dispatchers.IO) {
                            ModelImporter.loadModel(context, m, uri, textureUris)
                        }
                    }.onSuccess { loadedModel = it }
                     .onFailure { errorMsg = it.message }
                    isBusy = false
                }
            }
        }
    }

    val texPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            textureUris = uris
            val m = modelUri
            if (m != null) {
                scope.launch {
                    isBusy = true
                    runCatching {
                        withContext(Dispatchers.IO) {
                            ModelImporter.loadModel(context, m, mtlUri, uris)
                        }
                    }.onSuccess { loadedModel = it }
                     .onFailure { errorMsg = it.message }
                    isBusy = false
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("XkiSaPort 3D Importer", fontWeight = FontWeight.Bold)
                        Text(
                            "Konverter Karakter MC/NPC → GTA:SA PC 1.0 (.dff/.txd)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.FileUpload, contentDescription = null) },
                    label = { Text("Import") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Public, contentDescription = null) },
                    label = { Text("Karakter Gratis") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        statusState = XkiSaPortManager.getStatus()
                        selectedTab = 2
                    },
                    icon = { Icon(Icons.Default.FolderSpecial, contentDescription = null) },
                    label = { Text("XkiSaPort") }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> ImportTab(
                    loadedModel = loadedModel,
                    mtlUri = mtlUri,
                    textureCountPicked = textureUris.size,
                    isBusy = isBusy,
                    errorMsg = errorMsg,
                    result = conversionResult,
                    roleType = roleType,
                    targetName = targetName,
                    modFolderName = modFolderName,
                    scaleText = scaleText,
                    yUpToZUp = yUpToZUp,
                    flipV = flipV,
                    installDirectly = installDirectly,
                    onPickModel = { modelPicker.launch(arrayOf("*/*")) },
                    onPickMtl = { mtlPicker.launch(arrayOf("*/*")) },
                    onPickTextures = { texPicker.launch(arrayOf("image/*")) },
                    onRoleChange = {
                        roleType = it
                        targetName = if (it == CharacterRole.MC) "player" else "fam1"
                        modFolderName = if (it == CharacterRole.MC) "mc_custom_skin" else "npc_fam1_custom"
                    },
                    onTargetNameChange = { targetName = it },
                    onModFolderChange = { modFolderName = it },
                    onScaleChange = { scaleText = it },
                    onToggleZUp = { yUpToZUp = it },
                    onToggleFlipV = { flipV = it },
                    onToggleInstall = { installDirectly = it },
                    onConvert = {
                        val m = loadedModel ?: return@ImportTab
                        scope.launch {
                            isBusy = true
                            errorMsg = null
                            conversionResult = null
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    XkiSaPortManager.convertAndInstall(
                                        context = context,
                                        model = m,
                                        options = ConversionOptions(
                                            targetName = targetName,
                                            modFolderName = modFolderName,
                                            roleType = roleType,
                                            scale = scaleText.toFloatOrNull()?.coerceIn(0.01f, 100f) ?: 1.0f,
                                            yUpToZUp = yUpToZUp,
                                            flipV = flipV,
                                            installToXkiSaPort = installDirectly
                                        )
                                    )
                                }
                            }.onSuccess {
                                conversionResult = it
                                statusState = XkiSaPortManager.getStatus()
                            }.onFailure {
                                errorMsg = it.message ?: "Gagal mengonversi model."
                            }
                            isBusy = false
                        }
                    },
                    onShareZip = { zipPath ->
                        val file = File(zipPath)
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Bagikan Paket Mod XkiSaPort"))
                    }
                )
                1 -> FreeCharactersTab(
                    onOpenUrl = { url ->
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                )
                2 -> XkiSaPortStatusTab(
                    status = statusState,
                    onRequestPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    },
                    onRefresh = { statusState = XkiSaPortManager.getStatus() },
                    onSelectPreset = { preset ->
                        roleType = preset.role
                        targetName = preset.modelName
                        modFolderName = "${preset.role.folderHint}_${preset.modelName}"
                        selectedTab = 0
                    }
                )
            }
        }
    }
}

@Composable
private fun ImportTab(
    loadedModel: ImportedModel?,
    mtlUri: Uri?,
    textureCountPicked: Int,
    isBusy: Boolean,
    errorMsg: String?,
    result: ConversionResult?,
    roleType: CharacterRole,
    targetName: String,
    modFolderName: String,
    scaleText: String,
    yUpToZUp: Boolean,
    flipV: Boolean,
    installDirectly: Boolean,
    onPickModel: () -> Unit,
    onPickMtl: () -> Unit,
    onPickTextures: () -> Unit,
    onRoleChange: (CharacterRole) -> Unit,
    onTargetNameChange: (String) -> Unit,
    onModFolderChange: (String) -> Unit,
    onScaleChange: (String) -> Unit,
    onToggleZUp: (Boolean) -> Unit,
    onToggleFlipV: (Boolean) -> Unit,
    onToggleInstall: (Boolean) -> Unit,
    onConvert: () -> Unit,
    onShareZip: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Pilih Model 3D Eksternal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Mendukung format: .OBJ (+ .MTL & tekstur), .GLB / .glTF, .STL, .PLY",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onPickModel, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pilih File Model 3D")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onPickMtl, modifier = Modifier.weight(1f)) {
                            Text(if (mtlUri != null) ".MTL Siap" else "+ File .MTL")
                        }
                        OutlinedButton(onClick = onPickTextures, modifier = Modifier.weight(1f)) {
                            Text(if (textureCountPicked > 0) "$textureCountPicked Tekstur" else "+ PNG/JPG")
                        }
                    }
                    loadedModel?.let { m ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${m.sourceName} (${m.format})", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Vertices: ${m.vertexCount} | Triangles: ${m.triangleCount} | Tekstur: ${m.textureCount}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("2. Konfigurasi Target Karakter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CharacterRole.values().forEach { r ->
                            FilterChip(
                                selected = roleType == r,
                                onClick = { onRoleChange(r) },
                                label = { Text(if (r == CharacterRole.MC) "MC (Player)" else "NPC (Ped)") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = targetName,
                        onValueChange = onTargetNameChange,
                        label = { Text("Nama File Target (.dff/.txd)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modFolderName,
                        onValueChange = onModFolderChange,
                        label = { Text("Nama Folder di XkiSaPort/modloader/") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = scaleText,
                        onValueChange = onScaleChange,
                        label = { Text("Skala Model (default 1.0)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Konversi Axis Y-Up → Z-Up (GTA:SA)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = yUpToZUp, onCheckedChange = onToggleZUp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Flip UV V (Standar RenderWare)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = flipV, onCheckedChange = onToggleFlipV)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Langsung pasang ke XkiSaPort", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = installDirectly, onCheckedChange = onToggleInstall)
                    }
                }
            }
        }

        item {
            Button(
                onClick = onConvert,
                enabled = loadedModel != null && !isBusy,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Memproses...")
                } else {
                    Icon(Icons.Default.Transform, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Konversi & Kirim ke XkiSaPort")
                }
            }
        }

        errorMsg?.let { err ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(err, modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        result?.let { res ->
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Konversi Selesai!", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                        Text(res.message, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Statistik: ${res.vertexCount} vertices, ${res.triangleCount} triangles, ${res.textureCount} tekstur.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        res.zipPath?.let { zPath ->
                            OutlinedButton(onClick = { onShareZip(zPath) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Bagikan Backup ZIP")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(12.dp)) {
                Text(
                    "Catatan Teknis: Ekspor .dff/.txd menggunakan RenderWare 3.6 PC 1.0 (0x1803FFFF) yang sesuai dengan XkiSaPort. Untuk karakter MC/NPC dengan animasi tulang penuh, lakukan rigging ke skeleton GTA:SA (SkinPLG/HAnimPLG) lewat Blender + DragonFF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun FreeCharactersTab(onOpenUrl: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Situs Model 3D Karakter Gratis (MC & NPC)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Unduh file .GLB, .glTF, atau .OBJ dari situs di bawah, lalu pilih melalui tab Import.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(CharacterCatalog.freeCharacterSites) { site ->
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(site.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text(site.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Format: ${site.formats}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        site.tags.forEach { tag ->
                            AssistChip(onClick = {}, label = { Text(tag, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Button(onClick = { onOpenUrl(site.url) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Buka Website")
                    }
                }
            }
        }
    }
}

@Composable
private fun XkiSaPortStatusTab(
    status: com.xkisaport.modelimporter.integration.XkiSaPortStatus,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onSelectPreset: (GtaCharacterPreset) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Status Koneksi XkiSaPort", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Izin All Files Access: ${if (status.hasStoragePermission) "AKTIF" else "BELUM AKTIF"}")
                    Text("Folder XkiSaPort: ${if (status.rootExists) "TERDETEKSI" else "BELUM ADA"} (${status.rootPath})", style = MaterialTheme.typography.bodySmall)
                    Text("Folder ModLoader: ${if (status.modloaderExists) "SIAP" else "AKAN DIBUAT OTOMATIS"}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!status.hasStoragePermission) {
                            Button(onClick = onRequestPermission, modifier = Modifier.weight(1f)) {
                                Text("Izinkan Akses File")
                            }
                        }
                        OutlinedButton(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Segarkan")
                        }
                    }
                }
            }
        }

        if (status.installedMods.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Mod Terpasang di ModLoader (${status.installedMods.size})", fontWeight = FontWeight.Bold)
                        status.installedMods.forEach { mod ->
                            Text("• $mod", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Preset Cepat Target Karakter GTA: SA",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Pilih salah satu preset di bawah untuk mengisi nama file MC/NPC otomatis di tab Import.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(CharacterCatalog.gtaPresets) { preset ->
            Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(preset.label, fontWeight = FontWeight.SemiBold)
                        Text(preset.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { onSelectPreset(preset) }) {
                        Text("Pakai")
                    }
                }
            }
        }
    }
}
