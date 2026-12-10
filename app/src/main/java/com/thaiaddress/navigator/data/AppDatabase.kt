package com.thaiaddress.navigator.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [AddressEntity::class, CoordinateHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun addressDao(): AddressDao
    abstract fun historyDao(): CoordinateHistoryDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "thai_address_navigator.db"
                )
                    .addCallback(SeedCallback())
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }

    private class SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            // Seed sample data (Phatthalung only). Use SQL directly to avoid
            // calling AppDatabase.get() during database creation.
            val now = System.currentTimeMillis()
            val samples = SampleData.phatthalungSamples()
            db.beginTransaction()
            try {
                val cursor = db.query("SELECT COUNT(*) FROM addresses")
                val hasRows = cursor.moveToFirst() && cursor.getLong(0) > 0
                cursor.close()
                if (!hasRows) {
                    for (s in samples) {
                        val cv = ContentValues().apply {
                            put("houseNumber", s.houseNumber)
                            put("moo", s.moo)
                            put("village", s.village)
                            put("road", s.road)
                            put("subdistrict", s.subdistrict)
                            put("district", s.district)
                            put("province", s.province)
                            put("postalCode", s.postalCode)
                            put("latitude", s.latitude)
                            put("longitude", s.longitude)
                            put("coordinateStatus", s.coordinateStatus.name)
                            put("coordinateAccuracyM", s.coordinateAccuracyM)
                            put("coordinateSource", s.coordinateSource)
                            put("photoUri", s.photoUri)
                            put("notes", s.notes)
                            put("createdAt", now)
                            put("updatedAt", now)
                        }
                        db.insert("addresses", SQLiteDatabase.CONFLICT_REPLACE, cv)
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }
}
