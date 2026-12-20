package com.folio.reader.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.folio.reader.domain.model.Annotation
import com.folio.reader.domain.model.AnnotationKind
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.VaultDocument
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val EntityJson = Json { ignoreUnknownKeys = true }

@Entity(
    tableName = "folders",
    indices = [Index(value = ["name"], unique = false)],
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val createdAtEpochMs: Long,
) {
    fun toDomain(): Folder = Folder(
        id = id,
        name = name,
        colorHex = colorHex,
        createdAtEpochMs = createdAtEpochMs,
    )

    companion object {
        fun fromDomain(folder: Folder): FolderEntity = FolderEntity(
            id = folder.id,
            name = folder.name,
            colorHex = folder.colorHex,
            createdAtEpochMs = folder.createdAtEpochMs,
        )
    }
}

@Entity(
    tableName = "documents",
    indices = [Index(value = ["folderId"]), Index(value = ["updatedAtEpochMs"])],
)
data class VaultDocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val folderId: String?,
    val tagsJson: String,
    val relativeSourcePath: String,
    val assetRootPath: String?,
    val isFavorite: Boolean,
    val scrollProgress: Float,
    val scrollOffsetPx: Int,
    val sectionCount: Int,
    val equationCount: Int,
    val lastOpenedAtEpochMs: Long?,
    val updatedAtEpochMs: Long,
    val createdAtEpochMs: Long,
) {
    fun toDomain(): VaultDocument {
        val decodedTags = try {
            EntityJson.decodeFromString<List<String>>(tagsJson)
        } catch (_: Exception) {
            emptyList()
        }
        return VaultDocument(
            id = id,
            title = title,
            folderId = folderId,
            tags = VaultDocument.normalizeTags(decodedTags),
            relativeSourcePath = relativeSourcePath,
            assetRootPath = assetRootPath,
            isFavorite = isFavorite,
            scrollProgress = scrollProgress.coerceIn(0f, 1f),
            scrollOffsetPx = scrollOffsetPx.coerceAtLeast(0),
            sectionCount = sectionCount.coerceAtLeast(0),
            equationCount = equationCount.coerceAtLeast(0),
            lastOpenedAtEpochMs = lastOpenedAtEpochMs,
            updatedAtEpochMs = updatedAtEpochMs,
            createdAtEpochMs = createdAtEpochMs,
        )
    }

    companion object {
        fun fromDomain(doc: VaultDocument): VaultDocumentEntity = VaultDocumentEntity(
            id = doc.id,
            title = doc.title,
            folderId = doc.folderId,
            tagsJson = EntityJson.encodeToString(doc.tags),
            relativeSourcePath = doc.relativeSourcePath,
            assetRootPath = doc.assetRootPath,
            isFavorite = doc.isFavorite,
            scrollProgress = doc.scrollProgress.coerceIn(0f, 1f),
            scrollOffsetPx = doc.scrollOffsetPx.coerceAtLeast(0),
            sectionCount = doc.sectionCount.coerceAtLeast(0),
            equationCount = doc.equationCount.coerceAtLeast(0),
            lastOpenedAtEpochMs = doc.lastOpenedAtEpochMs,
            updatedAtEpochMs = doc.updatedAtEpochMs,
            createdAtEpochMs = doc.createdAtEpochMs,
        )
    }
}

@Entity(
    tableName = "annotations",
    foreignKeys = [
        ForeignKey(
            entity = VaultDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["documentId"])],
)
data class AnnotationEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val kindKey: String,
    val anchorId: String,
    val excerpt: String,
    val noteText: String,
    val colorHex: String?,
    val createdAtEpochMs: Long,
) {
    fun toDomain(): Annotation {
        val kind = AnnotationKind.entries.find { it.key == kindKey } ?: AnnotationKind.NOTE
        return Annotation(
            id = id,
            documentId = documentId,
            kind = kind,
            anchorId = anchorId,
            excerpt = excerpt.take(Annotation.MAX_EXCERPT_LENGTH),
            noteText = noteText.take(Annotation.MAX_NOTE_LENGTH),
            colorHex = colorHex,
            createdAtEpochMs = createdAtEpochMs,
        )
    }

    companion object {
        fun fromDomain(annotation: Annotation): AnnotationEntity = AnnotationEntity(
            id = annotation.id,
            documentId = annotation.documentId,
            kindKey = annotation.kind.key,
            anchorId = annotation.anchorId,
            excerpt = annotation.excerpt.take(Annotation.MAX_EXCERPT_LENGTH),
            noteText = annotation.noteText.take(Annotation.MAX_NOTE_LENGTH),
            colorHex = annotation.colorHex,
            createdAtEpochMs = annotation.createdAtEpochMs,
        )
    }
}
