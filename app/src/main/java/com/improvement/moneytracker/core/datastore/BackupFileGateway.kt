package com.improvement.moneytracker.core.datastore

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstracts Android [android.content.ContentResolver] I/O for SAF JSON backup/restore
 * and CSV export so ViewModels and Use Cases stay free of Android Context/Uri references.
 */
interface BackupFileGateway {
    suspend fun writeUtf8(uriString: String, content: String): Result<Unit>
    suspend fun readUtf8(uriString: String): Result<String>
}

@Singleton
class AndroidBackupFileGateway @Inject constructor(
    @ApplicationContext context: Context
) : BackupFileGateway {
    private val contentResolver = context.applicationContext.contentResolver

    override suspend fun writeUtf8(uriString: String, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open destination file")
            }
        }

    override suspend fun readUtf8(uriString: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Cannot open backup file")
            }
        }
}
