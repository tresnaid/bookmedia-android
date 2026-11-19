#!/usr/bin/env bash
set -e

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
mkdir -p keystore
if [ ! -f "keystore/archie.keystore" ]; then
    echo "Generating permanent signing keystore..."
    keytool -genkey -v -keystore keystore/archie.keystore \
        -alias archie -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass archieapp -keypass archieapp \
        -dname "CN=archie, OU=bookmedia, O=bookmedia, L=City, ST=State, C=US"
fi

echo "Building APK..."
gradle assembleDebug --no-daemon

APK_OUT="app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK_OUT" ]; then
    echo "Copying APK to distribution locations..."
    cp "$APK_OUT" /home/tresnaid/project/bookmedia-gallery.apk 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/src/bookmedia/web/archie.apk 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/src/bookmedia/web/bookmedia-gallery.apk 2>/dev/null || true
    mkdir -p /home/tresnaid/project/bookmedia/data/media/0 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/0/archie.apk 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/0/archie-v0327.apk 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/0/archie-v0328.apk 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/0/bookmedia-gallery.apk 2>/dev/null || true
    mkdir -p /home/tresnaid/project/bookmedia/data/media/apk 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/apk/archie.apk 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/bookmedia/data/media/apk/bookmedia-gallery.apk 2>/dev/null || true
    mkdir -p /home/tresnaid/project/apk_serve 2>/dev/null || true
    cp "$APK_OUT" /home/tresnaid/project/apk_serve/bookmedia-gallery.apk 2>/dev/null || true
fi

echo "=== Build finished! ==="
