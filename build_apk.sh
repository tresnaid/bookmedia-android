#!/usr/bin/env bash
set -euo pipefail

if [ -d "/home/tresnaid/.tools/jdk-21" ]; then
    export JAVA_HOME="/home/tresnaid/.tools/jdk-21"
elif [ -d "/usr/lib/jvm/java-21-openjdk-amd64" ]; then
    export JAVA_HOME="/usr/lib/jvm/java-21-openjdk-amd64"
fi
export PATH="$JAVA_HOME/bin:$PATH"

if [ -d "/home/tresnaid/.tools/android-sdk" ]; then
    export ANDROID_HOME="/home/tresnaid/.tools/android-sdk"
else
    export ANDROID_HOME="/opt/android-sdk"
fi
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

if [ -d "/home/tresnaid/.tools/gradle/bin" ]; then
    export PATH="/home/tresnaid/.tools/gradle/bin:$PATH"
elif [ -d "/opt/gradle/bin" ]; then
    export PATH="/opt/gradle/bin:$PATH"
fi

cd /home/tresnaid/project/bookmedia-android

if [ ! -f "keystore/archie.keystore" ] || [ ! -f "keystore.properties" ]; then
    if [ -z "${ARCHIE_KEYSTORE_PASSWORD:-}" ]; then
        echo "ERROR: Missing keystore/archie.keystore or keystore.properties (and ARCHIE_KEYSTORE_PASSWORD is unset)." >&2
        exit 1
    fi
fi

if [ -x "./gradlew" ]; then
    GRADLE_CMD="./gradlew"
else
    GRADLE_CMD="gradle"
fi

echo "Building Release APK..."
"$GRADLE_CMD" assembleRelease --no-daemon

APK_OUT="app/build/outputs/apk/release/app-release.apk"
if [ ! -f "$APK_OUT" ]; then
    echo "ERROR: Expected APK not found at $APK_OUT" >&2
    exit 1
fi

echo "Copying APK to distribution locations..."
cp "$APK_OUT" /home/tresnaid/project/bookmedia-gallery.apk
mkdir -p /home/tresnaid/project/bookmedia/src/bookmedia/web
cp "$APK_OUT" /home/tresnaid/project/bookmedia/src/bookmedia/web/archie.apk
mkdir -p /home/tresnaid/project/bookmedia/data/media/0
cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/0/archie.apk
mkdir -p /home/tresnaid/project/bookmedia/data/media/apk
cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/apk/archie.apk
cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/apk/bookmedia-gallery.apk
if [ -d /home/tresnaid/project/apk_serve ] && [ -w /home/tresnaid/project/apk_serve ]; then
    cp "$APK_OUT" /home/tresnaid/project/apk_serve/bookmedia-gallery.apk
else
    echo "Note: Skipping /home/tresnaid/project/apk_serve (not writable)." >&2
fi

echo "=== Build finished! ==="
