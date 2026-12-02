package com.improvement.moneytracker.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.ReceiptAnalysisResult
import com.improvement.moneytracker.core.model.TagModel
import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.data.ai.ReceiptPhotoAnalyzer
import com.improvement.moneytracker.data.local.CategoryDao
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.TagDao
import com.improvement.moneytracker.data.local.TagEntity
import com.improvement.moneytracker.data.local.TransactionDao
import com.improvement.moneytracker.data.local.toEntity
import com.improvement.moneytracker.data.local.toModel
import com.improvement.moneytracker.data.media.ReceiptPhotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface TransactionRepository {
    fun observeTransactions(): Flow<List<TransactionModel>>
    fun observeFavoriteTransactions(): Flow<List<TransactionModel>>
    fun observeCategories(): Flow<List<CategoryModel>>
    fun observeAllCategories(): Flow<List<CategoryModel>>
    fun observeTags(): Flow<List<TagModel>>
    suspend fun getTransactionById(id: Long): TransactionModel?
    suspend fun upsertTransaction(transaction: TransactionModel): Long
    suspend fun deleteTransaction(transactionId: Long)
    suspend fun setFavorite(transactionId: Long, isFavorite: Boolean)
    suspend fun upsertCategory(category: CategoryModel): Long
    suspend fun archiveCategory(categoryId: Long, archived: Boolean)
    suspend fun upsertTag(name: String, colorHex: String = "#64748B"): Long
    suspend fun deleteTag(tagId: Long)

    // Phase 2 Receipt Photo Capture & AI Analysis
    fun createTempReceiptCaptureUri(): Uri
    suspend fun persistReceiptPhoto(sourceUri: Uri): String?
    suspend fun deleteOrphanReceiptPhoto(photoPath: String?)
    suspend fun analyzeReceiptPhoto(photoPath: String): ReceiptAnalysisResult
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val db: MoneyDatabase,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val tagDao: TagDao,
    private val settingsDataStore: MoneySettingsDataStore,
    private val receiptPhotoStorage: ReceiptPhotoStorage,
    private val receiptPhotoAnalyzer: ReceiptPhotoAnalyzer
) : TransactionRepository {

    override fun observeTransactions(): Flow<List<TransactionModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            transactionDao.observeTransactionsByLedger(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override fun observeFavoriteTransactions(): Flow<List<TransactionModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            transactionDao.observeFavoriteTransactions(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override fun observeCategories(): Flow<List<CategoryModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            categoryDao.observeActiveCategories(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override fun observeAllCategories(): Flow<List<CategoryModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            categoryDao.observeAllCategories(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override fun observeTags(): Flow<List<TagModel>> =
        settingsDataStore.activeLedgerIdFlow.flatMapLatest { ledgerId ->
            tagDao.observeTagsByLedger(ledgerId).map { list -> list.map { it.toModel() } }
        }

    override suspend fun getTransactionById(id: Long): TransactionModel? = withContext(Dispatchers.IO) {
        transactionDao.getTransactionById(id)?.toModel()
    }

    override suspend fun upsertTransaction(transaction: TransactionModel): Long = withContext(Dispatchers.IO) {
        val ledgerId = settingsDataStore.getSnapshotOnce().activeLedgerId
        if (transaction.splits.isNotEmpty()) {
            val splitTotal = transaction.splits.sumOf { it.amountMinor }
            require(splitTotal == transaction.amountMinor) {
                "Split amounts ($splitTotal) must equal transaction amount (${transaction.amountMinor})."
            }
        }
        db.withTransaction {
            val resolvedTagIds = transaction.tags.mapNotNull { tag ->
                when {
                    tag.id > 0L -> tag.id
                    tag.name.isNotBlank() -> {
                        val existing = tagDao.findTagByName(ledgerId, tag.name.trim())
                        existing?.id ?: tagDao.upsertTag(
                            TagEntity(
                                ledgerId = ledgerId,
                                name = tag.name.trim(),
                                colorHex = tag.colorHex
                            )
                        )
                    }
                    else -> null
                }
            }
            transactionDao.upsertTransactionWithDetails(
                entity = transaction.copy(ledgerId = ledgerId).toEntity(),
                splits = transaction.splits.map { it.toEntity() },
                tagIds = resolvedTagIds
            )
        }
    }

    override suspend fun deleteTransaction(transactionId: Long) = withContext(Dispatchers.IO) {
        val existing = transactionDao.getTransactionById(transactionId)?.transaction
        transactionDao.deleteTransaction(transactionId)
        val path = existing?.receiptPhotoPath
        if (!path.isNullOrBlank() && transactionDao.countByReceiptPhotoPath(path) == 0) {
            receiptPhotoStorage.deletePhotoIfExists(path)
        }
    }

    override suspend fun setFavorite(transactionId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        transactionDao.setFavorite(transactionId, isFavorite)
    }

    override suspend fun upsertCategory(category: CategoryModel): Long = withContext(Dispatchers.IO) {
        val ledgerId = settingsDataStore.getSnapshotOnce().activeLedgerId
        categoryDao.upsertCategory(category.copy(ledgerId = ledgerId).toEntity())
    }

    override suspend fun archiveCategory(categoryId: Long, archived: Boolean) = withContext(Dispatchers.IO) {
        categoryDao.setArchived(categoryId, archived)
    }

    override suspend fun upsertTag(name: String, colorHex: String): Long = withContext(Dispatchers.IO) {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Tag name cannot be empty." }
        val ledgerId = settingsDataStore.getSnapshotOnce().activeLedgerId
        val existing = tagDao.findTagByName(ledgerId, clean)
        existing?.id ?: tagDao.upsertTag(
            TagEntity(ledgerId = ledgerId, name = clean, colorHex = colorHex)
        )
    }

    override suspend fun deleteTag(tagId: Long) = withContext(Dispatchers.IO) {
        tagDao.deleteTag(tagId)
    }

    override fun createTempReceiptCaptureUri(): Uri = receiptPhotoStorage.createTempCaptureUri()

    override suspend fun persistReceiptPhoto(sourceUri: Uri): String? =
        receiptPhotoStorage.persistFromUri(sourceUri)

    override suspend fun deleteOrphanReceiptPhoto(photoPath: String?) = withContext(Dispatchers.IO) {
        if (photoPath.isNullOrBlank()) return@withContext
        if (transactionDao.countByReceiptPhotoPath(photoPath) == 0) {
            receiptPhotoStorage.deletePhotoIfExists(photoPath)
        }
    }

    override suspend fun analyzeReceiptPhoto(photoPath: String): ReceiptAnalysisResult =
        receiptPhotoAnalyzer.analyzeReceiptPhoto(photoPath)
}
