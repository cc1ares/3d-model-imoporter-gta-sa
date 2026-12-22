# XkiSaPort 3D Model Importer (Android APK)

Aplikasi Android berbasis **Kotlin + Jetpack Compose** untuk mengimpor model 3D karakter (MC maupun NPC) dari luar, mengonversinya ke format **GTA: San Andreas PC 1.0 RenderWare 3.6 (`0x1803FFFF`)** (`.dff` + `.txd`), dan langsung memasangnya ke folder **`/sdcard/XkiSaPort/modloader/`**.

## Fitur Utama
- **Impor Multi-Format 3D**:
  - `.OBJ` (dukungan `.MTL` + tekstur PNG/JPG)
  - `.GLB` / `.glTF` (ekstraksi tekstur baseColor tertanam otomatis)
  - `.STL` (binary & ASCII)
  - `.PLY` (ASCII)
- **Konverter RenderWare 3.6 PC 1.0 (Khusus XkiSaPort)**:
  - Menghasilkan **`.dff`** (`Clump` -> `FrameList` -> `GeometryList` -> `MaterialList` -> `BinMeshPLG` -> `Atomic`)
  - Menghasilkan **`.txd`** (`TexDictionary` D3D9 `A8R8G8B8`, otomatis resize power-of-two)
  - Opsi konversi koordinat **Y-Up → Z-Up**, **Flip UV V**, dan **Skala Model**
- **Integrasi Langsung ke XkiSaPort**:
  - Deteksi `/sdcard/XkiSaPort/` & `/sdcard/XkiSaPort/modloader/`
  - Izin **All Files Access** (Android 11+)
  - Preset cepat karakter **MC** (`player`) dan **NPC** (`fam1`, `fam2`, `ballas1`, `lapd1`, `male01`, `hfyst`, dll.)
  - Backup & bagikan otomatis sebagai `.ZIP`
- **Katalog Situs Karakter 3D Gratis (MC & NPC)**:
  - Mixamo, Sketchfab Free Characters, Quaternius (CC0), OpenGameArt.org, Poly Pizza, RigModels, Free3D, dan CGTrader Free.

## Cara Build APK Otomatis via GitHub Actions
1. Ekstrak seluruh isi file ZIP ini.
2. Buat repositori baru di **GitHub**.
3. Upload semua file & folder (termasuk `.github/workflows/build-apk.yml`) ke branch `main`.
4. Buka tab **Actions** di repositori GitHub kamu → workflow **Build XkiSaPort 3D Model Importer APK** akan berjalan otomatis.
5. Setelah selesai (centang hijau), klik workflow tersebut lalu unduh file **`XkiSaPort-ModelImporter-Debug-APK`** di bagian **Artifacts**.
6. Ekstrak dan install `app-debug.apk` di HP Android 8.0+ (ARM64).

## Catatan Penting Rigging Karakter GTA: SA
- XkiSaPort menggunakan data **GTA: SA PC 1.0** di `/sdcard/XkiSaPort/`.
- Konverter di APK ini menghasilkan **mesh statis `.dff` + `.txd` RenderWare 3.6 PC 1.0** yang valid untuk ModLoader.
- Untuk karakter MC/NPC dengan **animasi tulang penuh** (berjalan, berlari, menembak), mesh tetap perlu di-rig ke skeleton GTA:SA (`HAnimPLG`/`SkinPLG`) menggunakan **Blender + DragonFF** di PC/Termux sebelum dipakai sebagai pengganti ped animasi.
