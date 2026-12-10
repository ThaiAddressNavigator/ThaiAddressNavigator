package com.thaiaddress.navigator

import android.app.Application
import com.thaiaddress.navigator.data.AppDatabase
import com.thaiaddress.navigator.data.AddressRepository

class ThaiAddressApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: AddressRepository by lazy {
        AddressRepository(database.addressDao(), database.historyDao())
    }
}
