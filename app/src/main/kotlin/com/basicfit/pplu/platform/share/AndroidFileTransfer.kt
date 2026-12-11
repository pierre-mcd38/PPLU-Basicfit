package com.basicfit.pplu.platform.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AndroidFileTransfer {

    private const val CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L
    private const val CACHE_KEEP_NEWEST = 5

    internal fun purgeStaleCacheFiles(
        dir: File,
        protectFile: File? = null,
        maxAgeMs: Long = CACHE_MAX_AGE_MS,
        keepNewestCount: Int = CACHE_KEEP_NEWEST,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val files = dir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        val protectedPath = protectFile?.absolutePath
        files.forEachIndexed { index, candidate ->
            if (candidate.absolutePath == protectedPath) return@forEachIndexed
            val isTooOld = (nowMs - candidate.lastModified()) > maxAgeMs
            if (index >= keepNewestCount || isTooOld) {
                candidate.delete()
            }
        }
    }

    fun defaultJsonFilename(): String {
        val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "pplu-performances-$dateTag.json"
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Impossible d'ouvrir le flux d'écriture")
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: error("Impossible de lire le fichier sélectionné")
    }

    fun shareJsonFile(context: Context, jsonContent: String) {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val fileName = defaultJsonFilename()
        val file = File(dir, fileName)
        file.writeText(jsonContent, Charsets.UTF_8)
        purgeStaleCacheFiles(dir, protectFile = file)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Sauvegarde PPLU Basic-Fit")
            putExtra(Intent.EXTRA_TEXT, "Sauvegarde JSON des performances PPLU")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Exporter / Partager la sauvegarde JSON"))
    }

    fun copyToClipboard(context: Context, label: String, content: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, content))
    }

    fun readFromClipboard(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()
    }
}
