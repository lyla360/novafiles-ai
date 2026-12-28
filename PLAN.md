# PLAN — NovaFiles AI v1.4.0 (Linked Videos/SRT Pairing + Full Subtitle Customizer)
1. **Linked `Videos/` + `SRT/` support:**
   - `MediaMetaUtils.kt`: search sidecars in same dir AND sibling `../SRT/`, `../srt/`, `../Subtitles/`, `../subtitles/`; add `shiftSrtTimestamps(text, offsetMs)` (pure JVM helper).
   - `FileRepository.kt`: keep linked `../SRT/` subtitles paired on `rename` and `moveTo`.
   - `SmartOrganizer.kt`: support `useLinkedFolders: Boolean` (`Videos/` + `SRT/` vs Flat) + do not flatten already-clean `Videos/` + `SRT/` pairs when linked mode is on.
2. **Subtitle Appearance & Sync Customization:**
   - `SettingsStore.kt`: persist `subEnabled`, `subSizeSp` (12–34), `subColorHex`, `subBgStyle` (`OUTLINE`, `SEMI_DARK`, `SOLID_BLACK`, `SHADOW`, `NONE`), `subBottomFraction` (0.02–0.30), `subBold`, `subOffsetMs` (-5000..5000).
   - `VideoPlayerScreen.kt`: apply `CaptionStyleCompat`, fixed text size, bottom padding fraction, bold typeface, subtitle toggle, multi-track picker (`.ar.srt` / `.en.srt` / `.srt`), live sync offset (`±0.25s`) via cached shifted SRT, and clean in-player **Subtitle Settings BottomSheet (`🅰️`)**.
   - `SmartOrganizeDialog.kt`: add clean toggle for `Videos/ + SRT/` linked layout vs Flat.
3. Bump `versionCode = 5`, `versionName = "1.4.0"`, add unit tests (`V140SubtitlesTest.kt`), push, verify signed CI green, download APK.

Allow-list:
- `PLAN.md`, `app/build.gradle.kts`
- `data/{MediaMetaUtils,FileRepository,SettingsStore,SmartOrganizer}.kt`
- `ui/components/SmartOrganizeDialog.kt`
- `ui/viewers/{VideoPlayerScreen,SubtitleSettingsSheet}.kt`
- `MainActivity.kt`
- `app/src/test/java/com/novafiles/ai/V140SubtitlesTest.kt`
