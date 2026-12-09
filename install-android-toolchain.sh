#!/usr/bin/env bash
# install-android-toolchain.sh
# Инсталира JDK 17 + Android SDK command-line tools, platform-tools, build-tools
# и platform 35 в ~/android-dev (portable, без да пипа /opt).
# Създава symlink ~/bin/adb за лесно извикване и пише env helper в
# ~/.local/share/android-dev/env.sh, който после ще се source-ва от build скрипта.
#
# Usage:
#   bash install-android-toolchain.sh
#
# Re-run is safe: skip-лва стъпките, които вече са изпълнени.

set -euo pipefail

# ---------- config ----------
ANDROID_DEV="$HOME/android-dev"
JDK_DIR="$ANDROID_DEV/jdk-17"
SDK_DIR="$ANDROID_DEV/sdk"
# Current latest command-line tools build (fetched from Google's metadata XML)
CMDLINE_TOOLS_VER="15641748"
# Use the modern "platform-tools_r<ver>-linux.zip" package
PLATFORM_TOOLS_VER="37.0.1"
BUILD_TOOLS_VER="36.0.0"
PLATFORM_VER="android-35"
CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VER}_latest.zip"
PLATFORM_TOOLS_URL="https://dl.google.com/android/repository/platform-tools_r${PLATFORM_TOOLS_VER}-linux.zip"

log() { printf '\033[1;36m[%s]\033[0m %s\n' "$(date +%H:%M:%S)" "$*"; }
warn() { printf '\033[1;33m[%s]\033[0m %s\n' "$(date +%H:%M:%S)" "$*" >&2; }
err()  { printf '\033[1;31m[%s]\033[0m %s\n' "$(date +%H:%M:%S)" "$*" >&2; }

need_root() {
  if [[ $EUID -ne 0 ]]; then
    err "Трябва sudo. Моля стартирай: sudo bash $0"
    exit 1
  fi
  # ако не сме били root отначало, SUDO_USER е истинският user
  REAL_USER="${SUDO_USER:-$(logname 2>/dev/null || echo root)}"
  REAL_HOME="$(eval echo "~$REAL_USER")"
}

# ---------- 1. apt packages ----------
log "Стъпка 1/6: apt install openjdk-17-jdk-headless unzip wget curl ca-certificates"
apt-get update -qq
DEBIAN_FRONTEND=noninteractive apt-get install -y -qq \
    openjdk-17-jdk-headless \
    unzip wget curl ca-certificates

# ако скриптът е стартиран без sudo, REAL_USER сме ние
REAL_USER="${SUDO_USER:-$(whoami)}"
REAL_HOME="${HOME:-/root}"

# ---------- 2. JDK 17 verify ----------
log "Стъпка 2/6: проверка на JDK 17"
JAVA_HOME_DIR=""
for cand in /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-17-openjdk; do
  if [[ -x "$cand/bin/java" ]]; then
    JAVA_HOME_DIR="$cand"; break
  fi
done
if [[ -z "$JAVA_HOME_DIR" ]]; then
  err "JDK 17 не е намерен. Провери apt install."
  exit 2
fi
"$JAVA_HOME_DIR/bin/java" -version
log "JAVA_HOME = $JAVA_HOME_DIR"

# ---------- 3. Android SDK directory + cmdline-tools ----------
log "Стъпка 3/6: Android SDK в $ANDROID_DEV"
mkdir -p "$SDK_DIR/cmdline-tools"

if [[ ! -d "$SDK_DIR/cmdline-tools/latest/bin" ]]; then
  log "Сваляне на command-line tools..."
  TMP_ZIP="$(mktemp /tmp/cmdline-tools-XXXXXX.zip)"
  curl -fL --retry 3 -o "$TMP_ZIP" "$CMDLINE_URL"
  log "Разархивиране..."
  TMP_EXTRACT="$(mktemp -d /tmp/cmdline-tools-extract-XXXXXX)"
  unzip -q "$TMP_ZIP" -d "$TMP_EXTRACT"
  mv "$TMP_EXTRACT/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
  rm -rf "$TMP_EXTRACT" "$TMP_ZIP"
  log "cmdline-tools инсталирани."
else
  log "cmdline-tools вече съществуват, skip."
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
export JAVA_HOME="$JAVA_HOME_DIR"
export PATH="$JAVA_HOME/bin:$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$PATH"

# accept licenses once
log "Приемане на Android SDK licenses..."
yes 2>/dev/null | sdkmanager --licenses >/dev/null || true

# ---------- 4. platform-tools, build-tools, platform ----------
log "Стъпка 4/6: инсталиране на platform-tools, build-tools, platform"
sdkmanager --install \
    "platform-tools" \
    "build-tools;${BUILD_TOOLS_VER}" \
    "platforms;${PLATFORM_VER}" 2>&1 | tail -10

# adb sanity
adb_path="$SDK_DIR/platform-tools/adb"
if [[ ! -x "$adb_path" ]]; then
  err "adb не е намерен в $adb_path"
  exit 3
fi
log "adb намерен: $($adb_path version | head -1)"

# ---------- 5. udev rules for Xiaomi / common Android phones ----------
log "Стъпка 5/6: udev rules за Android"
RULES_FILE="/etc/udev/rules.d/51-android.rules"
if [[ ! -f "$RULES_FILE" ]]; then
  cat > "$RULES_FILE" <<'EOF'
# Android udev rules — common vendors incl. Xiaomi (2717)
SUBSYSTEM=="usb", ATTR{idVendor}=="2717", MODE="0666", GROUP="plugdev"
SUBSYSTEM=="usb", ATTR{idVendor}=="04e8", MODE="0666", GROUP="plugdev"   # Samsung
SUBSYSTEM=="usb", ATTR{idVendor}=="18d1", MODE="0666", GROUP="plugdev"   # Google/Nexus
SUBSYSTEM=="usb", ATTR{idVendor}=="22b8", MODE="0666", GROUP="plugdev"   # Motorola
SUBSYSTEM=="usb", ATTR{idVendor}=="0bb4", MODE="0666", GROUP="plugdev"   # HTC
SUBSYSTEM=="usb", ATTR{idVendor}=="1004", MODE="0666", GROUP="plugdev"   # LG
SUBSYSTEM=="usb", ATTR{idVendor}=="12d1", MODE="0666", GROUP="plugdev"   # Huawei
SUBSYSTEM=="usb", ATTR{idVendor}=="19d2", MODE="0666", GROUP="plugdev"   # ZTE
EOF
  log "udev rules записани в $RULES_FILE"
else
  log "udev rules вече съществуват, skip."
fi
udevadm control --reload-rules 2>/dev/null || true

# ensure user is in plugdev
if ! id -nG "$REAL_USER" | tr ' ' '\n' | grep -q '^plugdev$'; then
  usermod -aG plugdev "$REAL_USER"
  log "Добавих $REAL_USER към plugdev (ще влезе в сила при ново логване)."
fi

# ---------- 6. convenience: env helper ----------
log "Стъпка 6/6: запис на env helper → ~/.local/share/android-dev/env.sh"
ENV_DIR="$REAL_HOME/.local/share/android-dev"
mkdir -p "$ENV_DIR"
cat > "$ENV_DIR/env.sh" <<EOF
# Source this file:  source ~/.local/share/android-dev/env.sh
export JAVA_HOME="$JAVA_HOME_DIR"
export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
export PATH="\$JAVA_HOME/bin:\$ANDROID_HOME/cmdline-tools/latest/bin:\$ANDROID_HOME/platform-tools:\$PATH"
EOF
chown -R "$REAL_USER":"$REAL_USER" "$ENV_DIR" 2>/dev/null || true
log "env helper: $ENV_DIR/env.sh"

cat <<'BANNER'

=================================================================
 ГОТОВО
=================================================================
 Следните пътища са валидни за текущата сесия:
   JAVA_HOME        = $JAVA_HOME_DIR
   ANDROID_HOME     = $SDK_DIR
   adb              = $SDK_DIR/platform-tools/adb
   sdkmanager       = $SDK_DIR/cmdline-tools/latest/bin/sdkmanager

 За нова shell сесия, изпълни:
   source ~/.local/share/android-dev/env.sh

 След това включи телефона с USB и провери:
   adb devices -l

 Забележка: ако добавихме plugdev, трябва да излезеш/влезеш отново
 или да рестартираш udev:  sudo udevadm trigger
=================================================================
BANNER