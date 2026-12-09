# HiShoot Editor

Aplikasi Android untuk membuat dan mengatur template [HiShoot3i](https://play.google.com/store/apps/details?id=com.pashapuma.hishoot3i) (`.htz`).

## Build lokal (opsional)

Butuh JDK 17 dan Android SDK (platform 34).

```bash
python tools/build_editor.py
./gradlew assembleDebug
# hasil: app/build/outputs/apk/debug/app-debug.apk
```

Persyaratan perangkat: Android 7.0 (API 24) ke atas dengan Android System WebView yang cukup baru. Pembaca ZIP di editor memakai `DecompressionStream`, tersedia di WebView versi modern.

## Catatan

Proyek ini tidak berafiliasi dengan pengembang aplikasi [HiShoot3i](https://play.google.com/store/apps/details?id=com.pashapuma.hishoot3i).
