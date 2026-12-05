NUTA - BitChord mod (name + dark navy/lime design)
==================================================

WHAT CHANGED (50 files)
- App name "BitChord" -> "Nuta" everywhere the user sees it:
  all app strings.xml (30 locales), all sharedUi composeResources strings (20 locales),
  share cards, Replay screens, lyrics-share videos folder, Downloads folder, dev build name.
- New theme (app/src/main/java/com/music/bitchord/ui/theme/Theme.kt):
  Dark  = deep navy background (#151824), lime accent (#A8E63A), like your brand card.
  Light = near-white with a green hint, darker lime accent (#5E8C00) so it stays readable.
- Launcher icon: lime gradient rounded square + navy sound-wave bars, like your brand card
  (drawable/ic_launcher_background.xml, ic_launcher_foreground.xml).

NOT CHANGED ON PURPOSE
- Package id stays com.music.bitchord, so installing Nuta REPLACES the original BitChord
  (uninstall BitChord first; Android will refuse otherwise because of the different signature).
- Internal log tags / API user-agents still say BitChord: invisible, and changing them can break
  addon verification and lyrics providers.
- The player screen still adapts its colors to the album art (that's how BitChord works);
  the navy/lime theme drives everything else.

HOW TO APPLY
Copy the folders in this zip over your BitChord clone, replacing existing files.
(If you applied the previous cream/terracotta Nuta zip, replace with these - same paths.)

HOW TO BUILD THE APK (needs Android Studio / JDK 17 + Android SDK)
1. Open the project in Android Studio, let Gradle sync.
2. Build > Build APK(s), or in a terminal:  ./gradlew assembleProdDebug
3. APK lands in app/build/outputs/apk/prod/debug/  (arm64-v8a is the one for most phones).
   prodDebug is signed with the debug key, so it installs directly.
4. Uninstall the original BitChord, then install your Nuta APK.

License: BitChord is GPLv3 - if you share the app, keep your source open too.
