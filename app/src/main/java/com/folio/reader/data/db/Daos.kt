package com.folio.reader.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAll(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Query("UPDATE documents SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromDocuments(folderId: String)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteByIdRaw(folderId: String)

    @Transaction
    suspend fun deleteFolderSafely(folderId: String) {
        clearFolderFromDocuments(folderId)
        deleteByIdRaw(folderId)
    }

    @Query("DELETE FROM folders")
    suspend fun deleteAll()
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<VaultDocumentEntity>>

    @Query("SELECT * FROM documents")
    suspend fun getAll(): List<VaultDocumentEntity>

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun count(): Int

    @Query("SELECT * FROM documents WHERE id = :documentId LIMIT 1")
    suspend fun getById(documentId: String): VaultDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(document: VaultDocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(documents: List<VaultDocumentEntity>)

    @Query(
        "UPDATE documents SET scrollProgress = :progress, scrollOffsetPx = :offsetPx, lastOpenedAtEpochMs = :openedAtMs WHERE id = :documentId",
    )
    suspend fun updateScrollState(
        documentId: String,
        progress: Float,
        offsetPx: Int,
        openedAtMs: Long,
    )

    @Query("UPDATE documents SET isFavorite = :favorite, updatedAtEpochMs = :updatedAtMs WHERE id = :documentId")
    suspend fun updateFavorite(documentId: String, favorite: Boolean, updatedAtMs: Long)

    @Query("UPDATE documents SET folderId = :folderId, updatedAtEpochMs = :updatedAtMs WHERE id = :documentId")
    suspend fun moveToFolder(documentId: String, folderId: String?, updatedAtMs: Long)

    @Query("UPDATE documents SET tagsJson = :tagsJson, updatedAtEpochMs = :updatedAtMs WHERE id = :documentId")
    suspend fun updateTags(documentId: String, tagsJson: String, updatedAtMs: Long)

    @Query("DELETE FROM documents WHERE id = :documentId")
    suspend fun deleteById(documentId: String)

    @Query("DELETE FROM documents")
    suspend fun deleteAll()
}

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM annotations ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations WHERE documentId = :documentId ORDER BY createdAtEpochMs DESC")
    fun observeForDocument(documentId: String): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations")
    suspend fun getAll(): List<AnnotationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(annotation: AnnotationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(annotations: List<AnnotationEntity>)

    @Query("DELETE FROM annotations WHERE id = :annotationId")
    suspend fun deleteById(annotationId: String)

    @Query("DELETE FROM annotations")
    suspend fun deleteAll()
}
