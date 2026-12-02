package com.improvement.moneytracker.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.model.BudgetGroup
import com.improvement.moneytracker.core.model.CategoryModel
import com.improvement.moneytracker.core.model.CategoryType
import com.improvement.moneytracker.ui.components.GroupedCardContainer
import com.improvement.moneytracker.ui.components.GroupedCardDivider
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyHeaderIconButton
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.MoneySegmentedControl
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens

private val CATEGORY_COLOR_SWATCHES = listOf(
    "#006C51",
    "#E11D48",
    "#1D4ED8",
    "#D97706",
    "#7C3AED",
    "#0891B2",
    "#15803D"
)

@Composable
fun CategoriesManagerSheet(
    categories: List<CategoryModel>,
    onAddCategory: (name: String, type: CategoryType, group: BudgetGroup, colorHex: String) -> Unit,
    onSetArchived: (categoryId: Long, archived: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var typeIndex by rememberSaveable { mutableIntStateOf(0) }
    var newName by rememberSaveable { mutableStateOf("") }
    var selectedGroupName by rememberSaveable { mutableStateOf(BudgetGroup.NEEDS.name) }
    var selectedColorHex by rememberSaveable { mutableStateOf(CATEGORY_COLOR_SWATCHES.first()) }

    val activeType = if (typeIndex == 0) CategoryType.EXPENSE else CategoryType.INCOME
    val selectedGroup = runCatching { BudgetGroup.valueOf(selectedGroupName) }
        .getOrDefault(BudgetGroup.NEEDS)

    val filtered = categories.filter { it.type == activeType }
    val activeList = filtered.filter { !it.isArchived }
    val archivedList = filtered.filter { it.isArchived }

    MoneyModalBottomSheet(
        title = "Categories Manager",
        subtitle = "Add or archive ${activeType.label.lowercase()} categories",
        onDismiss = onDismiss,
        footer = {
            MoneyPrimaryButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    ) {
        MoneySegmentedControl(
            options = listOf("Expense", "Income"),
            selectedIndex = typeIndex,
            onSelect = { idx ->
                typeIndex = idx
                selectedGroupName = if (idx == 0) BudgetGroup.NEEDS.name else BudgetGroup.SAVINGS.name
            }
        )

        // Add Category flat tonal block
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionMicroHeader(title = "New ${activeType.label} Category")
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Pet Care, Coffee, Freelance") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BudgetGroup.entries, key = { it.name }) { group ->
                        MoneyFilterPill(
                            label = group.label,
                            selected = selectedGroup == group,
                            onClick = { selectedGroupName = group.name }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CATEGORY_COLOR_SWATCHES.forEach { hex ->
                        val swatchColor = parseColorHex(hex, MaterialTheme.colorScheme.primary)
                        val selected = selectedColorHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .clickable { selectedColorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
                MoneySecondaryTonalButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onAddCategory(newName.trim(), activeType, selectedGroup, selectedColorHex)
                            newName = ""
                        }
                    },
                    enabled = newName.isNotBlank(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Category", fontWeight = FontWeight.Bold)
                }
            }
        }

        SectionMicroHeader(
            title = "Active (${activeList.size})",
            trailingText = activeType.label
        )

        if (activeList.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Category,
                title = "No active ${activeType.label.lowercase()} categories",
                subtitle = "Create a category above or restore an archived one below."
            )
        } else {
            GroupedCardContainer {
                activeList.forEachIndexed { index, cat ->
                    if (index > 0) GroupedCardDivider()
                    CategoryManagerRow(
                        category = cat,
                        isArchived = false,
                        onToggleArchive = { onSetArchived(cat.id, true) }
                    )
                }
            }
        }

        if (archivedList.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            SectionMicroHeader(title = "Archived (${archivedList.size})")
            GroupedCardContainer {
                archivedList.forEachIndexed { index, cat ->
                    if (index > 0) GroupedCardDivider()
                    CategoryManagerRow(
                        category = cat,
                        isArchived = true,
                        onToggleArchive = { onSetArchived(cat.id, false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryManagerRow(
    category: CategoryModel,
    isArchived: Boolean,
    onToggleArchive: () -> Unit
) {
    val dotColor = parseColorHex(category.colorHex, MaterialTheme.colorScheme.primary)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isArchived) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = category.budgetGroup.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        MoneyHeaderIconButton(
            icon = if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
            contentDescription = if (isArchived) "Restore ${category.name}" else "Archive ${category.name}",
            onClick = onToggleArchive
        )
    }
}

private fun parseColorHex(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)
