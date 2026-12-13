package com.thaiaddress.navigator.data

import kotlinx.coroutines.flow.Flow

class AddressRepository(
    private val addressDao: AddressDao,
    private val historyDao: CoordinateHistoryDao
) {
    fun search(q: String, subdistrict: String, district: String, province: String): Flow<List<AddressEntity>> =
        addressDao.search(q.trim(), subdistrict.trim(), district.trim(), province.trim())

    fun observeProvinces(q: String): Flow<List<String>> = addressDao.observeProvinces(q.trim())

    fun observeDistricts(province: String, q: String): Flow<List<String>> =
        addressDao.observeDistricts(province.trim(), q.trim())

    fun observeSubdistricts(province: String, district: String, q: String): Flow<List<String>> =
        addressDao.observeSubdistricts(province.trim(), district.trim(), q.trim())

    fun observeAddress(id: Long): Flow<AddressEntity?> = addressDao.observeById(id)
    fun observeHistory(addressId: Long): Flow<List<CoordinateHistoryEntity>> = historyDao.observeForAddress(addressId)

    suspend fun getById(id: Long): AddressEntity? = addressDao.getById(id)

    suspend fun addAddress(item: AddressEntity): Long = addressDao.insert(item)
    suspend fun updateAddress(item: AddressEntity) = addressDao.update(item.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteAddress(id: Long) = addressDao.deleteAddressWithHistory(id)

    suspend fun importAddresses(items: List<AddressEntity>) {
        // Insert as new records. Caller is responsible for validating/flagging coordinate status.
        addressDao.insertAll(items.map { it.copy(createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()) })
    }

    suspend fun updateCoordinate(
        addressId: Long,
        newLat: Double?,
        newLng: Double?,
        newStatus: CoordinateStatus,
        accuracyM: Float?,
        source: String,
        note: String?
    ) {
        val current = addressDao.getById(addressId) ?: return
        val history = CoordinateHistoryEntity(
            addressId = addressId,
            oldLatitude = current.latitude,
            oldLongitude = current.longitude,
            oldStatus = current.coordinateStatus,
            newLatitude = newLat,
            newLongitude = newLng,
            newStatus = newStatus,
            accuracyM = accuracyM,
            source = source,
            note = note
        )
        historyDao.insert(history)
        addressDao.update(
            current.copy(
                latitude = newLat,
                longitude = newLng,
                coordinateStatus = newStatus,
                coordinateAccuracyM = accuracyM,
                coordinateSource = source,
                // Keep the address note intact; coordinate-change notes are stored in history.
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updatePhoto(addressId: Long, photoUri: String) {
        val current = addressDao.getById(addressId) ?: return
        addressDao.update(current.copy(photoUri = photoUri, updatedAt = System.currentTimeMillis()))
    }
}
