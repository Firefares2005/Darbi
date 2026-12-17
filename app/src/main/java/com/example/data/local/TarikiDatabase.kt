package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.models.*

@Database(
    entities = [
        Customer::class,
        Driver::class,
        Delivery::class,
        DeliveryOffer::class,
        DeliveryPackage::class,
        Rating::class,
        CommissionPayment::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TarikiDatabase : RoomDatabase() {
    abstract fun tarikiDao(): TarikiDao

    companion object {
        @Volatile
        private var INSTANCE: TarikiDatabase? = null

        fun getDatabase(context: Context): TarikiDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TarikiDatabase::class.java,
                    "tariki_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
