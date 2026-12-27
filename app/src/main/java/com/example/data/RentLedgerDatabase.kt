package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PropertyEntity::class,
        UnitEntity::class,
        TenantLeaseEntity::class,
        RentPaymentEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class RentLedgerDatabase : RoomDatabase() {
    abstract fun rentLedgerDao(): RentLedgerDao

    companion object {
        @Volatile
        private var INSTANCE: RentLedgerDatabase? = null

        fun getInstance(context: Context): RentLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RentLedgerDatabase::class.java,
                    "rent_ledger.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
