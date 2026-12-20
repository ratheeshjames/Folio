package com.folio.reader.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FolderEntity::class,
        VaultDocumentEntity::class,
        AnnotationEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class FolioDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun documentDao(): DocumentDao
    abstract fun annotationDao(): AnnotationDao

    companion object {
        private const val DATABASE_NAME = "folio_vault.db"

        @Volatile
        private var instance: FolioDatabase? = null

        fun getInstance(context: Context): FolioDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FolioDatabase::class.java,
                    DATABASE_NAME,
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
