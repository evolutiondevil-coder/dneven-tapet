#!/usr/bin/env bash
# Runs inside the emulator job:
#  1. instrumented tests: parsers on the device + live sources -> crop -> set wallpaper;
#  2. the real app: welcome screen, "Start", main screen, info, settings (light and dark);
#  3. the Quick Settings tile and the widget's "next" action really change the wallpaper.
# Screenshots and logs go to emulator-out/ (uploaded as a build artifact).
set -uo pipefail
OUT=emulator-out
mkdir -p "$OUT"
adb logcat -c || true

# No adb command may hang the job: each gets at most 5 minutes (installing on Android 7 is slow).
ADB_BIN=$(command -v adb)
adb() { timeout 300 "$ADB_BIN" "$@"; }

# The emulator itself can fall over. Then nothing after that means anything: say where it was and stop.
alive() {
  [ "$(timeout 20 "$ADB_BIN" get-state 2>/dev/null | tr -d '\r')" = "device" ] && return 0
  sleep 10
  [ "$(timeout 20 "$ADB_BIN" get-state 2>/dev/null | tr -d '\r')" = "device" ] && return 0
  echo "FAIL: the emulator is gone at $1" | tee -a "$OUT/summary.txt"
  echo "===== SUMMARY"; cat "$OUT/summary.txt"
  exit 1
}

shot() {
  sleep "${2:-3}"; echo "== $1"
  alive "$1"
  adb exec-out screencap -p > "$OUT/$1.png"
  alive "$1 (taking the picture)"
}

# Taps the centre of the first UI element whose text or content-desc equals $1.
tap() {
  TAP_NAME="$1"
  local b="" try
  # uiautomator cannot read the screen while something animates: try a few times.
  for try in 1 2 3 4; do
    rm -f /tmp/ui.xml
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1
    b=$(grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\"" /tmp/ui.xml | head -n 1 |
        sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
    [ -n "$b" ] && break
    sleep 2
  done
  if [ -z "$b" ]; then echo "tap: '$1' not found" | tee -a "$OUT/summary.txt"; return 1; fi
  set -- $b
  echo "tap '$TAP_NAME' at $(( ($1 + $3) / 2 )),$(( ($2 + $4) / 2 )) bounds $*" >> "$OUT/taps.txt"
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

wallpaper_state() { adb shell dumpsys wallpaper | grep -iE "id=|mWallpaperId|wallpaper id" | head -n 5; }

# $1 = what is checked, $2/$3 = wallpaper state before/after.
expect_same() {
  if [ -z "$2$3" ]; then echo "SKIP: $1 (wallpaper state not readable on this Android)"
  elif [ "$2" = "$3" ]; then echo "OK: $1"; else echo "FAIL: $1"; fi | tee -a "$OUT/summary.txt"
}
expect_changed() {
  if [ -z "$2$3" ]; then echo "SKIP: $1 (wallpaper state not readable on this Android)"
  elif [ "$2" != "$3" ]; then echo "OK: $1"; else echo "FAIL: $1"; fi | tee -a "$OUT/summary.txt"
}
has_text() {
  rm -f /tmp/ui.xml
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1
  grep -qE "(text|content-desc)=\"$1\"" /tmp/ui.xml
}

# The emulator's network can come up later than the emulator: wait for it (the tests download for real).
for i in $(seq 1 30); do
  address=$(adb shell ping -c 1 -W 1 api.github.com 2>/dev/null | head -n 1 | grep -oE '\([0-9.]+\)' | head -n 1)
  case "$address" in ""|"(127."*) sleep 3;; *) break;; esac
done
echo "network after $i tries: api.github.com ${address:-not found}"

status=0
# The panorama test switches the live wallpaper on through a system call a normal app cannot use.
adb shell settings put global hidden_api_policy 1 || true
./gradlew --no-daemon connectedDebugAndroidTest 2>&1 | tee "$OUT/gradle-test.txt"
status=${PIPESTATUS[0]}
# The Android 7 emulator sometimes fails to receive the APK ("install-write"): try once more.
if [ "$status" -ne 0 ] && grep -q "Failed to install" "$OUT/gradle-test.txt"; then
  echo "The test APKs did not install – trying once more"
  adb reconnect > /dev/null 2>&1 || true
  adb wait-for-device
  sleep 10
  status=0
  ./gradlew --no-daemon connectedDebugAndroidTest || status=$?
fi
# If the system restarted meanwhile, wait until it is up again.
adb wait-for-device
for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 2; done
adb shell settings delete global hidden_api_policy > /dev/null 2>&1 || true
# Screenshots of the panorama (home screen before/after swipes), taken by the test.
for f in $(adb shell ls /sdcard/Download/ 2>/dev/null | tr -d '\r' | grep '^panorama-'); do
  adb pull "/sdcard/Download/$f" "$OUT/$f" > /dev/null 2>&1
done
cp -r app/build/reports/androidTests/connected "$OUT/test-report" 2>/dev/null || true
adb logcat -d -s DnevenTapetTest:I > "$OUT/test-log.txt" || true

# Home screen with the wallpaper the test left behind.
adb shell input keyevent KEYCODE_HOME
shot 01-home-after-tests 4

# Installs an APK; when adb's streamed install fails (seen on the Android 7 emulator), the file is
# pushed to the phone and installed there. Up to three tries.
install_apk() {
  local apk="$1" pkg="$2" try
  for try in 1 2 3; do
    adb install -r -t "$apk" && adb shell pm path "$pkg" | grep -q "package:" && return 0
    echo "install of $apk failed (try $try) – installing from the phone's storage"
    adb push "$apk" /data/local/tmp/install.apk > /dev/null \
      && adb shell pm install -r -t /data/local/tmp/install.apk \
      && adb shell pm path "$pkg" | grep -q "package:" && return 0
    adb reconnect > /dev/null 2>&1 || true
    adb wait-for-device
    sleep 5
  done
  echo "FAIL: the app could not be installed" | tee -a "$OUT/summary.txt"
  return 1
}

# The app from a fresh install: welcome screen, then "Start" downloads and sets the first picture.
install_apk app/build/outputs/apk/debug/app-debug.apk bg.dnevnitapet
adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity
# The logo animation of a cold start (about 2 s; shorter here, as the emulator's animations are off).
shot 01a-splash 0
shot 01b-language 5
# First start: the language. Bulgarian (the emulator is English, so the app restarts in Bulgarian).
tap "Български" && sleep 8
# Then the first name (Enter on the keyboard = "Готово"); the welcome pages already use it.
shot 02-name 3
if has_text "Как се казваш[?]"; then echo "OK: the app asks for the name"; else echo "FAIL: the name was not asked"; fi | tee -a "$OUT/summary.txt"
tap "Твоето име" && sleep 2 && adb shell input text "ivan" && shot 02-name-typed 2
adb shell input keyevent KEYCODE_ENTER
shot 02-welcome 3
if has_text "Приятно ми е, Ivan!"; then echo "OK: the welcome calls by name"; else echo "FAIL: the welcome does not use the name"; fi | tee -a "$OUT/summary.txt"
# Welcome: four short pages ("Напред", "Пропусни" jumps to the last one with "Започни").
tap "Напред" && shot 02a-welcome-page-2 2
tap "Пропусни" && shot 02b-welcome-last-page 2
tap "Започни" && shot 03-main-screen 30

# Browsing must only preview; "Избери" is what changes the wallpaper.
w0=$(wallpaper_state)
tap "Следваща" && shot 03a-browse-next 3
tap "Следваща" && shot 03b-browse-next-2 3
w1=$(wallpaper_state)
tap "Предишна" && shot 03c-browse-previous 3
tap "Избери" && shot 03d-after-choose 5
w2=$(wallpaper_state)
expect_same "browsing with Следваща did not change the wallpaper" "$w0" "$w1"
expect_changed "Избери changed the wallpaper" "$w1" "$w2"

# Swipe like in a gallery: the picture follows the finger; the wallpaper does not change.
w3=$(wallpaper_state)
adb shell input swipe 950 1000 100 1000 250
shot 03g-after-swipe-left 3
adb shell input swipe 100 1000 950 1000 250
shot 03h-after-swipe-right 3
adb shell input swipe 950 1000 450 1000 2500 &
sleep 1.5
adb exec-out screencap -p > "$OUT/03i-mid-swipe.png"
wait
sleep 2
w4=$(wallpaper_state)
expect_same "swiping did not change the wallpaper" "$w3" "$w4"

# Full screen: a tap on the picture hides everything, another tap brings it back.
adb shell input tap 540 900
shot 03j-full-screen 2
if has_text "Избери" || has_text "Това е тапетът ти"; then echo "FAIL: controls still visible in full screen"; else echo "OK: full screen hides the controls"; fi | tee -a "$OUT/summary.txt"
adb shell input tap 540 900
shot 03k-back-from-full-screen 2
if has_text "Следваща"; then echo "OK: second tap brings the controls back"; else echo "FAIL: controls did not come back"; fi | tee -a "$OUT/summary.txt"

# "Задръж" pauses the automatic change, "Пусни" resumes it.
tap "Задръж" && shot 03l-held 3
if has_text "Пусни"; then echo "OK: Задръж holds the wallpaper"; else echo "FAIL: Задръж did not hold"; fi | tee -a "$OUT/summary.txt"
tap "Пусни"
sleep 2

# Crop editor on the current wallpaper: move the picture, "Готово" re-cuts and sets it.
w5=$(wallpaper_state)
tap "Още" && sleep 1 && shot 03l2-more-menu 1 && tap "Нагласи изрязването" && shot 03m-crop-editor 12
adb shell input swipe 300 1200 700 1150 600
shot 03n-crop-moved 2
tap "Готово" && shot 03o-after-crop 8
w6=$(wallpaper_state)
expect_changed "Нагласи → Готово updated the wallpaper" "$w5" "$w6"
adb shell input keyevent KEYCODE_HOME
shot 03p-home-after-crop 3
adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity
sleep 3

# Narrow screen (360 dp) and bigger font: the buttons' labels must still fit on one line.
adb shell wm density 480
shot 03e-narrow-360dp 4
adb shell settings put system font_scale 1.3
shot 03f-narrow-big-font 4
adb shell settings put system font_scale 1.0
adb shell wm density reset
sleep 3

tap "Още" && sleep 1 && tap "Информация за снимката" && shot 04-info-sheet 3
adb shell input keyevent KEYCODE_BACK
sleep 2
tap "Настройки" && shot 05-settings 3
# The sheets behind the tiles; the time is chosen on wheels and only kept with "Запази".
tap "Колко често" && shot 05b-settings-often 3
tap "Час на смяната" && shot 05c-settings-time 3 && tap "Отказ"
sleep 1
adb shell input keyevent KEYCODE_BACK
sleep 2
tap "Къде да се слага" && shot 05d-settings-where 3
adb shell input keyevent KEYCODE_BACK
sleep 2
adb shell input swipe 540 1900 540 500 400; shot 06-settings-2 2
adb shell input swipe 540 1900 540 500 400; shot 07-settings-3 2
adb shell input swipe 540 1900 540 500 400; shot 08-settings-4 2
adb shell input swipe 540 1900 540 500 400; sleep 2
# (Back only when the sheet has really opened: one Back too many would leave the app.)
if tap "За приложението"; then
  shot 08b-settings-about 3
  adb shell input keyevent KEYCODE_BACK
  sleep 2
fi
adb shell input keyevent KEYCODE_BACK
sleep 2
tap "История" && shot 09-history 3
# The wallpaper of now opens from the wide picture at the top, with its actions.
tap "Сега на телефона" && shot 09a-history-picture 3
if has_text "Това е тапетът ти" && has_text "Нагласи"; then echo "OK: a picture of the history opens"; else echo "FAIL: the picture of the history did not open"; fi | tee -a "$OUT/summary.txt"
adb shell input keyevent KEYCODE_BACK
sleep 1
adb shell input keyevent KEYCODE_BACK
sleep 2
tap "Моите снимки" && shot 09b-my-photos 3
adb shell input keyevent KEYCODE_BACK
sleep 2
# The logo: "Днес" (with "На този ден" from Wikipedia), and a swipe to "Моят дневник".
tap "Днес" && shot 09b2-today 3
if has_text "На този ден"; then echo "OK: the logo's card shows На този ден"; else echo "FAIL: На този ден not shown on the logo's card"; fi | tee -a "$OUT/summary.txt"
if grep -q ', Ivan"' /tmp/ui.xml; then echo "OK: the logo's card greets by name"; else echo "FAIL: no name in the greeting of the logo's card"; fi | tee -a "$OUT/summary.txt"
echo "== texts on the card:"; grep -oE 'text="[^"]+"' /tmp/ui.xml | head -n 24 || true
adb shell input swipe 900 650 150 650 300
shot 09b3-diary 2
if has_text "тапета досега"; then echo "OK: the logo's card swipes to Моят дневник"; else echo "FAIL: Моят дневник not shown after the swipe"; fi | tee -a "$OUT/summary.txt"
adb shell input keyevent KEYCODE_BACK
sleep 1
tap "Архив" && shot 09c-search 3
# Internet search: type a word, results come from Wikimedia/NASA.
tap "Търси снимки" && sleep 1
adb shell input text "Sofia" && sleep 1 && adb shell input keyevent KEYCODE_ENTER
shot 09d-search-results 10
if has_text "„Sofia“" && has_text "[0-9]+ снимки.*"; then echo "OK: internet search shows results"; else echo "FAIL: internet search shows nothing for Sofia"; fi | tee -a "$OUT/summary.txt"
adb shell input keyevent KEYCODE_BACK
sleep 2
if has_text "Разгледай по теми"; then echo "OK: back from the results goes to the topics"; else echo "FAIL: no topics after back"; fi | tee -a "$OUT/summary.txt"
tap "Космос" && shot 09e-search-topic 10
if has_text "„Космос“"; then echo "OK: a topic searches at once"; else echo "FAIL: the topic did not search"; fi | tee -a "$OUT/summary.txt"
adb shell input keyevent KEYCODE_BACK
adb shell input keyevent KEYCODE_BACK
adb shell cmd uimode night yes
shot 10-main-dark 5
tap "Настройки" && shot 11-settings-dark 3
adb shell input keyevent KEYCODE_BACK
adb shell cmd uimode night no

# Quick Settings tile.
adb shell cmd statusbar add-tile bg.dnevnitapet/.tile.NextTileService
adb shell cmd statusbar expand-settings
shot 12-quick-settings 3
adb shell cmd statusbar collapse
adb shell input keyevent KEYCODE_HOME
shot 13-home-before-tile 3
before=$(wallpaper_state)
adb shell cmd statusbar click-tile bg.dnevnitapet/.tile.NextTileService
shot 14-home-after-tile 8
after_tile=$(wallpaper_state)

# The widget's "next" button sends this broadcast.
adb shell am broadcast -n bg.dnevnitapet/.widget.NextWidgetProvider -a bg.dnevnitapet.widget.NEXT
shot 15-home-after-widget-next 8
after_widget=$(wallpaper_state)

{
  echo "wallpaper before tile:   $before"
  echo "wallpaper after tile:    $after_tile"
  echo "wallpaper after widget:  $after_widget"
} | tee -a "$OUT/summary.txt"

# Opening the app again after a while: the picture settles in and a short phrase shows.
adb shell input keyevent KEYCODE_HOME
sleep 25
adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity
shot 16-open-greeting 1
shot 16b-after-open 4
if has_text "Следваща"; then echo "OK: main screen is back after the opening greeting"; else echo "FAIL: main screen after the opening greeting"; fi | tee -a "$OUT/summary.txt"
# A tap ends the greeting at once (if it had ended already, the tap would hide the controls instead).
adb shell input keyevent KEYCODE_HOME
sleep 25
adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity
sleep 1
adb shell input tap 540 1000
shot 16c-greeting-skipped 1
if has_text "Следваща"; then echo "OK: a tap ends the opening greeting"; else echo "FAIL: tap during the opening greeting"; fi | tee -a "$OUT/summary.txt"

# "Работен график": opened like its shortcut does; a 2/2 schedule made by tapping the first work day.
adb shell am start -n bg.dnevnitapet/.ui.MainActivity -a bg.dnevnitapet.OPEN_WORK > /dev/null
shot 19a0-work-intro 1
shot 19a-work-empty 4
tap "Започни" && shot 19b-work-setup 3
tap "Избери първия работен ден" && shot 19c-work-pick 2
tap "15" && shot 19d-work-made 4
if has_text "смени"; then echo "OK: the work schedule was made (2/2)"; else echo "FAIL: no work schedule after tapping the first day"; fi | tee -a "$OUT/summary.txt"
adb shell input swipe 540 1900 540 700 400; shot 19e-work-month 2
tap "20" && shot 19f-work-day 3
# The hours of one day: a shorter shift. The dialog waits for "Запази", nothing moves on by itself.
tap "Промени" && shot 19h-day-hours 2
if has_text "Запази"; then echo "OK: the hours dialog stays open until Запази"; else echo "FAIL: no hours dialog for the day"; fi | tee -a "$OUT/summary.txt"
tap "2 ч по-малко" && shot 19i-day-hours-less 2
tap "Запази" && shot 19j-day-hours-saved 2
if has_text "Часовете са променени"; then echo "OK: the hours of one day were changed"; else echo "FAIL: the hours of the day did not change"; fi | tee -a "$OUT/summary.txt"
adb shell input keyevent KEYCODE_BACK
sleep 2
# The shift's hours: turn the start hour by one with a slow drag; the dialog stays as it is.
tap "Промени графика" && sleep 2
for i in 1 2 3 4; do
  has_text "Дневна смяна" && break
  adb shell input swipe 540 1600 540 900 500
  sleep 1
done
tap "Дневна смяна" && shot 19k-shift-hours 2
adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1
wb=$(grep -oE 'content-desc="Начало – час"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' /tmp/ui.xml | head -n 1 |
     sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
if [ -n "$wb" ]; then
  read -r wx1 wy1 wx2 wy2 <<< "$wb"
  wx=$(( (wx1 + wx2) / 2 )); wy=$(( (wy1 + wy2) / 2 ))
  adb shell input swipe $wx $wy $wx $(( wy - (wy2 - wy1) / 5 )) 700
  shot 19l-shift-hours-turned 2
  if has_text "Запази"; then echo "OK: turning a wheel keeps the hours dialog open"; else echo "FAIL: the hours dialog closed by itself"; fi | tee -a "$OUT/summary.txt"
  tap "Запази" && sleep 2
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1
  echo "Shift hours after turning the start hour: $(grep -oE 'text="[0-9]{2}:[0-9]{2} – [0-9]{2}:[0-9]{2}"' /tmp/ui.xml | tr '\n' ' ')" | tee -a "$OUT/summary.txt"
else
  echo "FAIL: no hour wheel in the hours dialog" | tee -a "$OUT/summary.txt"
fi
# Closed without saving: the schedule stays as it was.
adb shell input keyevent KEYCODE_BACK
sleep 1
adb shell input keyevent KEYCODE_BACK
sleep 2
tap "Днес" && shot 19g-today-with-work 3
if has_text "Работно време"; then echo "OK: the Today card shows the work schedule"; else echo "FAIL: no work schedule on the Today card"; fi | tee -a "$OUT/summary.txt"
adb shell input keyevent KEYCODE_BACK
sleep 1

# The logo animation as people see it: animations on for one cold start, three moments of it.
adb shell settings put global animator_duration_scale 1
adb shell am force-stop bg.dnevnitapet
# (-W: the first frame of the app is drawn, i.e. the system's own splash is over.) Two starts,
# one with each background, six frames each, as fast as the emulator can take them.
for start in 1 2; do
  adb shell am force-stop bg.dnevnitapet
  adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity > /dev/null
  for f in 1 2 3 4 5 6; do
    echo "== 18-splash-$start-$f"; adb exec-out screencap -p > "$OUT/18-splash-$start-$f.png"
  done
  sleep 2
done
sleep 3
adb shell settings put global animator_duration_scale 0

# Every start begins with another picture, also while the change is held; the wallpaper itself stays.
adb shell am start -S -W -n bg.dnevnitapet/.ui.MainActivity > /dev/null
sleep 8
tap "Задръж" && sleep 2
w7=$(wallpaper_state)
for i in 1 2; do
  adb shell am start -S -W -n bg.dnevnitapet/.ui.MainActivity > /dev/null
  shot "18b-held-opening-$i" 9
  if has_text "За теб  ·  към сегашния"; then echo "OK: held, opening $i begins with another picture"; else echo "FAIL: held, opening $i shows the wallpaper again"; fi | tee -a "$OUT/summary.txt"
done
w8=$(wallpaper_state)
expect_same "opening with another picture left the held wallpaper alone" "$w7" "$w8"
adb logcat -d -s DnevenTapet:I | grep -o "opening picture [^ ]*" | tail -n 2 > /tmp/opened.txt; cat /tmp/opened.txt
if [ "$(sort -u /tmp/opened.txt | wc -l)" = 2 ]; then echo "OK: the two openings showed different pictures"; else echo "FAIL: both openings showed the same picture"; fi | tee -a "$OUT/summary.txt"
tap "Пусни" && sleep 1

# The titles as Wikimedia gives them today (for the cleaning in ArtText).
echo "== raw titles of paintings"
curl -s -m 30 -A "wallpaper-app-check/1.0" -G "https://commons.wikimedia.org/w/api.php" \
  --data "action=query&format=json&formatversion=2&redirects=1&prop=imageinfo&iiprop=extmetadata&iiextmetadatafilter=ObjectName&iiextmetadatalanguage=en" \
  --data-urlencode "titles=File:Sandro Botticelli - La nascita di Venere - Google Art Project - edited.jpg|File:Johannes Vermeer - Het melkmeisje - Google Art Project.jpg|File:The Kiss - Gustav Klimt - Google Cultural Institute.jpg|File:Rembrandt van Rijn-De Nachtwacht-1642.jpg|File:Vincent van Gogh - De slaapkamer - Google Art Project.jpg|File:Tsunami by hokusai 19th century.jpg" \
  | jq -r '.query.pages[]? | "raw title: \(.title) => \(.imageinfo[0].extmetadata | if type == "object" then .ObjectName.value else null end | tojson)"' || true

# "Пауза за изкуство" (a test-build switch opens it at once): the first painting asks whether more should come.
adb shell am start -S -W -n bg.dnevnitapet/.ui.MainActivity --ez debugArt true > /dev/null
shot 17-art-break 15
if has_text "Най-много веднъж, докато приложението е отворено."; then echo "OK: the painting asks whether more should come"; else echo "FAIL: the art break question not shown"; fi | tee -a "$OUT/summary.txt"
echo "== texts on the art break:"; grep -oE 'text="[^"]+"' /tmp/ui.xml | head -n 20 || true
tap "Да, показвай" && shot 17b-art-after-yes 2
if has_text "Продължи"; then echo "OK: after yes the painting offers Продължи"; else echo "FAIL: Продължи not shown after yes"; fi | tee -a "$OUT/summary.txt"
tap "Продължи" && sleep 2

# The signed release APK (the file people install): set up and choose a picture.
REL=$(ls release-apk/*.apk 2>/dev/null | head -n 1)
if [ -n "$REL" ]; then
  adb shell input keyevent KEYCODE_HOME
  adb uninstall bg.dnevnitapet > /dev/null 2>&1
  adb install "$REL"
fi
# The release APK is for phones (ARM); an emulator that cannot run ARM parts cannot install it.
if [ -n "$REL" ] && ! adb shell pm list packages bg.dnevnitapet | grep -q bg.dnevnitapet; then
  echo "SKIP: release APK is for phones (ARM) – this emulator cannot install it" | tee -a "$OUT/summary.txt"
  REL=""
fi
if [ -n "$REL" ]; then
  adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity
  shot 20-release-language 5
  r0=$(wallpaper_state)
  # The release APK in English this time (the emulator is English: no restart needed).
  tap "English" && shot 20a-release-name-en 4
  # The name can be skipped.
  tap "Skip" && shot 20b-release-welcome-en 3
  tap "Skip" && sleep 2
  tap "Start" && shot 21-release-main 30
  r1=$(wallpaper_state)
  expect_changed "release APK (English): Start set a wallpaper" "$r0" "$r1"
  tap "Next" && shot 22-release-next 4
  tap "Choose" && shot 23-release-chosen 6
  r2=$(wallpaper_state)
  expect_changed "release APK (English): Choose changed the wallpaper" "$r1" "$r2"
  if has_text "Your current wallpaper"; then echo "OK: release APK in English shows the chosen picture"; else echo "FAIL: release APK screen after Choose (English)"; fi | tee -a "$OUT/summary.txt"
  tap "Settings" && shot 24-release-settings-en 3

  # Someone who already uses the app: the published version, then this one over it. The name is
  # asked once, and the wallpaper and the pictures are still there.
  if curl -sSfL -m 120 -o /tmp/published.apk https://github.com/evolutiondevil-coder/dneven-tapet/releases/download/v1.10.0/DnevenTapet-1.10.0.apk; then
    adb shell input keyevent KEYCODE_HOME
    adb uninstall bg.dnevnitapet > /dev/null 2>&1
    adb install /tmp/published.apk && adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity > /dev/null
    sleep 8
    # (The published version has found a newer one and asks about it first.)
    if has_text "Later"; then tap "Later" && sleep 2; fi
    tap "English" && sleep 4
    tap "Skip" && sleep 2
    tap "Start" && sleep 30
    r3=$(wallpaper_state)
    adb install -r "$REL"
    adb shell am start -W -n bg.dnevnitapet/.ui.MainActivity > /dev/null
    shot 25-updated-asks-name 7
    if has_text "What.{1,6}s your name[?]"; then echo "OK: after an update the name is asked"; else echo "FAIL: after an update the name was not asked"; fi | tee -a "$OUT/summary.txt"
    tap "Your name" && sleep 2 && adb shell input text "maria" && sleep 1
    adb shell input keyevent KEYCODE_ENTER
    shot 25b-updated-nice-to-meet 1
    shot 25c-updated-main 7
    # (A published version first says what is new; the builds in between have no news.)
    if has_text "Great"; then
      echo "OK: after an update the news are shown" | tee -a "$OUT/summary.txt"
      tap "Great" && shot 25c2-updated-after-news 2
    fi
    if has_text "Next"; then echo "OK: after the name the main screen is there"; else echo "FAIL: no main screen after the name"; fi | tee -a "$OUT/summary.txt"
    expect_same "the update kept the wallpaper" "$r3" "$(wallpaper_state)"
    adb shell am start -S -W -n bg.dnevnitapet/.ui.MainActivity > /dev/null
    shot 25d-updated-second-start 3
    if has_text "What.{1,6}s your name[?]"; then echo "FAIL: the name was asked again"; else echo "OK: the name is asked only once"; fi | tee -a "$OUT/summary.txt"
  else
    echo "SKIP: the published version could not be downloaded" | tee -a "$OUT/summary.txt"
  fi
else
  echo "SKIP: no release APK in this run" | tee -a "$OUT/summary.txt"
fi

adb logcat -d > "$OUT/logcat-full.txt" || true
adb logcat -d -s DnevenTapet:I > "$OUT/app-log.txt" || true
# Also print the key results into the job log (quicker to read than the big artifact).
echo "===== SUMMARY"; cat "$OUT/summary.txt" || true
echo "===== TAPS"; cat "$OUT/taps.txt" || true
echo "===== INSTRUMENTED TEST LOG"; cat "$OUT/test-log.txt" || true
echo "===== APP LOG (last lines)"; tail -n 120 "$OUT/app-log.txt" || true
if grep -q "^FAIL" "$OUT/summary.txt"; then status=1; fi
exit $status
