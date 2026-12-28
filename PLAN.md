# PLAN — NovaFiles AI v1.1.0 (Option B — Comprehensive Upgrade)
1. Fix 3 screenshot bugs: Home "Deep Clean" button contrast, Video/Audio/PDF LTR direction, RTL date isolation + Home thumbnails + balanced 4×2 grid + bottom padding.
2. Add 7 languages (`SYSTEM`, `AR`, `EN`, `FR`, `ES`, `DE`, `TR`) via `i18n/AppStrings.kt`.
3. Add 7 themes (`GLASS_DARK`, `OLED`, `LIGHT`, `DYNAMIC` Material You, `OCEAN`, `CYBER`, `FOREST`).
4. Upgrade `VideoPlayerScreen`: auto-hide (4s), left brightness / right volume swipe HUD, screen lock, aspect ratio (Fit/Fill/Zoom), manual `.srt` picker, gradient scrims.
5. Add **Favorites** (persisted in DataStore + star toggle + 8th Home card).
6. Add **Smart Folder Organizer** (`SmartOrganizer.kt` + preview dialog).
7. Add **Cleaner Pro** scans: WhatsApp/Telegram leftovers, Old Screenshots, APK installers.
8. Bump `versionCode = 2`, `versionName = "1.1.0"`, add unit tests, push to GitHub, verify CI green, download APK.

Allow-list:
- `PLAN.md`, `app/build.gradle.kts`
- `i18n/AppStrings.kt` (new)
- `data/{FileModels,SettingsStore,CleanerEngine,SmartOrganizer}.kt`
- `ui/theme/{Color,Theme}.kt`
- `ui/components/{CommonComponents,FileItemRow,SmartOrganizeDialog}.kt`
- `ui/screens/{HomeScreen,FilesScreen,CleanerScreen,AiSettingsScreen}.kt`
- `ui/viewers/{VideoPlayerScreen,AudioPlayerSheet,PdfViewerScreen}.kt`
- `MainActivity.kt`
- `app/src/test/java/com/novafiles/ai/V110FeaturesTest.kt` (new)
