package com.improvement.moneytracker.domain.usecase

import com.improvement.moneytracker.core.datastore.BackupFileGateway
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.data.local.MoneyDatabase
import com.improvement.moneytracker.data.local.toModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportCsvUseCase @Inject constructor(
    private val db: MoneyDatabase,
    private val settingsDataStore: MoneySettingsDataStore,
    private val fileGateway: BackupFileGateway
) {
    suspend fun buildCsv(): String = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.getSnapshotOnce()
        val ledgerId = settings.activeLedgerId
        val walletsById = db.walletDao().getAllWalletsOnce()
            .filter { it.ledgerId == ledgerId }
            .associateBy { it.id }
        val categoriesById = db.categoryDao().getAllCategoriesOnce()
            .filter { it.ledgerId == ledgerId }
            .associateBy { it.id }
        val transactions = db.transactionDao().getAllTransactionsOnce()
            .map { it.toModel() }
            .filter { it.ledgerId == ledgerId }

        val sb = StringBuilder()
        sb.appendLine("Date,Type,Merchant,Category,Wallet,ToWallet,Currency,Amount,Tags,Notes")
        for (tx in transactions) {
            val date = LocalDate.ofEpochDay(tx.epochDay).toString()
            val categoryName = when {
                tx.splits.isNotEmpty() -> "Split (${tx.splits.size} items)"
                tx.categoryId != null -> categoriesById[tx.categoryId]?.name.orEmpty()
                else -> ""
            }
            val walletName = walletsById[tx.walletId]?.name.orEmpty()
            val toWalletName = tx.toWalletId?.let { walletsById[it]?.name }.orEmpty()
            val amountStr = BigDecimal.valueOf(tx.amountMinor, 2).toPlainString()
            val tags = tx.tags.joinToString(";") { it.name }

            sb.append(csvCell(date)).append(',')
            sb.append(csvCell(tx.type.name)).append(',')
            sb.append(csvCell(tx.merchant)).append(',')
            sb.append(csvCell(categoryName)).append(',')
            sb.append(csvCell(walletName)).append(',')
            sb.append(csvCell(toWalletName)).append(',')
            sb.append(csvCell(settings.currencyCode)).append(',')
            sb.append(csvCell(amountStr)).append(',')
            sb.append(csvCell(tags)).append(',')
            sb.appendLine(csvCell(tx.notes))
        }
        sb.toString()
    }

    suspend operator fun invoke(destinationUriString: String): Result<String> {
        return runCatching {
            val csv = buildCsv()
            fileGateway.writeUtf8(destinationUriString, csv).getOrThrow()
            "Transactions exported to CSV"
        }
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
