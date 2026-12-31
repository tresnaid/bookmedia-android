#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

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

cd "$SCRIPT_DIR"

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

ARCHIE_ROOT="${ARCHIE_ROOT:-/home/tresnaid/project/archie}"
echo "Copying APK to Archie distribution locations..."
mkdir -p "$ARCHIE_ROOT/src/archie/web"
cp "$APK_OUT" "$ARCHIE_ROOT/src/archie/web/archie.apk"
mkdir -p "$ARCHIE_ROOT/data/media/0"
cp "$APK_OUT" "$ARCHIE_ROOT/data/media/0/archie.apk"
mkdir -p "$ARCHIE_ROOT/data/media/apk"
cp "$APK_OUT" "$ARCHIE_ROOT/data/media/apk/archie.apk"

# Publish to Hangar storefront so new users and clients always get the latest build.
HANGAR_URL="${HANGAR_URL:-https://hangar.tresnaid.space}"
HANGAR_APP_ID="${HANGAR_APP_ID:-9e14a07265c54223}"
if [ "${SKIP_HANGAR:-0}" != "1" ]; then
    echo "Publishing APK to Hangar (${HANGAR_URL}/api/apps/${HANGAR_APP_ID})..."
    AUTH_ARGS=()
    TOKEN="${HANGAR_API_TOKEN:-}"
    if [ -z "$TOKEN" ]; then
        for tf in "${HANGAR_API_TOKEN_FILE:-}" "/mnt/c/Users/gtdwi/.hangar/admin-token.txt" "$HOME/.hangar/admin-token.txt"; do
            if [ -n "$tf" ] && [ -r "$tf" ]; then
                TOKEN="$(tr -d '\r\n' < "$tf")"
                break
            fi
        done
    fi
    if [ -n "$TOKEN" ]; then
        AUTH_ARGS=(-H "Authorization: Bearer ${TOKEN}")
    fi
    if curl -fsS --max-time 120 -X PUT "${HANGAR_URL%/}/api/apps/${HANGAR_APP_ID}" \
        "${AUTH_ARGS[@]}" \
        -F "source_type=upload" \
        -F "name=archie" \
        -F "collection=own" \
        -F "kind=app" \
        -F "category=Media" \
        -F "platform=phone" \
        -F "apk_file=@${APK_OUT};filename=archie.apk"; then
        echo ""
        echo "Hangar updated successfully."
    else
        echo "WARNING: Failed to publish APK to Hangar. Run manually once reachable or with HANGAR_API_TOKEN set." >&2
    fi
fi

echo "=== Build finished! ==="
