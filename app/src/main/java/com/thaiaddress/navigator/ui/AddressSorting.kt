package com.thaiaddress.navigator.ui

import com.thaiaddress.navigator.data.AddressEntity

enum class SortOption(val label: String) {
    AREA("ตามพื้นที่"),
    HOUSE_NUMBER("บ้านเลขที่"),
    RECENT("อัปเดตล่าสุด")
}

/**
 * Numeric prefix of a house number so "2" sorts before "10".
 * Non-numeric values go last.
 */
internal fun houseNumberKey(houseNumber: String): Long =
    houseNumber.takeWhile { it.isDigit() }.toLongOrNull() ?: Long.MAX_VALUE

internal fun sortAddresses(items: List<AddressEntity>, sort: SortOption): List<AddressEntity> {
    val comparator: Comparator<AddressEntity> = when (sort) {
        SortOption.AREA -> compareBy<AddressEntity> { it.province }
            .thenBy { it.district }
            .thenBy { it.subdistrict }
            .thenBy { houseNumberKey(it.houseNumber) }
            .thenBy { it.houseNumber }
        SortOption.HOUSE_NUMBER -> compareBy<AddressEntity> { houseNumberKey(it.houseNumber) }
            .thenBy { it.houseNumber }
            .thenBy { it.subdistrict }
            .thenBy { it.district }
        SortOption.RECENT -> compareByDescending<AddressEntity> { it.updatedAt }
    }
    return items.sortedWith(comparator)
}
