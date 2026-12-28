# PLAN — NovaFiles AI v1.2.0
1. Set up dedicated permanent 4096-bit RSA PKCS12 release keystore (`novafiles-release.jks`) in GitHub Secrets + local backup (`~/.novafiles-keystore/`), remove temp workflow/artifact/secret.
2. Add dedicated **Settings Hub (`SettingsScreen.kt`)** accessible via visible `⚙️` button on Home, Cleaner & AI headers:
   - Language selector **at the top** (`FlowRow`, all 7 languages immediately visible).
   - 7 visual theme swatch cards (+ Material You) & default List/Grid mode.
   - AI Center shortcut, Files & Storage tools (hidden files, Trash, Empty Trash, Clear Cache, Android Storage Settings).
   - Reader defaults (video auto-resume, PDF night mode, text font size slider).
   - About & GitHub Releases update checker.
3. Full `UiStrings` localization across all dialogs, AI sheets, viewers & PermissionScreen.
4. Bump `versionCode = 3`, `versionName = "1.2.0"`, update tests, push, verify signed release APK, download to `/sdcard/Download/`.

Allow-list:
- `PLAN.md`, `app/build.gradle.kts`, `.github/workflows/build-apk.yml`
- `data/SettingsStore.kt`, `i18n/AppStrings.kt`, `ai/AiPrompts.kt`
- `ui/screens/{SettingsScreen,HomeScreen,CleanerScreen,AiSettingsScreen,PermissionScreen}.kt`
- `ui/components/{CommonComponents,AiChatSheet,AiRenameDialog}.kt`
- `ui/viewers/{ImageViewerScreen,PdfViewerScreen,TextViewerScreen,VideoPlayerScreen}.kt`
- `MainActivity.kt`, `app/src/test/java/com/novafiles/ai/V110FeaturesTest.kt`
