#!/data/data/com.termux/files/usr/bin/sh
set -e
cd ~/XzrexG
M=app/src/main/java/com/xzrex/c
cp $M/Ads.java ~/Ads.java.bak 2>/dev/null || true
sed -i '/^[[:space:]]*askShizuku();/d' $M/MainActivity.java
grep -q "FloatSettingsCard.build" $M/SettingsPage.java || sed -i 's/^\([[:space:]]*\)add(basicCard());/&\n\1add(FloatSettingsCard.build(a, this::render));/' $M/SettingsPage.java
grep -n "askShizuku\|FloatSettingsCard" $M/MainActivity.java $M/SettingsPage.java
echo OK
