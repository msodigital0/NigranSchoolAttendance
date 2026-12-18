#!/bin/sh
# Nigran v3.0 — فائلیں ریپو میں لگانے کی اسکرپٹ
set -e
cd "$HOME/nigran"
J=app/src/main/java/com/nigran/attendance

# پرانی ui / data / notify فولڈر ہٹانا (نئی فائلیں ان کی جگہ لیں گی)
rm -rf "$J/ui" "$J/data" "$J/notify"
cp -r "$HOME/nigran_new/app/." app/
cp "$HOME/nigran_new/firestore.rules" .

# ورژن کا نام
sed -i 's/versionName = "[^"]*"/versionName = "3.0"/' app/build.gradle.kts

# QR بنانے کی لائبریری (ZXing)
grep -q "com.google.zxing:core" app/build.gradle.kts || \
  sed -i 's|^    // Coil|    // QR code generator\n    implementation("com.google.zxing:core:3.5.3")\n\n    // Coil|' app/build.gradle.kts

# SMS کی اجازت
M=app/src/main/AndroidManifest.xml
grep -q "SEND_SMS" "$M" || \
  sed -i 's|<uses-permission android:name="android.permission.CAMERA" />|&\n    <uses-permission android:name="android.permission.SEND_SMS" />\n    <uses-feature android:name="android.hardware.telephony" android:required="false" />|' "$M"

echo "--- جانچ ---"
grep -n "versionName\|zxing" app/build.gradle.kts
grep -n "SEND_SMS\|telephony" "$M"
