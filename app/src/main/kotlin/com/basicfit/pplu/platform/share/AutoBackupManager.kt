package com.basicfit.pplu.platform.share

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Gère la sauvegarde automatique silencieuse vers un dossier SAF (Storage Access Framework)
 * choisi par l'utilisateur (ex. Documents/PPLU, dossier Nextcloud/Syncthing/Drive local).
 */
class AutoBackupManager(
    private val context: Context,
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore
) {

    suspend fun backupNow(onlyIfEnabled: Boolean): Result<Long> = withContext(Dispatchers.IO) {
        val settings = preferencesStore.autoBackupSettings.first()
        if (onlyIfEnabled && !settings.enabled) {
            return@withContext Result.success(0L)
        }
        val rawTreeUri = settings.treeUri?.takeIf { it.isNotBlank() }
            ?: return@withContext if (onlyIfEnabled) {
                Result.success(0L)
            } else {
                Result.failure(IllegalStateException("Choisis d'abord un dossier de sauvegarde automatique."))
            }

        val treeUri = runCatching { rawTreeUri.toUri() }.getOrNull()
            ?: return@withContext Result.failure(
                IllegalArgumentException("Le dossier de sauvegarde n'est plus accessible. Choisis-le à nouveau.")
            )

        val resolver = context.contentResolver
        val hasWritePerm = resolver.persistedUriPermissions.any { perm ->
            perm.uri == treeUri && perm.isWritePermission
        }
        if (!hasWritePerm) {
            val msg = "L'accès au dossier a été révoqué. Sélectionne-le à nouveau."
            preferencesStore.recordAutoBackupError(msg)
            return@withContext Result.failure(SecurityException(msg))
        }

        val writeResult = runCatching {
            val activeProgram = preferencesStore.activeProgram.first()
            val json = repository.exportJsonSnapshot(
                prettyPrint = true,
                activeProgram = activeProgram
            )
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)

            val existingDocUri = findChildDocumentUri(resolver, treeUri, treeDocId, AUTO_BACKUP_FILENAME)
            val targetDocUri = existingDocUri ?: DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                "application/json",
                AUTO_BACKUP_FILENAME
            ) ?: error("Impossible de créer le fichier de sauvegarde dans ce dossier.")

            writeUtf8(resolver, targetDocUri, json)
            System.currentTimeMillis()
        }

        writeResult.onSuccess { ts ->
            preferencesStore.recordAutoBackupSuccess(ts)
        }.onFailure { err ->
            preferencesStore.recordAutoBackupError(
                err.message ?: "Impossible d'enregistrer la sauvegarde automatique."
            )
        }

        writeResult
    }

    private fun findChildDocumentUri(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        targetDisplayName: String
    ): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (idIdx < 0 || nameIdx < 0) return null
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)
                if (name == targetDisplayName) {
                    val docId = cursor.getString(idIdx)
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    private fun writeUtf8(resolver: ContentResolver, uri: Uri, content: String) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(uri, "w")
            ?: resolver.openOutputStream(uri)
            ?: error("Impossible d'écrire dans le dossier choisi. Sélectionne-le à nouveau.")
        stream.use { out ->
            out.write(bytes)
            out.flush()
        }
    }

    companion object {
        const val AUTO_BACKUP_FILENAME = "pplu-auto-backup-latest.json"

        fun extractReadableFolderLabel(treeUri: Uri): String {
            val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: return treeUri.lastPathSegment ?: "Dossier sélectionné"
            val parts = docId.split(":", limit = 2)
            return if (parts.size == 2 && parts[1].isNotBlank()) {
                parts[1].trimStart('/')
            } else if (parts[0] == "primary") {
                "Stockage interne"
            } else {
                docId
            }
        }
    }
}
