package com.example.data

import android.content.Context

class AppContainer(context: Context) {
    val database: RentLedgerDatabase = RentLedgerDatabase.getInstance(context)
    val repository: RentLedgerRepository = RentLedgerRepository(database)
}
