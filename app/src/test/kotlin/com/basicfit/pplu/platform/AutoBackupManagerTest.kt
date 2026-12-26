package com.basicfit.pplu.platform

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.platform.share.AutoBackupManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AutoBackupManagerTest {

    private lateinit var context: Context
    private lateinit var db: PpluDatabase
    private lateinit var repository: WorkoutRepository
    private lateinit var preferencesStore: UserPreferencesStore
    private lateinit var manager: AutoBackupManager
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PpluDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db.ppluDao())
        preferencesStore = UserPreferencesStore(context)
        runBlocking { preferencesStore.clearAllForTest() }
        manager = AutoBackupManager(context, repository, preferencesStore)
        tempDir = Files.createTempDirectory("pplu-autobackup-test").toFile()
    }

    @After
    fun tearDown() {
        db.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun extractReadableFolderLabelHandlesPrimaryExternalAndFallbackUris() {
        val subTree = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FPPLU")
        assertEquals("Documents/PPLU", AutoBackupManager.extractReadableFolderLabel(subTree))

        val rootPrimary = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3A")
        assertEquals("Stockage interne", AutoBackupManager.extractReadableFolderLabel(rootPrimary))

        val sdVolume = Uri.parse("content://com.android.externalstorage.documents/tree/1234-5678%3ABackups")
        assertEquals("Backups", AutoBackupManager.extractReadableFolderLabel(sdVolume))

        val rawVolume = Uri.parse("content://com.android.externalstorage.documents/tree/custom_vol")
        assertEquals("custom_vol", AutoBackupManager.extractReadableFolderLabel(rawVolume))

        val nonTree = Uri.parse("file:///storage/emulated/0/PPLU")
        assertEquals("PPLU", AutoBackupManager.extractReadableFolderLabel(nonTree))
    }

    @Test
    fun backupNowSkipsWhenDisabledAndFailsWhenUnconfiguredOrRevoked() = runTest {
        // Disabled & unconfigured with onlyIfEnabled=true -> no-op success(0L)
        val skipped = manager.backupNow(onlyIfEnabled = true)
        assertTrue(skipped.isSuccess)
        assertEquals(0L, skipped.getOrNull())

        // Manual run without folder configured -> failure IllegalStateException
        val unconfigured = manager.backupNow(onlyIfEnabled = false)
        assertTrue(unconfigured.isFailure)
        assertTrue(unconfigured.exceptionOrNull() is IllegalStateException)

        // Configured folder without persisted write URI permission -> failure SecurityException + error saved
        val treeUri = DocumentsContract.buildTreeDocumentUri(AUTHORITY, "primary:PPLU")
        preferencesStore.setAutoBackupFolder(treeUri.toString(), "PPLU")
        val revoked = manager.backupNow(onlyIfEnabled = false)
        assertTrue(revoked.isFailure)
        assertTrue(revoked.exceptionOrNull() is SecurityException)

        val settings = preferencesStore.autoBackupSettings.first()
        assertNotNull(settings.lastError)
        assertTrue(settings.lastError.orEmpty().contains("révoqué"))
    }

    @Test
    fun backupNowCreatesAndOverwritesLatestBackupFileThroughSafProvider() = runTest {
        FakeSafDocumentsProvider.backingDir = tempDir
        Robolectric.buildContentProvider(FakeSafDocumentsProvider::class.java).create(AUTHORITY)

        val treeUri = DocumentsContract.buildTreeDocumentUri(AUTHORITY, "primary:PPLU")
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        preferencesStore.setAutoBackupFolder(treeUri.toString(), "PPLU")

        // First backup creates the document
        repository.updateNote(0, 0, 0, "Note test 1")
        val firstRes = manager.backupNow(onlyIfEnabled = false)
        assertTrue("First backup failed: ${firstRes.exceptionOrNull()}", firstRes.isSuccess)
        val targetFile = File(tempDir, AutoBackupManager.AUTO_BACKUP_FILENAME)
        assertTrue(targetFile.exists())
        val parsed1 = BackupMigrator.parseAndPrepareImport(targetFile.readText()).getOrThrow()
        assertEquals("Note test 1", parsed1.snapshot.recordFor(0, 0, 0).note)

        // Second backup updates the existing file in place without creating duplicates and persists activeProgram
        preferencesStore.setActiveProgram(TrainingProgram.UL_UL)
        repository.updateNote(0, 0, 0, "Note test 2")
        val secondRes = manager.backupNow(onlyIfEnabled = true)
        assertTrue("Second backup failed: ${secondRes.exceptionOrNull()}", secondRes.isSuccess)
        assertEquals(1, tempDir.listFiles()?.size)
        val parsed2 = BackupMigrator.parseAndPrepareImport(targetFile.readText()).getOrThrow()
        assertEquals("Note test 2", parsed2.snapshot.recordFor(0, 0, 0).note)
        assertEquals(TrainingProgram.UL_UL, parsed2.snapshot.resolvedActiveProgram())

        val settings = preferencesStore.autoBackupSettings.first()
        assertNull(settings.lastError)
        assertTrue(settings.lastSuccessAtMs > 0L)
    }

    class FakeSafDocumentsProvider : ContentProvider() {

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor {
            val cols = projection ?: arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )
            val cursor = MatrixCursor(cols)
            val dir = backingDir ?: return cursor
            dir.listFiles()?.forEach { file ->
                val row = cols.map { col ->
                    when (col) {
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID -> "doc:${file.name}"
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME -> file.name
                        else -> null
                    }
                }.toTypedArray()
                cursor.addRow(row)
            }
            return cursor
        }

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
            if (method == "android:createDocument") {
                val displayName = extras?.getString(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    ?: return null
                val dir = backingDir ?: return null
                val file = File(dir, displayName)
                file.createNewFile()
                val treeUri = DocumentsContract.buildTreeDocumentUri(AUTHORITY, "primary:PPLU")
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, "doc:$displayName")
                return Bundle().apply {
                    putParcelable("uri", docUri)
                }
            }
            return super.call(method, arg, extras)
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val docId = DocumentsContract.getDocumentId(uri)
            val fileName = docId.removePrefix("doc:")
            val file = File(requireNotNull(backingDir), fileName)
            var pfdMode = ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE
            if (mode.contains('t')) {
                pfdMode = pfdMode or ParcelFileDescriptor.MODE_TRUNCATE
            }
            return ParcelFileDescriptor.open(file, pfdMode)
        }

        override fun getType(uri: Uri): String = "application/json"
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

        companion object {
            var backingDir: File? = null
        }
    }

    companion object {
        private const val AUTHORITY = "com.basicfit.pplu.test.documents"
    }
}
