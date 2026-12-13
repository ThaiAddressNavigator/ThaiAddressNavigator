package com.thaiaddress.navigator.ui

import com.thaiaddress.navigator.data.AddressEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressSortingTest {

    private fun address(
        houseNumber: String,
        subdistrict: String = "A",
        district: String = "D",
        province: String = "P",
        updatedAt: Long = 0L
    ) = AddressEntity(
        houseNumber = houseNumber,
        subdistrict = subdistrict,
        district = district,
        province = province,
        updatedAt = updatedAt
    )

    @Test
    fun `area sort orders house numbers numerically inside the same area`() {
        val items = listOf(address("10"), address("2"), address("1/2"))
        val sorted = sortAddresses(items, SortOption.AREA)
        assertEquals(listOf("1/2", "2", "10"), sorted.map { it.houseNumber })
    }

    @Test
    fun `house number sort is numeric across areas`() {
        val items = listOf(
            address("10", subdistrict = "A"),
            address("2", subdistrict = "Z"),
            address("7", subdistrict = "M")
        )
        val sorted = sortAddresses(items, SortOption.HOUSE_NUMBER)
        assertEquals(listOf("2", "7", "10"), sorted.map { it.houseNumber })
    }

    @Test
    fun `recent sort puts newest update first`() {
        val items = listOf(
            address("1", updatedAt = 100),
            address("2", updatedAt = 300),
            address("3", updatedAt = 200)
        )
        val sorted = sortAddresses(items, SortOption.RECENT)
        assertEquals(listOf("2", "3", "1"), sorted.map { it.houseNumber })
    }

    @Test
    fun `area sort breaks ties by province district and subdistrict`() {
        val items = listOf(
            address("1", subdistrict = "B", district = "D", province = "P"),
            address("1", subdistrict = "A", district = "D", province = "P"),
            address("1", subdistrict = "A", district = "C", province = "P")
        )
        val sorted = sortAddresses(items, SortOption.AREA)
        assertEquals(listOf("C", "D", "D"), sorted.map { it.district })
        assertEquals("A", sorted[0].subdistrict)
    }

    @Test
    fun `house number key reads numeric prefix and puts non numeric values last`() {
        assertEquals(12L, houseNumberKey("12/3"))
        assertEquals(7L, houseNumberKey("7"))
        assertEquals(0L, houseNumberKey("0"))
        assertEquals(Long.MAX_VALUE, houseNumberKey("ก-1"))
        assertEquals(Long.MAX_VALUE, houseNumberKey(""))
        assertTrue(houseNumberKey("2") < houseNumberKey("10"))
    }
}
