#!/usr/bin/env bash
set -euo pipefail

# ────────────────────────────────────────────────────────────
# Root My Pixel — Build All
# Compiles native helper, exploit payloads for all supported Pixel.
# targets, and the APK in one shot.
#
# Requirements:
#   - Android NDK (set ANDROID_NDK_HOME or auto-detected from $ANDROID_HOME)
#   - Gradle wrapper (./gradlew)
#   - macOS arm64 or Linux x86_64 host
# ────────────────────────────────────────────────────────────

ROOT="$(cd "$(dirname "$0")" && pwd)"
PAYLOADS="$ROOT/Root-My-Pixel-Payloads"
APP="$ROOT/app"
JNILIBS="$APP/src/main/jniLibs/arm64-v8a"
ASSETS="$APP/src/main/assets/exploits"
ASSETS98260="$APP/src/main/assets/exploits98260"
# CVE-2026-98260 standalone timer payload profiles (static PIE executables,
# one binary per Pixel kernel family, built by `make pixel-timer-98260`).
PROFILES_98260=(
  "husky"      # Pixel 8 Pro (kernel 6.1)
  "pixel9"     # Pixel 9 / 9 Pro / 9 Pro XL / 9 Pro Fold / 9a
  "stallion"   # Pixel 10a (kernel 6.1)
  "pixel10"    # Pixel 10 / 10 Pro / 10 Pro XL / 10 Pro Fold (kernel 6.12)
  "pixel11"    # Pixel 11 / 11 Pro / 11 Pro XL / 11 Pro Fold (kernel 6.12)
)

# ── NDK detection ───────────────────────────────────────────
if [ -z "${ANDROID_NDK_HOME:-}" ]; then
  if [ -n "${ANDROID_HOME:-}" ]; then
    ndk_ver=$(ls -1 "$ANDROID_HOME/ndk" 2>/dev/null | sort -V | tail -1)
    if [ -n "$ndk_ver" ]; then
      ANDROID_NDK_HOME="$ANDROID_HOME/ndk/$ndk_ver"
    fi
  fi
  if [ -z "${ANDROID_NDK_HOME:-}" ]; then
    echo "ERROR: ANDROID_NDK_HOME not set and NDK not found in ANDROID_HOME/ndk/"
    echo "Set ANDROID_NDK_HOME=/path/to/android-ndk and retry."
    exit 1
  fi
fi
echo "[*] Using NDK: $ANDROID_NDK_HOME"

# ── NDK compiler path (macOS host) ───────────────────────────
if [[ "$(uname -s)" == "Darwin" ]]; then
  HOST_PLATFORM="darwin-x86_64"
else
  HOST_PLATFORM="linux-x86_64"
fi
CC="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$HOST_PLATFORM/bin/aarch64-linux-android35-clang"

# ── Supported devices targets ─────────────────────────────────
TARGETS=(
  "mustang-BD1A.250702.001"     # Pixel 10 Pro XL (kernel 6.6.82)
  "mustang-BD3A.250721.001"     # Pixel 10 Pro XL (kernel 6.6.82, Sep-Nov 2025)
  "mustang-BP4A.251205.006"     # Pixel 10 Pro XL (kernel 6.6.98)
  "mustang-CP1A.260305.018"     # Pixel 10 Pro XL (kernel 6.6.102)
  "mustang-CP2A.260805.005"     # Pixel 10 Pro XL (kernel 6.6.118, Aug 2026)
  "yogi-CD1A.260618.001.C3"     # Pixel 11 Pro Fold (kernel 6.12.69)
  "yogi-CD1A.260714.001.A9"     # Pixel 11 Pro Fold (kernel 6.12.69)
  "yogi-CD1A.261005.003"        # Pixel 11 Pro Fold (kernel 6.12.69, Oct 2026)
  "kodiak-CD1A.260618.001.C2"   # Pixel 11 Pro XL (kernel 6.12.69)
  "kodiak-CD1A.260714.001.A9"   # Pixel 11 Pro XL (kernel 6.12.69)
  "kodiak-CD1A.261005.003"      # Pixel 11 Pro XL (kernel 6.12.69, Oct 2026)
  "grizzly-CD1A.260618.001.C2"  # Pixel 11 Pro (kernel 6.12.69)
  "grizzly-CD1A.260714.001.A9"  # Pixel 11 Pro (kernel 6.12.69)
  "grizzly-CD1A.261005.003"     # Pixel 11 Pro (kernel 6.12.69, Oct 2026)
  "cubs-CD1A.260618.001.C2"     # Pixel 11 (kernel 6.12.69)
  "cubs-CD1A.260714.001.A9"     # Pixel 11 (kernel 6.12.69)
  "cubs-CD1A.261005.003"        # Pixel 11 (kernel 6.12.69, Oct 2026)
  "komodo-AD1A.240530.030"      # Pixel 9 Pro XL
  "komodo-AD1A.240530.047"      # Pixel 9 Pro XL
  "komodo-AP3A.241005.015"      # Pixel 9 Pro XL
  "komodo-AP3A.241105.008"      # Pixel 9 Pro XL
  "komodo-AP4A.241205.013"      # Pixel 9 Pro XL
  "komodo-AP4A.250205.002"      # Pixel 9 Pro XL
  "komodo-BP1A.250305.020"      # Pixel 9 Pro XL
  "komodo-BP1A.250405.007"      # Pixel 9 Pro XL
  "komodo-BP2A.250705.008"      # Pixel 9 Pro XL
  "komodo-BP3A.250905.014"      # Pixel 9 Pro XL
  "komodo-BP4A.251205.006"      # Pixel 9 Pro XL
  "komodo-CP1A.260305.018"      # Pixel 9 Pro XL
  "komodo-CP2A.260705.006"      # Pixel 9 Pro XL
  "tokay-AD1A.240530.030"       # Pixel 9
  "tokay-AD1A.240905.004"       # Pixel 9
  "tokay-AP3A.241005.015"       # Pixel 9
  "tokay-AP3A.241105.008"       # Pixel 9
  "tokay-AP4A.241205.013"       # Pixel 9
  "tokay-AP4A.250205.002"       # Pixel 9
  "tokay-BP1A.250305.020"       # Pixel 9
  "tokay-BP1A.250405.007"       # Pixel 9
  "tokay-BP2A.250705.008"       # Pixel 9
  "tokay-BP3A.250905.014"       # Pixel 9
  "tokay-BP4A.251205.006"       # Pixel 9
  "tokay-CP1A.260305.018"       # Pixel 9
  "tokay-CP2A.260705.006"       # Pixel 9
  "caiman-AD1A.240530.030"   # Pixel 9 Pro
  "caiman-AD1A.240530.047"   # Pixel 9 Pro
  "caiman-AP3A.241005.015"   # Pixel 9 Pro
  "caiman-AP3A.241105.008"   # Pixel 9 Pro
  "caiman-AP4A.241205.013"   # Pixel 9 Pro
  "caiman-AP4A.250205.002"   # Pixel 9 Pro
  "caiman-BP1A.250305.020"   # Pixel 9 Pro
  "caiman-BP1A.250405.007"   # Pixel 9 Pro
  "caiman-BP2A.250805.005"   # Pixel 9 Pro
  "caiman-BP3A.250905.014"   # Pixel 9 Pro
  "caiman-BP4A.251205.006"   # Pixel 9 Pro
  "caiman-CP1A.260305.018"   # Pixel 9 Pro
  "comet-AD1A.240530.030"   # Pixel 9 Pro Fold
  "comet-AD1A.240530.047"   # Pixel 9 Pro Fold
  "comet-AP3A.241005.015"   # Pixel 9 Pro Fold
  "comet-AP3A.241105.008"   # Pixel 9 Pro Fold
  "comet-AP4A.241205.013"   # Pixel 9 Pro Fold
  "comet-AP4A.250205.002"   # Pixel 9 Pro Fold
  "comet-BP1A.250305.020"   # Pixel 9 Pro Fold
  "comet-BP1A.250405.007"   # Pixel 9 Pro Fold
  "comet-BP2A.250705.008"   # Pixel 9 Pro Fold
  "comet-BP3A.250905.014"   # Pixel 9 Pro Fold
  "comet-BP4A.251205.006"   # Pixel 9 Pro Fold
  "comet-CP1A.260305.018"   # Pixel 9 Pro Fold
  "tegu-BD4A.240925.111"   # Pixel 9a
  "tegu-BD4A.250405.003"   # Pixel 9a
  "tegu-BP2A.250705.008"   # Pixel 9a
  "tegu-BP3A.250905.014"   # Pixel 9a
  "tegu-BP4A.251205.006"   # Pixel 9a
  "tegu-CP1A.260305.018"   # Pixel 9a
  "akita-BP1A.250305.019"   # Pixel 8a
  "akita-BP1A.250405.007.B1"   # Pixel 8a
  "akita-BP2A.250705.008"   # Pixel 8a
  "akita-BP3A.250905.014"   # Pixel 8a
  "akita-BP4A.251205.006"   # Pixel 8a
  "akita-CP1A.260305.018"   # Pixel 8a
  "husky-BP1A.250305.019"   # Pixel 8 Pro
  "husky-BP1A.250405.007.B1"   # Pixel 8 Pro
  "husky-BP2A.250705.008"   # Pixel 8 Pro
  "husky-BP3A.250905.014"   # Pixel 8 Pro
  "husky-BP4A.251205.006"   # Pixel 8 Pro
  "husky-CP1A.260305.018"   # Pixel 8 Pro
  "shiba-BP1A.250305.019"   # Pixel 8
  "shiba-BP1A.250405.007.B1"   # Pixel 8
  "shiba-BP2A.250705.008"   # Pixel 8
  "shiba-BP3A.250905.014"   # Pixel 8
  "shiba-BP4A.251205.006"   # Pixel 8
  "shiba-CP1A.260305.018"   # Pixel 8
  "lynx-BP1A.250305.019"   # Pixel 7a
  "lynx-BP1A.250405.007.B1"   # Pixel 7a
  "lynx-BP2A.250705.008"   # Pixel 7a
  "lynx-BP3A.250905.014"   # Pixel 7a
  "lynx-BP4A.260205.001"   # Pixel 7a
  "lynx-CP1A.260305.018"   # Pixel 7a
  "cheetah-BP1A.250305.019"   # Pixel 7 Pro
  "cheetah-BP1A.250405.007.B1"   # Pixel 7 Pro
  "cheetah-BP2A.250705.008"   # Pixel 7 Pro
  "cheetah-BP3A.250905.014"   # Pixel 7 Pro
  "cheetah-BP4A.251205.006"   # Pixel 7 Pro
  "cheetah-CP1A.260305.018"   # Pixel 7 Pro
  "panther-BP1A.250305.019"   # Pixel 7
  "panther-BP1A.250405.007.B1"   # Pixel 7
  "panther-BP3A.250905.014"   # Pixel 7
  "panther-BP4A.251205.006"   # Pixel 7
  "panther-CP1A.260305.018"   # Pixel 7
  "panther-BP2A.250705.008"   # Pixel 7
  "bluejay-BP2A.250705.008"   # Pixel 6a
  "bluejay-BP3A.250905.014"   # Pixel 6a
  "bluejay-BP4A.251205.006"   # Pixel 6a
  "oriole-BP1A.250305.019"   # Pixel 6
  "oriole-BP1A.250405.007"   # Pixel 6
  "oriole-BP2A.250605.031.A2"   # Pixel 6
  "oriole-BP3A.250905.014"   # Pixel 6
  "oriole-BP4A.251205.006"   # Pixel 6
  "oriole-CP1A.260305.018"   # Pixel 6
  "raven-BP1A.250305.019"   # Pixel 6 Pro
  "raven-BP1A.250405.007"   # Pixel 6 Pro
  "raven-BP2A.250605.031.A2"   # Pixel 6 Pro
  "raven-BP3A.250905.014"   # Pixel 6 Pro
  "raven-BP4A.251205.006"   # Pixel 6 Pro
  "raven-CP1A.260305.018"   # Pixel 6 Pro
  "felix-BP1A.250305.019"   # Pixel Fold
  "felix-BP1A.250405.007.B1"   # Pixel Fold
  "felix-BP2A.250705.008"   # Pixel Fold
  "felix-BP3A.250905.014"   # Pixel Fold
  "felix-BP4A.251205.006"   # Pixel Fold
  "felix-CP1A.260305.018"   # Pixel Fold
  "felix-CP2A.260605.012"   # Pixel Fold
  "tangorpro-BP1A.250305.020.T2"   # Pixel Tablet
  "tangorpro-BP1A.250405.007"   # Pixel Tablet
  "tangorpro-BP2A.250705.008"   # Pixel Tablet
  "tangorpro-BP3A.250905.014.A1"   # Pixel Tablet
  "tangorpro-BP4A.251205.006"   # Pixel Tablet
  "tangorpro-CP1A.260305.018"   # Pixel Tablet
  "tangorpro-CP2A.260705.006"   # Pixel Tablet
  "stallion-BD6A.251031.001.A4" # Pixel 10a (kernel 6.1.145)
  "stallion-CP1A.260305.018"    # Pixel 10a (kernel 6.1.145, 2026)
  "stallion-CP2A.260805.005"    # Pixel 10a (kernel 6.1.145)
  "rango-BD3A.250808.001"     # Pixel 10 Pro Fold (kernel 6.6.82)
  "rango-BP4A.251205.006"     # Pixel 10 Pro Fold (kernel 6.6.98)
  "rango-CP1A.260305.018"     # Pixel 10 Pro Fold (kernel 6.6.102)
  "rango-CP2A.260805.005"     # Pixel 10 Pro Fold (kernel 6.6.118, Aug 2026)
  "blazer-BD1A.250702.001"    # Pixel 10 Pro (kernel 6.6.82)
  "blazer-BD3A.250721.001"    # Pixel 10 Pro (kernel 6.6.82, Sep-Nov 2025)
  "blazer-BP4A.251205.006"    # Pixel 10 Pro (kernel 6.6.98)
  "blazer-CP1A.260305.018"    # Pixel 10 Pro (kernel 6.6.102)
  "blazer-CP2A.260805.005"    # Pixel 10 Pro (kernel 6.6.118, Aug 2026)
  "frankel-BD1A.250702.001"   # Pixel 10 (kernel 6.6.82)
  "frankel-BD3A.250721.001"   # Pixel 10 (kernel 6.6.82, Sep-Nov 2025)
  "frankel-BP4A.251205.006"   # Pixel 10 (kernel 6.6.98)
  "frankel-CP1A.260305.018"   # Pixel 10 (kernel 6.6.102)
  "frankel-CP2A.260805.005"   # Pixel 10 (kernel 6.6.118, Aug 2026)
  "rango-CP2A.260705.006"     # Pixel 10 Pro Fold
  "blazer-CP2A.260705.006"    # Pixel 10 Pro
  "frankel-CP2A.260705.006"   # Pixel 10
  "mustang-CP2A.260705.006"   # Pixel 10 Pro XL
  "comet-CP2A.260705.006"     # Pixel 9 Pro Fold
  "caiman-CP2A.260705.006"    # Pixel 9 Pro
  "tegu-CP2A.260705.006"      # Pixel 9a
  "husky-CP2A.260705.006"     # Pixel 8 Pro
  "shiba-CP2A.260705.006"     # Pixel 8
  "akita-CP2A.260805.005"     # Pixel 8a
  "lynx-CP2A.260705.006"      # Pixel 7a
  "cheetah-CP2A.260705.006"   # Pixel 7 Pro
  "panther-CP2A.260705.006"   # Pixel 7
  "bluejay-CP2A.260705.006"   # Pixel 6a (Android 17)
  "bluejay-CP1A.260405.005"   # Pixel 6a (Android 16)
  "oriole-CP2A.260705.006"    # Pixel 6
  "raven-CP2A.260705.006"     # Pixel 6 Pro
)

echo ""
echo "═══ Step 1/4: Build native helper (libcve43499root.so) ═══"
echo ""
mkdir -p "$JNILIBS"
$CC -fPIE -pie -O2 -g0 -Wall -Wextra \
  "$PAYLOADS/src/su_daemon.c" \
  -ldl -o "$JNILIBS/libcve43499root.so"
ls -la "$JNILIBS/libcve43499root.so"
strings "$JNILIBS/libcve43499root.so" | grep -q "run-payload" && \
  echo "  ✓ --run-payload supported" || echo "  ✗ --run-payload MISSING"

echo ""
echo "═══ Step 2/4: Build exploit payloads ═══"
echo ""
for TARGET in "${TARGETS[@]}"; do
  echo "--- $TARGET ---"
  # -B forces a rebuild: build/ survives branch switches and NDK changes, so
  # reusing its artifacts silently ships payloads built from stale sources.
  make -C "$PAYLOADS" TARGET="$TARGET" ANDROID_NDK_HOME="$ANDROID_NDK_HOME" -B release
  SRC="$PAYLOADS/build/$TARGET/cve-2026-43499-app.release.so"
  if [ -f "$SRC" ]; then
    cp "$SRC" "$ASSETS/$TARGET.so"
    echo "  OK: $ASSETS/$TARGET.so ($(stat -f%z "$SRC" 2>/dev/null || stat -c%s "$SRC") bytes)"
  else
    echo "  FAILED: $TARGET (missing $SRC)"
    exit 1
  fi
done

echo ""
echo "═══ Step 3/4: Build CVE-2026-98260 standalone payloads ═══"
echo ""
mkdir -p "$ASSETS98260"
# -B forces a rebuild for the same reason as Step 2.
make -C "$PAYLOADS" ANDROID_NDK_HOME="$ANDROID_NDK_HOME" -B pixel-timer-98260
for PROFILE in "${PROFILES_98260[@]}"; do
  SRC="$PAYLOADS/build/98260/libtimer_$PROFILE.so"
  if [ -f "$SRC" ]; then
    cp "$SRC" "$ASSETS98260/libtimer_$PROFILE.so"
    echo "  OK: $ASSETS98260/libtimer_$PROFILE.so ($(stat -f%z "$SRC" 2>/dev/null || stat -c%s "$SRC") bytes)"
  else
    echo "  FAILED: libtimer_$PROFILE.so (missing $SRC)"
    exit 1
  fi
done

echo ""
echo "═══ Step 4/4: Build APK ═══"
echo ""
cd "$ROOT"
./gradlew assembleDebug

APK="$APP/build/outputs/apk/debug/app-debug.apk"
echo ""
echo "═══ BUILD COMPLETE ═══"
echo "APK: $APK ($(stat -f%z "$APK" 2>/dev/null || stat -c%s "$APK") bytes)"
echo ""
echo "Install: adb install -r $APK"
