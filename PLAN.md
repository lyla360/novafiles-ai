# PLAN — NovaFiles AI v1.0.0
1. Goal & Platform: Android-only native app (Kotlin + Jetpack Compose + Material 3 + Media3 + PdfRenderer + ML Kit OCR + Free Hybrid AI), built via GitHub Actions APK (`lyla360/novafiles-ai`).
2. Allow-list of files:
   - Root: `PLAN.md`, `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`, `.github/workflows/build-apk.yml`
   - App config: `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/file_paths.xml`, `app/src/main/res/values/{strings,themes}.xml`, `app/src/main/res/drawable/ic_launcher_{foreground,background}.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`
   - Core/Data: `data/{FileModels,FileRepository,TrashManager,ArchiveManager,CleanerEngine,SettingsStore,SecureKeyStore}.kt`
   - AI/OCR: `ai/{AiModels,AiClient,AiPrompts,OcrEngine}.kt`
   - UI Theme & Components: `ui/theme/{Color,Theme}.kt`, `ui/components/{CommonComponents,FileItemRow,AiChatSheet,AiRenameDialog,MediaQueues}.kt`
   - Screens: `ui/screens/{HomeScreen,FilesScreen,CleanerScreen,AiSettingsScreen,PermissionScreen}.kt`
   - Viewers: `ui/viewers/{ImageViewerScreen,VideoPlayerScreen,PdfViewerScreen,TextViewerScreen,AudioPlayerSheet}.kt`
   - Entry: `MainActivity.kt`, `NovaFilesApp.kt`, `app/src/main/res/drawable/...`
   - Tests: `app/src/test/java/com/novafiles/ai/{AiParsingTest,FileUtilsTest}.kt`
3. Tasks:
   - [ ] Scaffold Gradle + GitHub Actions CI + Manifest/Resources
   - [ ] Implement Data/File/Trash/ZIP/Cleaner engines
   - [ ] Implement Free Hybrid AI (Pollinations/OpenRouter/Groq/Gemini/OpenCode) + ML Kit OCR
   - [ ] Implement Theme + Home/Files/Cleaner/AI Settings/Permission screens
   - [ ] Implement Image/Video/PDF/Text/Audio viewers
   - [ ] Add JVM unit tests, push to GitHub, verify CI green, download APK to `/sdcard/Download/`
4. Verification: GitHub Actions `testReleaseUnitTest` + `assembleRelease` green & APK saved.
