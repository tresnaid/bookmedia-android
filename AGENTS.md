# Project Instructions

## Android Companion App Releases & In-App Updates
Whenever you make any code change to this Android app (`/home/tresnaid/project/bookmedia-android`), **always** perform these release steps automatically without needing to be asked, so the user can update directly from inside the app:
1. Bump `versionCode` (+1) and `versionName` in `/home/tresnaid/project/bookmedia-android/app/build.gradle.kts`.
2. Update `version_code`, `version_name`, and `changelog` to match in both:
   - `/home/tresnaid/project/archie/src/bookmedia/web/version.json`
   - `APP_VERSION_INFO` in `/home/tresnaid/project/archie/src/bookmedia/dashboard.py`
3. Run `/home/tresnaid/project/bookmedia-android/build_apk.sh` to build the signed release APK and copy it to the server's distribution paths (`/media/0/archie.apk`, etc.).
