package com.thaiaddress.navigator.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thaiaddress.navigator.data.AddressEntity
import com.thaiaddress.navigator.data.AddressRepository
import com.thaiaddress.navigator.data.CoordinateHistoryEntity
import com.thaiaddress.navigator.data.CoordinateStatus
import com.thaiaddress.navigator.importer.AddressImporter
import com.thaiaddress.navigator.importer.ImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SearchFilters(
    val query: String = "",
    val subdistrict: String = "",
    val district: String = "",
    val province: String = "พัทลุง", // default to project scope
    val sort: SortOption = SortOption.AREA
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(private val repo: AddressRepository) : ViewModel() {
    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters

    val results: StateFlow<List<AddressEntity>> = _filters
        .flatMapLatest { f ->
            repo.search(f.query, f.subdistrict, f.district, f.province)
                .map { items -> sortAddresses(items, f.sort) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val provinces: StateFlow<List<String>> = _filters
        .map { it.province }
        .distinctUntilChanged()
        .flatMapLatest { repo.observeProvinces(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val districts: StateFlow<List<String>> = _filters
        .map { it.province to it.district }
        .distinctUntilChanged()
        .flatMapLatest { (province, district) -> repo.observeDistricts(province, district) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subdistricts: StateFlow<List<String>> = _filters
        .map { Triple(it.province, it.district, it.subdistrict) }
        .distinctUntilChanged()
        .flatMapLatest { (province, district, subdistrict) ->
            repo.observeSubdistricts(province, district, subdistrict)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _importResult = MutableStateFlow<ImportResult?>(null)
    val importResult: StateFlow<ImportResult?> = _importResult

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    fun updateFilters(update: (SearchFilters) -> SearchFilters) {
        _filters.value = update(_filters.value)
    }

    fun resetFilters() {
        _filters.value = SearchFilters(sort = _filters.value.sort)
    }

    fun clearMessage() { _message.value = null }
    fun clearImportResult() { _importResult.value = null }
    fun showMessage(text: String) { _message.value = text }

    fun observeAddress(id: Long) = repo.observeAddress(id)
    fun observeHistory(id: Long) = repo.observeHistory(id)

    fun importFile(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { AddressImporter.import(context, uri) }
                    .getOrElse { ImportResult(emptyList(), 0, listOf("Import failed: ${it.message}")) }
            }
            if (result.imported.isNotEmpty()) {
                withContext(Dispatchers.IO) { repo.importAddresses(result.imported) }
            }
            _importResult.value = result
            _message.value = "นำเข้า ${result.imported.size} รายการ, ข้าม ${result.skipped} รายการ"
        }
    }

    fun saveFieldCoordinate(
        addressId: Long,
        lat: Double,
        lng: Double,
        accuracyM: Float?,
        note: String?
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.updateCoordinate(
                    addressId = addressId,
                    newLat = lat,
                    newLng = lng,
                    newStatus = CoordinateStatus.FIELD_VERIFIED,
                    accuracyM = accuracyM,
                    source = "FIELD_GPS",
                    note = note?.ifBlank { null }
                )
            }
            _message.value = "บันทึกพิกัดภาคสนามแล้ว (ความแม่นยำ ${accuracyM?.let { "%.1f m".format(it) } ?: "ไม่ทราบ"})"
        }
    }

    fun saveApproxCoordinate(addressId: Long, lat: Double, lng: Double, note: String?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.updateCoordinate(
                    addressId = addressId,
                    newLat = lat,
                    newLng = lng,
                    newStatus = CoordinateStatus.APPROXIMATE,
                    accuracyM = null,
                    source = "MANUAL_APPROX",
                    note = note?.ifBlank { "พิกัดโดยประมาณ (ห้ามใช้เป็นพิกัดบ้านรายหลังโดยไม่มีการยืนยัน)" }
                )
            }
            _message.value = "บันทึกพิกัดโดยประมาณแล้ว (ไม่ใช่พิกัดบ้านที่ยืนยัน)"
        }
    }

    fun clearCoordinate(addressId: Long, note: String?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.updateCoordinate(
                    addressId = addressId,
                    newLat = null,
                    newLng = null,
                    newStatus = CoordinateStatus.NO_COORDINATE,
                    accuracyM = null,
                    source = "MANUAL_CLEAR",
                    note = note?.ifBlank { "ล้างพิกัด" }
                )
            }
            _message.value = "ล้างพิกัดแล้ว"
        }
    }

    fun savePhoto(addressId: Long, photoUri: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.updatePhoto(addressId, photoUri) }
            _message.value = "บันทึกรูปภาพแล้ว"
        }
    }

    fun addAddress(
        houseNumber: String,
        moo: String?,
        village: String?,
        road: String?,
        subdistrict: String,
        district: String,
        province: String,
        postalCode: String?,
        notes: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            if (houseNumber.isBlank() || subdistrict.isBlank() || district.isBlank() || province.isBlank()) {
                _message.value = "กรุณากรอกบ้านเลขที่ ตำบล อำเภอ จังหวัด"
                return@launch
            }
            withContext(Dispatchers.IO) {
                repo.addAddress(
                    AddressEntity(
                        houseNumber = houseNumber.trim(),
                        moo = moo?.trim()?.ifBlank { null },
                        village = village?.trim()?.ifBlank { null },
                        road = road?.trim()?.ifBlank { null },
                        subdistrict = subdistrict.trim(),
                        district = district.trim(),
                        province = province.trim(),
                        postalCode = postalCode?.trim()?.ifBlank { null },
                        coordinateStatus = CoordinateStatus.NO_COORDINATE,
                        notes = notes?.trim()?.ifBlank { null }
                    )
                )
            }
            _message.value = "เพิ่มรายการที่อยู่แล้ว"
            onSuccess()
        }
    }

    fun updateAddress(
        addressId: Long,
        houseNumber: String,
        moo: String?,
        village: String?,
        road: String?,
        subdistrict: String,
        district: String,
        province: String,
        postalCode: String?,
        notes: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            if (houseNumber.isBlank() || subdistrict.isBlank() || district.isBlank() || province.isBlank()) {
                _message.value = "กรุณากรอกบ้านเลขที่ ตำบล อำเภอ จังหวัด"
                return@launch
            }
            val current = withContext(Dispatchers.IO) { repo.getById(addressId) }
            if (current == null) {
                _message.value = "ไม่พบรายการที่จะแก้ไข"
                return@launch
            }
            withContext(Dispatchers.IO) {
                repo.updateAddress(
                    current.copy(
                        houseNumber = houseNumber.trim(),
                        moo = moo?.trim()?.ifBlank { null },
                        village = village?.trim()?.ifBlank { null },
                        road = road?.trim()?.ifBlank { null },
                        subdistrict = subdistrict.trim(),
                        district = district.trim(),
                        province = province.trim(),
                        postalCode = postalCode?.trim()?.ifBlank { null },
                        notes = notes?.trim()?.ifBlank { null }
                    )
                )
            }
            _message.value = "บันทึกการแก้ไขแล้ว"
            onSuccess()
        }
    }

    fun deleteAddress(addressId: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.deleteAddress(addressId) }
            _message.value = "ลบรายการแล้ว"
            onSuccess()
        }
    }

    companion object {
        fun factory(repo: AddressRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(repo) as T
        }
    }
}
