NUTA ANDROID RESTYLE: how to apply
1. Unzip this over your project folder so the paths match: celia/app/..., celia/sharedUi/...
   Replace files when asked.
2. DELETE the old icon files: from the celia folder run  powershell -ExecutionPolicy Bypass -File delete-old.ps1  (Mac/Linux: sh delete-old.sh). Leaving mipmap-anydpi/ic_*glass*.xml or ic_neon*.xml in place breaks the build.
3. Build in Android Studio (Sync Gradle, then Build > Rebuild). Not compiled by me: if Studio shows
   red errors, send me the exact messages.
