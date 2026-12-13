# Thai Address Navigator

แอป Android (Kotlin + Jetpack Compose) สำหรับค้นหาที่อยู่/บ้านเลขที่ นำทาง และเก็บพิกัดจากการลงพื้นที่

## สถานะสำคัญ (ความถูกต้องของข้อมูล)
- โปรเจกต์นี้ **ห้าม** ใช้พิกัดตำแหน่งกลางหมู่บ้านมาอ้างว่าเป็นพิกัดบ้านรายหลัง
- โปรเจกต์นี้ **ห้าม** ใช้ทะเบียนบ้านจริงโดยไม่มีสิทธิ์
- ข้อมูลตัวอย่างที่รวมไว้เป็นข้อมูลทดสอบสำหรับจังหวัดพัทลุงเท่านั้น (ไม่ใช่ทะเบียนบ้านจริง)

## สถานะพิกัด
- `NO_COORDINATE` ยังไม่มีพิกัด
- `APPROXIMATE` พิกัดโดยประมาณ (ต้องระบุที่มา/หมายเหตุ) และห้ามสรุปว่าเป็นตำแหน่งบ้านจริง
- `FIELD_VERIFIED` พิกัดยืนยันจากการลงพื้นที่ (มีความแม่นยำ/เวลา/ผู้บันทึกตามที่ระบบเก็บ)

## ฟีเจอร์หลัก
- ค้นหาจาก บ้านเลขที่ ตำบล อำเภอ จังหวัด
- ตัวกรองจังหวัด/อำเภอ/ตำบล แบบเลือกจากรายการที่มีอยู่จริงในฐานข้อมูล (พิมพ์เพื่อกรองได้)
- เรียงลำดับผลลัพธ์: ตามพื้นที่ / บ้านเลขที่ / อัปเดตล่าสุด
- ข้อมูลทดสอบเริ่มต้น (จังหวัดพัทลุง)
- นำเข้า CSV และ Excel (.xlsx) พร้อมดาวน์โหลดเทมเพลต CSV จากในแอป
- รายการบ้าน + รายละเอียด + แก้ไข + ลบ (ลบพร้อมประวัติพิกัด)
- เปิดตำแหน่งบน Google Maps และเริ่มนำทาง
- บันทึกพิกัด GPS จากการลงพื้นที่ (เก็บ accuracy)
- ถ่ายภาพหน้าบ้าน
- ประวัติการแก้ไขพิกัด (coordinate change history)

## Build
ต้องมี: JDK 17+, Android SDK (platform 34, build-tools), และ Gradle/Android Gradle Plugin ที่เข้ากันได้
ตัวอย่าง:
```bash
./gradlew assembleDebug
```

## Tests
```bash
./gradlew testDebugUnitTest
```
ครอบคลุมการเรียงลำดับ, การ parse/นำเข้า CSV (รวมกติกาพิกัด), และ Room DAO ผ่าน Robolectric
หมายเหตุ: Robolectric มี native SQLite เฉพาะ x86_64 บน Linux ดังนั้นชุดทดสอบ Room จะถูกข้ามบนเครื่อง aarch64 (CI ของ GitHub ใช้ x86_64 จึงรันปกติ)

## เอกสาร
- แผนนำเข้าข้อมูลจริงและสิทธิ์การใช้งาน: [`docs/DATA_IMPORT.md`](docs/DATA_IMPORT.md)
- การ build release และ signing: [`docs/RELEASE.md`](docs/RELEASE.md)
- เทมเพลต CSV: [`app/src/main/assets/address_template.csv`](app/src/main/assets/address_template.csv)

## GitHub Actions
- Workflow: `.github/workflows/android-debug.yml`
- Trigger: `workflow_dispatch` และ push ไป `main`/`master`
- เมื่อ build ผ่านจะมี artifact ชื่อ `app-debug-apk` (ไฟล์ `app-debug.apk`)

## หมายเหตุเรื่อง Excel
การนำเข้า `.xlsx` ใช้ไลบรารี Apache POI ในโค้ด (ต้องมี dependency ในสภาพแวดล้อมที่ build ได้)
