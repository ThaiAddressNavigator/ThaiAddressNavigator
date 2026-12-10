package com.thaiaddress.navigator.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Coordinate status. Important policy:
 * - NO_COORDINATE: no coordinate recorded.
 * - APPROXIMATE: approximate only (must not be presented as an exact house location).
 * - FIELD_VERIFIED: captured/confirmed in the field.
 *
 * Do NOT use village-centroid coordinates as a per-house coordinate.
 */
enum class CoordinateStatus {
    NO_COORDINATE,
    APPROXIMATE,
    FIELD_VERIFIED
}

@Entity(
    tableName = "addresses",
    indices = [
        Index(value = ["houseNumber", "subdistrict", "district", "province"]),
        Index(value = ["province", "district", "subdistrict"])
    ]
)
data class AddressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val houseNumber: String,
    val moo: String? = null,            // หมู่ (optional)
    val village: String? = null,        // ชื่อหมู่บ้าน/ชุมชน (optional)
    val road: String? = null,
    val subdistrict: String,            // ตำบล/แขวง
    val district: String,               // อำเภอ/เขต
    val province: String,               // จังหวัด
    val postalCode: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordinateStatus: CoordinateStatus = CoordinateStatus.NO_COORDINATE,
    val coordinateAccuracyM: Float? = null,   // meters, from GPS when captured
    val coordinateSource: String? = null,      // e.g. "FIELD_GPS", "IMPORTED_APPROX"
    val photoUri: String? = null,              // local URI (FileProvider / internal storage)
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "coordinate_history")
data class CoordinateHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val addressId: Long,
    val oldLatitude: Double?,
    val oldLongitude: Double?,
    val oldStatus: CoordinateStatus?,
    val newLatitude: Double?,
    val newLongitude: Double?,
    val newStatus: CoordinateStatus,
    val accuracyM: Float? = null,
    val source: String? = null,           // FIELD_GPS / IMPORT / MANUAL_APPROX
    val note: String? = null,
    val changedAt: Long = System.currentTimeMillis()
)
