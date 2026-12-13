# Release Build

แอปใช้ `versionCode` และ `versionName` ใน `app/build.gradle.kts`
ปัจจุบัน: `versionCode = 2`, `versionName = "0.2.0"`

## 1. สร้าง keystore (ครั้งแรกเท่านั้น)

เก็บไฟล์ keystore ไว้นอกโฟลเดอร์โปรเจกต์หรือในที่ที่ปลอดภัย **ห้าม commit**

```bash
keytool -genkeypair -v \
  -keystore ~/keys/thaiaddress-release.jks \
  -alias thaiaddress \
  -keyalg RSA -keysize 2048 -validity 10000
```

สำรอง keystore และรหัสผ่านไว้หลายที่ หากหายจะอัปเดตแอปที่ติดตั้งอยู่ไม่ได้

## 2. ตั้งค่า signing

สร้างไฟล์ `keystore.properties` ที่ root ของโปรเจกต์ (ถูก ignore โดย git):

```properties
storeFile=/home/you/keys/thaiaddress-release.jks
storePassword=********
keyAlias=thaiaddress
keyPassword=********
```

ดูตัวอย่างที่ `keystore.properties.example`

## 3. Build

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

ผลลัพธ์:

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release (มี signing): `app/build/outputs/apk/release/app-release.apk`
- Release (ไม่มี signing): `app/build/outputs/apk/release/app-release-unsigned.apk`

ตรวจลายเซ็น:

```bash
$ANDROID_HOME/build-tools/34.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

## 4. CI (ไม่บังคับ)

Workflow `android-debug.yml` สร้าง debug APK อยู่แล้ว
หากต้องการ release อัตโนมัติ ให้เพิ่ม secrets ใน GitHub:

- `KEYSTORE_BASE64` — ไฟล์ `.jks` เข้ารหัส base64
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

แล้วสร้าง workflow ที่ decode keystore และเขียน `keystore.properties` ก่อน `assembleRelease`
**อย่าเก็บ keystore หรือรหัสผ่านใน repository**

## 5. ก่อนแจก

- [ ] อัปเดต `versionCode` (ต้องมากกว่ารุ่นก่อน) และ `versionName`
- [ ] รัน `testDebugUnitTest` ผ่าน
- [ ] ทดสอบติดตั้งทับรุ่นเดิม และเปิด-ปิดแอปโดยข้อมูลเดิมยังอยู่
- [ ] ตรวจ APK ด้วย `apksigner verify`
- [ ] เก็บ APK, mapping/proguard (ถ้าเปิด minify), และบันทึกการเปลี่ยนแปลง
