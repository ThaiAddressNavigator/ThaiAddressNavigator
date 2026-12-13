package com.thaiaddress.navigator.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AddressDao {
    @Query(
        """
        SELECT * FROM addresses
        WHERE (:q = '' OR houseNumber LIKE '%' || :q || '%' OR village LIKE '%' || :q || '%' OR road LIKE '%' || :q || '%')
          AND (:subdistrict = '' OR subdistrict LIKE '%' || :subdistrict || '%')
          AND (:district = '' OR district LIKE '%' || :district || '%')
          AND (:province = '' OR province LIKE '%' || :province || '%')
        ORDER BY 
          CASE coordinateStatus 
            WHEN 'FIELD_VERIFIED' THEN 0 
            WHEN 'APPROXIMATE' THEN 1 
            ELSE 2 END,
          province, district, subdistrict, houseNumber
        LIMIT :limit
        """
    )
    fun search(
        q: String,
        subdistrict: String,
        district: String,
        province: String,
        limit: Int = 200
    ): Flow<List<AddressEntity>>

    @Query(
        """
        SELECT DISTINCT province FROM addresses
        WHERE province != ''
          AND (:q = '' OR province LIKE '%' || :q || '%')
        ORDER BY province
        """
    )
    fun observeProvinces(q: String): Flow<List<String>>

    @Query(
        """
        SELECT DISTINCT district FROM addresses
        WHERE district != ''
          AND (:province = '' OR province LIKE '%' || :province || '%')
          AND (:q = '' OR district LIKE '%' || :q || '%')
        ORDER BY district
        """
    )
    fun observeDistricts(province: String, q: String): Flow<List<String>>

    @Query(
        """
        SELECT DISTINCT subdistrict FROM addresses
        WHERE subdistrict != ''
          AND (:province = '' OR province LIKE '%' || :province || '%')
          AND (:district = '' OR district LIKE '%' || :district || '%')
          AND (:q = '' OR subdistrict LIKE '%' || :q || '%')
        ORDER BY subdistrict
        """
    )
    fun observeSubdistricts(province: String, district: String, q: String): Flow<List<String>>

    @Query("SELECT * FROM addresses WHERE id = :id")
    fun observeById(id: Long): Flow<AddressEntity?>

    @Query("SELECT * FROM addresses WHERE id = :id")
    suspend fun getById(id: Long): AddressEntity?

    @Query("SELECT COUNT(*) FROM addresses")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AddressEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AddressEntity): Long

    @Update
    suspend fun update(item: AddressEntity)

    @Query("DELETE FROM addresses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM coordinate_history WHERE addressId = :addressId")
    suspend fun deleteHistoryForAddress(addressId: Long)

    @Transaction
    suspend fun deleteAddressWithHistory(id: Long) {
        deleteHistoryForAddress(id)
        deleteById(id)
    }
}

@Dao
interface CoordinateHistoryDao {
    @Query("SELECT * FROM coordinate_history WHERE addressId = :addressId ORDER BY changedAt DESC")
    fun observeForAddress(addressId: Long): Flow<List<CoordinateHistoryEntity>>

    @Insert
    suspend fun insert(item: CoordinateHistoryEntity)

    @Query("SELECT COUNT(*) FROM coordinate_history WHERE addressId = :addressId")
    suspend fun countForAddress(addressId: Long): Int
}
