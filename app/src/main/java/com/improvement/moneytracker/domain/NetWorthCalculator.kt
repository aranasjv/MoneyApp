package com.improvement.moneytracker.domain

import com.improvement.moneytracker.core.model.TransactionModel
import com.improvement.moneytracker.core.model.TransactionType
import com.improvement.moneytracker.core.model.WalletModel
import com.improvement.moneytracker.core.model.WalletType

object NetWorthCalculator {

    fun computeWalletBalances(
        wallets: List<WalletModel>,
        transactions: List<TransactionModel>,
        currentCycleRange: LongRange = CalendarUtils.cycleDateRange(
            CalendarUtils.currentCycleKey(1),
            1
        )
    ): List<WalletWithBalance> {
        val balanceByWallet = HashMap<Long, Long>(wallets.size)
        val inflowByWallet = HashMap<Long, Long>(wallets.size)
        val outflowByWallet = HashMap<Long, Long>(wallets.size)

        for (wallet in wallets) {
            balanceByWallet[wallet.id] = wallet.initialBalanceMinor
        }

        for (tx in transactions) {
            val inCycle = tx.epochDay in currentCycleRange
            when (tx.type) {
                TransactionType.INCOME -> {
                    balanceByWallet[tx.walletId] = (balanceByWallet[tx.walletId] ?: 0L) + tx.amountMinor
                    if (inCycle) inflowByWallet[tx.walletId] = (inflowByWallet[tx.walletId] ?: 0L) + tx.amountMinor
                }
                TransactionType.EXPENSE -> {
                    balanceByWallet[tx.walletId] = (balanceByWallet[tx.walletId] ?: 0L) - tx.amountMinor
                    if (inCycle) outflowByWallet[tx.walletId] = (outflowByWallet[tx.walletId] ?: 0L) + tx.amountMinor
                }
                TransactionType.REFUND -> {
                    balanceByWallet[tx.walletId] = (balanceByWallet[tx.walletId] ?: 0L) + tx.amountMinor
                    if (inCycle) inflowByWallet[tx.walletId] = (inflowByWallet[tx.walletId] ?: 0L) + tx.amountMinor
                }
                TransactionType.TRANSFER -> {
                    balanceByWallet[tx.walletId] = (balanceByWallet[tx.walletId] ?: 0L) - tx.amountMinor
                    if (inCycle) outflowByWallet[tx.walletId] = (outflowByWallet[tx.walletId] ?: 0L) + tx.amountMinor
                    tx.toWalletId?.let { destId ->
                        balanceByWallet[destId] = (balanceByWallet[destId] ?: 0L) + tx.amountMinor
                        if (inCycle) inflowByWallet[destId] = (inflowByWallet[destId] ?: 0L) + tx.amountMinor
                    }
                }
                TransactionType.ADJUSTMENT -> {
                    balanceByWallet[tx.walletId] = (balanceByWallet[tx.walletId] ?: 0L) + tx.amountMinor
                }
            }
        }

        return wallets.map { wallet ->
            WalletWithBalance(
                wallet = wallet,
                currentBalanceMinor = balanceByWallet[wallet.id] ?: wallet.initialBalanceMinor,
                monthInflowMinor = inflowByWallet[wallet.id] ?: 0L,
                monthOutflowMinor = outflowByWallet[wallet.id] ?: 0L
            )
        }
    }

    fun calculate(wallets: List<WalletWithBalance>): NetWorthSummary {
        var assetsMinor = 0L
        var liabilitiesMinor = 0L
        var liquidCashMinor = 0L

        for (item in wallets) {
            val w = item.wallet
            if (w.isArchived) continue
            if (w.includeInSafeToSpend && w.type != WalletType.CREDIT_CARD) {
                liquidCashMinor += item.currentBalanceMinor
            }
            if (!w.includeInNetWorth) continue
            if (w.type == WalletType.CREDIT_CARD) {
                if (item.currentBalanceMinor < 0L) {
                    liabilitiesMinor += -item.currentBalanceMinor
                } else {
                    assetsMinor += item.currentBalanceMinor
                }
            } else {
                if (item.currentBalanceMinor >= 0L) {
                    assetsMinor += item.currentBalanceMinor
                } else {
                    liabilitiesMinor += -item.currentBalanceMinor
                }
            }
        }

        return NetWorthSummary(
            assetsMinor = assetsMinor,
            liabilitiesMinor = liabilitiesMinor,
            netWorthMinor = assetsMinor - liabilitiesMinor,
            liquidCashMinor = liquidCashMinor
        )
    }
}
