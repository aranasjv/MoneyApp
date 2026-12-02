package com.improvement.moneytracker.feature.plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.BillFrequency
import com.improvement.moneytracker.core.model.BillModel
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.DEFAULT_CURRENCY_CODE
import com.improvement.moneytracker.core.model.SavingsGoalModel
import com.improvement.moneytracker.domain.AutoBudgetAllocationItem
import com.improvement.moneytracker.domain.BudgetAutoAllocator
import com.improvement.moneytracker.domain.CalendarUtils
import com.improvement.moneytracker.domain.ExpressionEvaluator
import com.improvement.moneytracker.domain.WalletWithBalance
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySegmentedControl
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors
import java.time.LocalDate

private val GoalSwatches = listOf(
    "#0891B2",
    "#006C51",
    "#CA8A04",
    "#7C3AED",
    "#007DFE",
    "#DB2777"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetBillGoalEditorSheet(
    initialMode: PlanEditorMode,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    defaultMonthlyIncomeMinor: Long = 0L,
    defaultRolloverEnabled: Boolean = false,
    expenseCategories: List<CategoryModel> = emptyList(),
    wallets: List<WalletWithBalance> = emptyList(),
    initialBill: BillModel? = null,
    initialGoal: SavingsGoalModel? = null,
    onApplyAutoBudget: (
        monthlyNetIncomeMinor: Long,
        allocations: List<AutoBudgetAllocationItem>,
        rolloverEnabled: Boolean
    ) -> Unit,
    onSaveBill: (BillModel) -> Unit,
    onDeleteBill: ((Long) -> Unit)? = null,
    onSaveGoal: (SavingsGoalModel) -> Unit,
    onDeleteGoal: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finance = MaterialTheme.financeColors
    var modeName by rememberSaveable(initialMode, initialBill?.id, initialGoal?.id) {
        mutableStateOf(initialMode.name)
    }
    val mode = runCatching { PlanEditorMode.valueOf(modeName) }
        .getOrDefault(PlanEditorMode.BUDGET_50_30_20)

    // --- Budget 50/30/20 state ---
    val defaultIncomeText = remember(defaultMonthlyIncomeMinor) {
        if (defaultMonthlyIncomeMinor > 0L) {
            ExpressionEvaluator.formatMinorAsInput(defaultMonthlyIncomeMinor)
        } else {
            "45000"
        }
    }
    var netIncomeText by rememberSaveable { mutableStateOf(defaultIncomeText) }
    var rolloverEnabled by rememberSaveable(defaultRolloverEnabled) {
        mutableStateOf(defaultRolloverEnabled)
    }
    val incomeMinor = remember(netIncomeText) { parsePositiveMinorOrNull(netIncomeText) ?: 0L }
    val allocations = remember(incomeMinor, expenseCategories) {
        BudgetAutoAllocator.allocate(
            monthlyNetIncomeMinor = incomeMinor,
            categories = expenseCategories
        )
    }

    // --- Bill state ---
    val isEditingBill = initialBill != null && initialBill.id > 0L
    var billName by rememberSaveable(initialBill?.id) { mutableStateOf(initialBill?.name.orEmpty()) }
    var billAmountText by rememberSaveable(initialBill?.id) {
        mutableStateOf(initialBill?.let { ExpressionEvaluator.formatMinorAsInput(it.amountMinor) }.orEmpty())
    }
    var billDueDayText by rememberSaveable(initialBill?.id) {
        mutableStateOf((initialBill?.dueDayOfMonth ?: 15).toString())
    }
    var billFreqName by rememberSaveable(initialBill?.id) {
        mutableStateOf((initialBill?.frequency ?: BillFrequency.MONTHLY).name)
    }
    val billFreq = runCatching { BillFrequency.valueOf(billFreqName) }.getOrDefault(BillFrequency.MONTHLY)
    var billCategoryId by rememberSaveable(initialBill?.id) {
        mutableStateOf(initialBill?.categoryId ?: expenseCategories.firstOrNull()?.id ?: 0L)
    }
    var billWalletId by rememberSaveable(initialBill?.id) {
        mutableStateOf(initialBill?.walletId ?: wallets.firstOrNull()?.wallet?.id ?: 0L)
    }
    var billRemindDays by rememberSaveable(initialBill?.id) {
        mutableIntStateOf(initialBill?.remindDaysBefore ?: 3)
    }
    var billIsActive by rememberSaveable(initialBill?.id) {
        mutableStateOf(initialBill?.isActive ?: true)
    }
    val parsedBillAmount = remember(billAmountText) { parsePositiveMinorOrNull(billAmountText) }
    val canSaveBill = billName.trim().isNotEmpty() &&
        parsedBillAmount != null && parsedBillAmount > 0L &&
        billCategoryId > 0L && billWalletId > 0L

    // --- Goal state ---
    val isEditingGoal = initialGoal != null && initialGoal.id > 0L
    var goalName by rememberSaveable(initialGoal?.id) { mutableStateOf(initialGoal?.name.orEmpty()) }
    var goalTargetText by rememberSaveable(initialGoal?.id) {
        mutableStateOf(initialGoal?.let { ExpressionEvaluator.formatMinorAsInput(it.targetAmountMinor) }.orEmpty())
    }
    var goalSavedText by rememberSaveable(initialGoal?.id) {
        mutableStateOf(initialGoal?.let { ExpressionEvaluator.formatMinorAsInput(it.savedAmountMinor) } ?: "0")
    }
    var goalTargetEpochDay by rememberSaveable(initialGoal?.id) {
        mutableStateOf(initialGoal?.targetEpochDay)
    }
    var goalLinkedWalletId by rememberSaveable(initialGoal?.id) {
        mutableStateOf(initialGoal?.linkedWalletId)
    }
    var goalColorHex by rememberSaveable(initialGoal?.id) {
        mutableStateOf(initialGoal?.colorHex ?: GoalSwatches.first())
    }
    val parsedGoalTarget = remember(goalTargetText) { parsePositiveMinorOrNull(goalTargetText) }
    val parsedGoalSaved = remember(goalSavedText) { parsePositiveMinorOrNull(goalSavedText) ?: 0L }
    val canSaveGoal = goalName.trim().isNotEmpty() && parsedGoalTarget != null && parsedGoalTarget > 0L

    val sheetTitle = when (mode) {
        PlanEditorMode.BUDGET_50_30_20 -> "50/30/20 Budget"
        PlanEditorMode.BILL -> if (isEditingBill) "Edit Bill" else "Add Bill"
        PlanEditorMode.GOAL -> if (isEditingGoal) "Edit Goal" else "Add Goal"
    }

    MoneyModalBottomSheet(
        title = sheetTitle,
        subtitle = "Plan budgets, recurring bills & savings goals",
        onDismiss = onDismiss,
        modifier = modifier,
        headerTrailing = when {
            mode == PlanEditorMode.BILL && isEditingBill && onDeleteBill != null -> {
                {
                    MoneyHeaderIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete bill",
                        containerColor = finance.expenseRed.copy(alpha = 0.14f),
                        contentColor = finance.expenseRed,
                        onClick = {
                            onDeleteBill(initialBill!!.id)
                            onDismiss()
                        }
                    )
                }
            }
            mode == PlanEditorMode.GOAL && isEditingGoal && onDeleteGoal != null -> {
                {
                    MoneyHeaderIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete goal",
                        containerColor = finance.expenseRed.copy(alpha = 0.14f),
                        contentColor = finance.expenseRed,
                        onClick = {
                            onDeleteGoal(initialGoal!!.id)
                            onDismiss()
                        }
                    )
                }
            }
            else -> null
        },
        footer = {
            when (mode) {
                PlanEditorMode.BUDGET_50_30_20 -> {
                    MoneyPrimaryButton(
                        onClick = {
                            onApplyAutoBudget(incomeMinor, allocations, rolloverEnabled)
                            onDismiss()
                        },
                        enabled = incomeMinor > 0L && allocations.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Apply 50/30/20 Budget",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                PlanEditorMode.BILL -> {
                    MoneyPrimaryButton(
                        onClick = {
                            val amount = parsedBillAmount ?: return@MoneyPrimaryButton
                            val dueDay = (billDueDayText.toIntOrNull() ?: 15).coerceIn(1, 31)
                            val model = (initialBill ?: BillModel(
                                name = "",
                                amountMinor = 0L,
                                walletId = billWalletId,
                                categoryId = billCategoryId
                            )).copy(
                                name = billName.trim(),
                                amountMinor = amount,
                                dueDayOfMonth = dueDay,
                                frequency = billFreq,
                                walletId = billWalletId,
                                categoryId = billCategoryId,
                                remindDaysBefore = billRemindDays,
                                isActive = billIsActive
                            )
                            onSaveBill(model)
                            onDismiss()
                        },
                        enabled = canSaveBill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isEditingBill) "Save Bill" else "Create Bill",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                PlanEditorMode.GOAL -> {
                    MoneyPrimaryButton(
                        onClick = {
                            val target = parsedGoalTarget ?: return@MoneyPrimaryButton
                            val model = (initialGoal ?: SavingsGoalModel(
                                name = "",
                                targetAmountMinor = 0L
                            )).copy(
                                name = goalName.trim(),
                                targetAmountMinor = target,
                                savedAmountMinor = parsedGoalSaved,
                                targetEpochDay = goalTargetEpochDay,
                                linkedWalletId = goalLinkedWalletId,
                                colorHex = goalColorHex
                            )
                            onSaveGoal(model)
                            onDismiss()
                        },
                        enabled = canSaveGoal,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isEditingGoal) "Save Goal" else "Create Goal",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) {
        MoneySegmentedControl(
            options = PlanEditorMode.entries.map { it.label },
            selectedIndex = mode.ordinal,
            onSelect = { idx ->
                modeName = PlanEditorMode.entries.getOrElse(idx) { PlanEditorMode.BUDGET_50_30_20 }.name
            }
        )

        when (mode) {
            PlanEditorMode.BUDGET_50_30_20 -> {
                OutlinedTextField(
                    value = netIncomeText,
                    onValueChange = { netIncomeText = it },
                    label = { Text("Monthly Net Income (${CurrencyFormatter.symbolFor(currencyCode)})") },
                    placeholder = { Text("e.g. 45000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(25_000_00L, 45_000_00L, 75_000_00L, 100_000_00L).forEach { preset ->
                        MoneyFilterPill(
                            label = CurrencyFormatter.formatCompactMoney(preset, currencyCode),
                            selected = incomeMinor == preset,
                            onClick = {
                                netIncomeText = ExpressionEvaluator.formatMinorAsInput(preset)
                            }
                        )
                    }
                }

                val needsMinor = allocations.filter { it.budgetGroup == BudgetGroup.NEEDS }.sumOf { it.suggestedLimitMinor }
                val wantsMinor = allocations.filter { it.budgetGroup == BudgetGroup.WANTS }.sumOf { it.suggestedLimitMinor }
                val savingsMinor = allocations.filter { it.budgetGroup == BudgetGroup.SAVINGS }.sumOf { it.suggestedLimitMinor }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AllocationGroupTile("Needs 50%", needsMinor, currencyCode, Modifier.weight(1f))
                    AllocationGroupTile("Wants 30%", wantsMinor, currencyCode, Modifier.weight(1f))
                    AllocationGroupTile("Savings 20%", savingsMinor, currencyCode, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MoneyTokens.MinTouchTarget)
                        .clickable { rolloverEnabled = !rolloverEnabled }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Rollover unused balance",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Carry unspent or overspent delta into the next cycle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rolloverEnabled,
                        onCheckedChange = { rolloverEnabled = it }
                    )
                }

                SectionMicroHeader(
                    title = "Live Category Preview",
                    trailingText = "${allocations.size} categories"
                )

                if (allocations.isEmpty()) {
                    Text(
                        text = if (expenseCategories.isEmpty()) {
                            "Add at least one expense category to distribute your 50/30/20 caps."
                        } else {
                            "Enter a positive monthly net income to preview category allocations."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            allocations.forEachIndexed { idx, item ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = finance.cardBorder,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.categoryName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.budgetGroup.label} (${item.groupSharePct}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    RichCurrencyText(
                                        amountMinor = item.suggestedLimitMinor,
                                        currencyCode = currencyCode,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PlanEditorMode.BILL -> {
                OutlinedTextField(
                    value = billName,
                    onValueChange = { billName = it },
                    label = { Text("Bill Name") },
                    placeholder = { Text("e.g. Meralco, PLDT Fiber, Rent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = billAmountText,
                        onValueChange = { billAmountText = it },
                        label = { Text("Amount (${CurrencyFormatter.symbolFor(currencyCode)})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = billDueDayText,
                        onValueChange = { billDueDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Due Day") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.7f)
                    )
                }

                SectionMicroHeader(title = "Frequency")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BillFrequency.entries.forEach { freq ->
                        MoneyFilterPill(
                            label = freq.label,
                            selected = billFreq == freq,
                            onClick = { billFreqName = freq.name }
                        )
                    }
                }

                if (expenseCategories.isNotEmpty()) {
                    SectionMicroHeader(title = "Category")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        expenseCategories.take(10).forEach { cat ->
                            MoneyFilterPill(
                                label = cat.name,
                                selected = billCategoryId == cat.id,
                                onClick = { billCategoryId = cat.id }
                            )
                        }
                    }
                }

                if (wallets.isNotEmpty()) {
                    SectionMicroHeader(title = "Pay From Wallet")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        wallets.forEach { wb ->
                            MoneyFilterPill(
                                label = wb.wallet.name,
                                selected = billWalletId == wb.wallet.id,
                                onClick = { billWalletId = wb.wallet.id }
                            )
                        }
                    }
                }

                SectionMicroHeader(title = "Remind Before Due")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 7).forEach { days ->
                        MoneyFilterPill(
                            label = "${days}d before",
                            selected = billRemindDays == days,
                            onClick = { billRemindDays = days }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MoneyTokens.MinTouchTarget)
                        .clickable { billIsActive = !billIsActive },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Bill Reminder",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = billIsActive,
                        onCheckedChange = { billIsActive = it }
                    )
                }
            }

            PlanEditorMode.GOAL -> {
                OutlinedTextField(
                    value = goalName,
                    onValueChange = { goalName = it },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g. Emergency Fund, Japan Trip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = goalTargetText,
                        onValueChange = { goalTargetText = it },
                        label = { Text("Target (${CurrencyFormatter.symbolFor(currencyCode)})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = goalSavedText,
                        onValueChange = { goalSavedText = it },
                        label = { Text("Saved (${CurrencyFormatter.symbolFor(currencyCode)})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                SectionMicroHeader(title = "Target Timeline")
                val todayDate = remember { LocalDate.ofEpochDay(CalendarUtils.todayEpochDay()) }
                val threeMonths = remember(todayDate) { todayDate.plusMonths(3).toEpochDay() }
                val sixMonths = remember(todayDate) { todayDate.plusMonths(6).toEpochDay() }
                val oneYear = remember(todayDate) { todayDate.plusYears(1).toEpochDay() }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoneyFilterPill(
                        label = "No Date",
                        selected = goalTargetEpochDay == null,
                        onClick = { goalTargetEpochDay = null }
                    )
                    MoneyFilterPill(
                        label = "+3 Mo",
                        selected = goalTargetEpochDay == threeMonths,
                        onClick = { goalTargetEpochDay = threeMonths }
                    )
                    MoneyFilterPill(
                        label = "+6 Mo",
                        selected = goalTargetEpochDay == sixMonths,
                        onClick = { goalTargetEpochDay = sixMonths }
                    )
                    MoneyFilterPill(
                        label = "+1 Yr",
                        selected = goalTargetEpochDay == oneYear,
                        onClick = { goalTargetEpochDay = oneYear }
                    )
                }

                if (wallets.isNotEmpty()) {
                    SectionMicroHeader(title = "Linked Savings Wallet (Optional)")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MoneyFilterPill(
                            label = "None",
                            selected = goalLinkedWalletId == null,
                            onClick = { goalLinkedWalletId = null }
                        )
                        wallets.forEach { wb ->
                            MoneyFilterPill(
                                label = wb.wallet.name,
                                selected = goalLinkedWalletId == wb.wallet.id,
                                onClick = { goalLinkedWalletId = wb.wallet.id }
                            )
                        }
                    }
                }

                SectionMicroHeader(title = "Goal Accent")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GoalSwatches.forEach { hex ->
                        val color = parseHexColorOrDefault(hex, MaterialTheme.colorScheme.primary)
                        val selected = goalColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { goalColorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationGroupTile(
    label: String,
    amountMinor: Long,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            RichCurrencyText(
                amountMinor = amountMinor,
                currencyCode = currencyCode,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
