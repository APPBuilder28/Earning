package com.example

import android.app.Application
import com.example.data.local.CabLedgerDatabase
import com.example.data.prefs.AppPreferences
import com.example.data.repository.CabLedgerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CabLedgerApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var preferences: AppPreferences
        private set

    lateinit var repository: CabLedgerRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        repository = CabLedgerRepository(
            context = this,
            databaseProvider = { CabLedgerDatabase.getInstance(this) }
        )

        appScope.launch {
            // Keep app blank on first launch; only initialize £0.00 recurring cost config rows.
            repository.ensureDefaultRecurringCosts()
        }
    }

    fun closeDatabaseForRestore() {
        CabLedgerDatabase.closeAndClearInstance()
    }
}
