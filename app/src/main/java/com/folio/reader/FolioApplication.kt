package com.folio.reader

import android.app.Application
import android.content.Context
import com.folio.reader.data.db.FolioDatabase
import com.folio.reader.data.export.DocumentExportAdapter
import com.folio.reader.data.prefs.PreferencesStore
import com.folio.reader.data.repository.FolioRepository
import com.folio.reader.data.storage.VaultFileStore

/**
 * Application entry point initializing Folio's manual offline dependency container.
 */
class FolioApplication : Application() {

    lateinit var appContainer: FolioAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = FolioAppContainer(this)
    }
}

/**
 * Lightweight manual dependency container for strictly offline storage and repositories.
 */
class FolioAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: FolioDatabase by lazy { FolioDatabase.getInstance(appContext) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(appContext) }
    val fileStore: VaultFileStore by lazy { VaultFileStore(appContext) }
    val exportAdapter: DocumentExportAdapter by lazy { DocumentExportAdapter(appContext) }
    val repository: FolioRepository by lazy {
        FolioRepository(
            context = appContext,
            database = database,
            preferencesStore = preferencesStore,
            fileStore = fileStore,
            exportAdapter = exportAdapter,
        )
    }
}
