package com.thaiaddress.navigator.importer

import com.thaiaddress.navigator.data.CoordinateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressImporterCsvTest {

    private val header =
        "houseNumber,moo,village,road,subdistrict,district,province,postalCode,latitude,longitude,status,notes"

    @Test
    fun `imports thai headers with BOM and quoted commas`() {
        val result = AddressImporter.importCsvLines(
            listOf(
                "\uFEFF$header",
                "12/3,1,\"ชุมชน, กลาง\",ถนนราชดำเนิน,คูหาสวรรค์,เมืองพัทลุง,พัทลุง,93000,,,NO_COORDINATE,ทดสอบ"
            )
        )

        assertEquals(0, result.skipped)
        assertEquals(1, result.imported.size)
        val row = result.imported.single()
        assertEquals("12/3", row.houseNumber)
        assertEquals("ชุมชน, กลาง", row.village)
        assertEquals("คูหาสวรรค์", row.subdistrict)
        assertEquals(CoordinateStatus.NO_COORDINATE, row.coordinateStatus)
        assertNull(row.latitude)
    }

    @Test
    fun `coordinates without verified status are imported as approximate only`() {
        val result = AddressImporter.importCsvLines(
            listOf(header, "1,,,,A,D,P,,7.556,100.123,,")
        )

        val row = result.imported.single()
        assertEquals(CoordinateStatus.APPROXIMATE, row.coordinateStatus)
        assertEquals("IMPORTED_APPROX", row.coordinateSource)
        assertEquals(7.556, row.latitude!!, 0.000001)
    }

    @Test
    fun `explicit field verified status keeps verified coordinates`() {
        val result = AddressImporter.importCsvLines(
            listOf(header, "1,,,,A,D,P,,7.556,100.123,FIELD_VERIFIED,")
        )

        val row = result.imported.single()
        assertEquals(CoordinateStatus.FIELD_VERIFIED, row.coordinateStatus)
        assertEquals("IMPORTED_VERIFIED", row.coordinateSource)
    }

    @Test
    fun `explicit no coordinate status drops provided coordinates`() {
        val result = AddressImporter.importCsvLines(
            listOf(header, "1,,,,A,D,P,,7.556,100.123,NO_COORDINATE,")
        )

        val row = result.imported.single()
        assertEquals(CoordinateStatus.NO_COORDINATE, row.coordinateStatus)
        assertNull(row.latitude)
        assertNull(row.longitude)
    }

    @Test
    fun `one missing coordinate is never stored`() {
        val result = AddressImporter.importCsvLines(
            listOf(header, "1,,,,A,D,P,,7.556,,,")
        )

        val row = result.imported.single()
        assertEquals(CoordinateStatus.NO_COORDINATE, row.coordinateStatus)
        assertNull(row.latitude)
        assertNull(row.longitude)
    }

    @Test
    fun `out of range coordinates are dropped`() {
        val result = AddressImporter.importCsvLines(
            listOf(header, "1,,,,A,D,P,,190.0,100.0,,")
        )

        val row = result.imported.single()
        assertEquals(CoordinateStatus.NO_COORDINATE, row.coordinateStatus)
        assertNull(row.latitude)
    }

    @Test
    fun `rows missing required fields are skipped with row numbers`() {
        val result = AddressImporter.importCsvLines(
            listOf(
                header,
                "1,,,,A,,P,,,,",
                "2,,,,A,D,,,,",
                ",,,,A,D,P,,,,",
                "3,,,,A,D,P,,,," // house number, subdistrict, district, province complete
            )
        )

        assertEquals(3, result.skipped)
        assertEquals(3, result.errors.size)
        assertEquals(1, result.imported.size)
        assertTrue(result.errors[0].contains("Row 2"))
        assertTrue(result.errors[1].contains("Row 3"))
        assertTrue(result.errors[2].contains("Row 4"))
    }

    @Test
    fun `english headers are case insensitive and blank lines are ignored`() {
        val result = AddressImporter.importCsvLines(
            listOf(
                "",
                "HouseNumber,Subdistrict,District,Province",
                "7/1,Tambon,Amphoe,Changwat",
                "   "
            )
        )

        assertEquals(1, result.imported.size)
        assertEquals("7/1", result.imported.single().houseNumber)
    }

    @Test
    fun `header only file imports nothing`() {
        val result = AddressImporter.importCsvLines(listOf(header))
        assertTrue(result.imported.isEmpty())
        assertEquals(0, result.skipped)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun `empty file reports an error`() {
        val result = AddressImporter.importCsvLines(listOf("   ", ""))
        assertTrue(result.imported.isEmpty())
        assertEquals(1, result.errors.size)
    }
}
