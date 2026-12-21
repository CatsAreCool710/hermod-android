#!/bin/bash
# Only on a disposable Linux CI runner. Load the APK as a class path, never install it.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_OS:-}" == Linux ]]
apk=$1
sdk=$ANDROID_HOME
# The hosted runner keeps the SDK tools out of PATH.
export PATH="$sdk/cmdline-tools/latest/bin:$sdk/platform-tools:$PATH"
tools=$(find "$sdk/build-tools" -name d8 | sort -V | tail -1)
jar=$(find "$sdk/platforms" -name android.jar | sort -V | tail -1)
work=$(mktemp -d)
# The runner sets XDG_CONFIG_HOME, which avdmanager follows and the emulator
# does not: without this the emulator cannot find the device.
export ANDROID_AVD_HOME="$work/avd"
mkdir "$ANDROID_AVD_HOME"
javac -source 8 -target 8 -bootclasspath "$jar" -d "$work" scripts/BindingProbe.java
"$tools" --lib "$jar" --min-api 31 --output "$work/probe.jar" "$work/BindingProbe.class"
unzip -j "$apk" 'lib/x86_64/*.so' -d "$work"
image='system-images;android-35;default;x86_64'
# The hosted runner starts outside the group that owns the KVM device.
if [[ ! -w /dev/kvm ]]; then
    sudo chgrp "$(id -gn)" /dev/kvm
    sudo chmod g+rw /dev/kvm
fi
sdkmanager --install emulator "$image"
echo no | avdmanager create avd --force --name binding_probe --package "$image"
export ANDROID_SERIAL=emulator-5580
"$sdk/emulator/emulator" -avd binding_probe -port 5580 -no-window -no-audio -no-boot-anim \
    -no-snapshot -no-metrics -gpu swiftshader_indirect >"$work/emulator.log" 2>&1 &
pid=$!
finish() {
    status=$?
    kill "$pid" 2>/dev/null || true
    if ((status != 0)); then
        echo '--- emulator log'
        cat "$work/emulator.log"
    fi
}
trap finish EXIT
timeout 180 adb wait-for-device
timeout 180 bash -c 'until adb shell getprop sys.boot_completed | grep -qx 1; do :; done'
dir=/data/local/tmp/binding_probe
adb shell mkdir "$dir"
adb push "$work/probe.jar" "$work"/*.so "$dir/"
adb push "$apk" "$dir/release.apk"
adb shell "chmod 444 $dir/*.jar $dir/*.apk && CLASSPATH=$dir/probe.jar app_process /system/bin BindingProbe $dir" |
    grep -F 'Release binding round trip passed'
