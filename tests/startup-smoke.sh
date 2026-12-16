#!/usr/bin/env bash
set -euo pipefail
APP=com.bechir.stock
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -W -n "$APP/.MainActivity"
sleep 5
adb shell pidof "$APP"
adb logcat -d > startup-log.txt
if grep -q 'StockStartup: Startup failed' startup-log.txt; then
  grep -A 20 'StockStartup: Startup failed' startup-log.txt
  exit 1
fi
if grep -A 4 'FATAL EXCEPTION' startup-log.txt | grep -q "Process: $APP"; then
  grep -A 25 'FATAL EXCEPTION' startup-log.txt
  exit 1
fi
adb shell uiautomator dump /sdcard/stock-window.xml
adb pull /sdcard/stock-window.xml stock-window.xml
grep -q 'BECHIR STOCK' stock-window.xml
echo "Stock home screen opened successfully"
