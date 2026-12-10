package com.thaiaddress.navigator.data

/**
 * Sample/test data for Phatthalung province only.
 * This is NOT real household registry data and contains no claimed per-house coordinates.
 * Coordinates are intentionally left null to avoid asserting a precise house location.
 */
object SampleData {
    fun phatthalungSamples(): List<AddressEntity> = listOf(
        AddressEntity(
            houseNumber = "12/3",
            moo = "1",
            village = "ตัวอย่างชุมชนคูหาสวรรค์",
            road = "ถนนราชดำเนิน",
            subdistrict = "คูหาสวรรค์",
            district = "เมืองพัทลุง",
            province = "พัทลุง",
            postalCode = "93000",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        ),
        AddressEntity(
            houseNumber = "45",
            moo = "2",
            village = "ตัวอย่างชุมชนคูหาสวรรค์",
            road = "ถนนราเมศวร์",
            subdistrict = "คูหาสวรรค์",
            district = "เมืองพัทลุง",
            province = "พัทลุง",
            postalCode = "93000",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        ),
        AddressEntity(
            houseNumber = "88/1",
            moo = "5",
            village = "ตัวอย่างบ้านลำปำ",
            road = null,
            subdistrict = "ลำปำ",
            district = "เมืองพัทลุง",
            province = "พัทลุง",
            postalCode = "93000",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        ),
        AddressEntity(
            houseNumber = "7",
            moo = "3",
            village = "ตัวอย่างบ้านตำนาน",
            road = null,
            subdistrict = "ตำนาน",
            district = "เมืองพัทลุง",
            province = "พัทลุง",
            postalCode = "93000",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        ),
        AddressEntity(
            houseNumber = "99",
            moo = "4",
            village = "ตัวอย่างบ้านเขาเจียก",
            road = null,
            subdistrict = "เขาเจียก",
            district = "เขาชัยสน",
            province = "พัทลุง",
            postalCode = "93130",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        ),
        AddressEntity(
            houseNumber = "15/2",
            moo = "1",
            village = "ตัวอย่างบ้านท่ามิหรำ",
            road = null,
            subdistrict = "ท่ามิหรำ",
            district = "เมืองพัทลุง",
            province = "พัทลุง",
            postalCode = "93000",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        ),
        AddressEntity(
            houseNumber = "21",
            moo = "6",
            village = "ตัวอย่างบ้านนาท่อม",
            road = null,
            subdistrict = "นาท่อม",
            district = "เมืองพัทลุง",
            province = "พัทลุง",
            postalCode = "93000",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        ),
        AddressEntity(
            houseNumber = "33/4",
            moo = "2",
            village = "ตัวอย่างบ้านแม่ขรี",
            road = null,
            subdistrict = "แม่ขรี",
            district = "ตะโหมด",
            province = "พัทลุง",
            postalCode = "93160",
            coordinateStatus = CoordinateStatus.NO_COORDINATE,
            notes = "ข้อมูลทดสอบ (ไม่ใช่ทะเบียนบ้านจริง)"
        )
    )
}
