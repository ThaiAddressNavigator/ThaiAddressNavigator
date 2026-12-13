package com.thaiaddress.navigator.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
// Conscrypt ships only x86_64 natives; disable it so tests also start on ARM.
@ConscryptMode(ConscryptMode.Mode.OFF)
class AddressDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var addressDao: AddressDao
    private lateinit var historyDao: CoordinateHistoryDao

    @Before
    fun setUp() {
        // Robolectric's SQLite runtime ships natives for x86_64 only. On ARM hosts
        // (e.g. some CI runners) skip these tests instead of failing the build.
        val arch = System.getProperty("os.arch").orEmpty()
        Assume.assumeTrue(
            "Robolectric SQLite needs x86_64, host is $arch",
            arch in setOf("x86_64", "amd64")
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        addressDao = db.addressDao()
        historyDao = db.historyDao()
    }

    @After
    fun tearDown() {
        if (this::db.isInitialized) db.close()
    }

    private fun address(
        houseNumber: String,
        subdistrict: String = "คูหาสวรรค์",
        district: String = "เมืองพัทลุง",
        province: String = "พัทลุง",
        village: String? = null,
        road: String? = null,
        status: CoordinateStatus = CoordinateStatus.NO_COORDINATE
    ) = AddressEntity(
        houseNumber = houseNumber,
        village = village,
        road = road,
        subdistrict = subdistrict,
        district = district,
        province = province,
        coordinateStatus = status
    )

    @Test
    fun `search filters by province district and subdistrict`() = runTest {
        addressDao.insertAll(
            listOf(
                address("1"),
                address("2", subdistrict = "ลำปำ"),
                address("3", district = "เขาชัยสน", subdistrict = "เขาเจียก"),
                address("4", province = "สงขลา", district = "เมืองสงขลา", subdistrict = "บ่อยาง")
            )
        )

        val inPhatthalung = addressDao.search("", "", "", "พัทลุง").first()
        assertEquals(3, inPhatthalung.size)

        val inMueang = addressDao.search("", "", "เมืองพัทลุง", "พัทลุง").first()
        assertEquals(2, inMueang.size)

        val inLampa = addressDao.search("", "ลำปำ", "", "พัทลุง").first()
        assertEquals(1, inLampa.size)
        assertEquals("2", inLampa.single().houseNumber)
    }

    @Test
    fun `search text matches house number village or road`() = runTest {
        addressDao.insertAll(
            listOf(
                address("12/3", village = "บ้านตัวอย่าง", road = "ถนนราชดำเนิน"),
                address("45", village = "บ้านลำปำ", road = "ถนนราเมศวร์")
            )
        )

        assertEquals("12/3", addressDao.search("12", "", "", "").first().single().houseNumber)
        assertEquals(1, addressDao.search("ลำปำ", "", "", "").first().size)
        assertEquals(1, addressDao.search("ราเมศวร์", "", "", "").first().size)
        assertTrue(addressDao.search("ไม่มีอยู่จริง", "", "", "").first().isEmpty())
    }

    @Test
    fun `filter choices come from actual rows`() = runTest {
        addressDao.insertAll(
            listOf(
                address("1"),
                address("2"),
                address("3", district = "เขาชัยสน", subdistrict = "เขาเจียก"),
                address("4", province = "สงขลา", district = "เมืองสงขลา", subdistrict = "บ่อยาง")
            )
        )

        assertEquals(listOf("สงขลา", "พัทลุง").sorted(), addressDao.observeProvinces("").first().sorted())
        assertEquals(listOf("เขาชัยสน", "เมืองพัทลุง"), addressDao.observeDistricts("พัทลุง", "").first())
        assertEquals(listOf("คูหาสวรรค์"), addressDao.observeSubdistricts("พัทลุง", "เมืองพัทลุง", "").first())
    }

    @Test
    fun `delete removes the address and its coordinate history`() = runTest {
        val id = addressDao.insert(address("99", status = CoordinateStatus.FIELD_VERIFIED))
        historyDao.insert(
            CoordinateHistoryEntity(
                addressId = id,
                oldLatitude = null,
                oldLongitude = null,
                oldStatus = CoordinateStatus.NO_COORDINATE,
                newLatitude = 7.55,
                newLongitude = 100.12,
                newStatus = CoordinateStatus.FIELD_VERIFIED,
                source = "FIELD_GPS"
            )
        )
        assertEquals(1, historyDao.countForAddress(id))

        addressDao.deleteAddressWithHistory(id)

        assertNull(addressDao.getById(id))
        assertEquals(0, historyDao.countForAddress(id))
    }

    @Test
    fun `search orders field verified rows before rows without coordinates`() = runTest {
        addressDao.insertAll(
            listOf(
                address("1"),
                address("2", status = CoordinateStatus.APPROXIMATE),
                address("3", status = CoordinateStatus.FIELD_VERIFIED)
            )
        )

        val ordered = addressDao.search("", "", "", "พัทลุง").first()
        assertEquals(
            listOf(
                CoordinateStatus.FIELD_VERIFIED,
                CoordinateStatus.APPROXIMATE,
                CoordinateStatus.NO_COORDINATE
            ),
            ordered.map { it.coordinateStatus }
        )
    }
}
