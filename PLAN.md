# PLAN — NovaFiles AI v1.3.0 (Smart Media Organizer + Zero-Dup Atomic Moves + Progress Lock)
1. **Fix Move/Paste/Copy/Rename bugs (`FileRepository.kt`):**
   - Reject moving a folder into itself/subfolder.
   - Skip duplicate copies when destination already has identical size + multi-point SHA-256.
   - Atomic `moveTo` / `rename`: keep sidecar subtitles (`.srt`, `.ar.srt`, `.en.srt`, `.fr.srt`, `.vtt`, `.ass`) paired with their video automatically! Never leave orphaned sources or silently copy multi-GB files if `renameTo` fails.
   - Add `renameAndMove(srcPath, destDirPath, newFileName)` + `findSidecarSubtitles(videoFile)` + `removeEmptyDirs(rootDir)`.
2. **Smart Media & Subtitle Engine (`data/MediaMetaUtils.kt`):**
   - Pure-Kotlin MP4 `mvhd` duration parser (zero FFmpeg dependency, instant).
   - Pure-Kotlin `.srt` cue end-timestamp parser.
   - Automatic video↔SRT matching by exact base name first, then duration (±25s, unique closest match).
   - Multi-point SHA-256 duplicate detector (5 × 64 KB chunks + exact byte size).
3. **Intelligent Library Organizer (`data/SmartOrganizer.kt` + `ui/components/SmartOrganizeDialog.kt`):**
   - Two tabs/modes inside the Organizer dialog:
     - **Quick By Type** (NEVER separates `.srt` from its video! Video + sidecars stay together inside `Videos/`, and skips empty/already-organized folders).
     - **AI Smart Library (Series + SRT + Dedup + Empty Dirs)**: scans recursively, finds exact duplicates, pairs unmatched `.srt` ↔ `.mp4` by duration, asks Free AI (with smart offline heuristic fallback!) for clean folder/file names (keeping `.ar.srt` paired), shows a full preview checklist, and executes atomically with live progress!
4. **Global Single-Flight Busy Overlay (`MainActivity.kt`):**
   - Blocks double-taps during Paste / Move / Organize / Delete / Rename with a clear progress dialog so operations NEVER re-trigger and create `(1)/(2)/(3)` copies!
5. **Auto-detect `.ar.srt`, `.en.srt`, `.fr.srt`, `.srt` in `VideoPlayerScreen.kt`.**
6. Bump `versionCode = 4`, `versionName = "1.3.0"`, add JVM unit tests (`V130OrganizerTest.kt`), push to GitHub, verify CI green (signed with permanent keystore!), download APK to `/sdcard/Download/`.

Allow-list:
- `PLAN.md`, `app/build.gradle.kts`
- `data/{FileRepository,MediaMetaUtils,SmartOrganizer}.kt`
- `ai/AiPrompts.kt`
- `ui/components/SmartOrganizeDialog.kt`
- `ui/viewers/VideoPlayerScreen.kt`
- `MainActivity.kt`
- `app/src/test/java/com/novafiles/ai/V130OrganizerTest.kt`
