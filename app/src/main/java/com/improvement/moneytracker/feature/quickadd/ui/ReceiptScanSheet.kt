package com.improvement.moneytracker.feature.quickadd.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.improvement.moneytracker.core.designsystem.EmptyStatePanel
import com.improvement.moneytracker.core.designsystem.LocalReceiptPhoto
import com.improvement.moneytracker.core.model.AnalysisSource
import com.improvement.moneytracker.ui.components.CurrencyFormatter
import com.improvement.moneytracker.ui.components.GroupedCardContainer
import com.improvement.moneytracker.ui.components.GroupedCardDivider
import com.improvement.moneytracker.ui.components.MoneyFilterPill
import com.improvement.moneytracker.ui.components.MoneyModalBottomSheet
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.components.MoneySecondaryTonalButton
import com.improvement.moneytracker.ui.components.RichCurrencyText
import com.improvement.moneytracker.ui.components.SectionMicroHeader
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.financeColors

@Composable
fun ReceiptScanSheet(
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ReceiptScanViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var pendingCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var launcherError by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val raw = pendingCaptureUriString
        pendingCaptureUriString = null
        if (success && !raw.isNullOrBlank()) {
            viewModel.onPhotoCaptured(Uri.parse(raw))
        }
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.onGalleryPicked(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.resetDraft()
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ReceiptScanEffect.Saved -> {
                    onSaved(effect.message)
                    onDismiss()
                }
                ReceiptScanEffect.Dismissed -> onDismiss()
                is ReceiptScanEffect.ShowError -> launcherError = effect.message
            }
        }
    }

    ReceiptScanContent(
        uiState = uiState,
        launcherError = launcherError,
        onEvent = viewModel::onEvent,
        onTakePhoto = {
            launcherError = null
            runCatching {
                val uri = viewModel.createTempCaptureUri()
                pendingCaptureUriString = uri.toString()
                takePictureLauncher.launch(uri)
            }.onFailure { err ->
                pendingCaptureUriString = null
                launcherError = if (err is ActivityNotFoundException) {
                    "No camera app available. Pick a photo from Gallery instead."
                } else {
                    err.message ?: "Unable to launch camera."
                }
            }
        },
        onPickGallery = {
            launcherError = null
            try {
                pickGalleryLauncher.launch("image/*")
            } catch (_: ActivityNotFoundException) {
                launcherError = "No photo picker available on this device."
            }
        },
        onOpenSettings = onOpenSettings,
        onDismiss = { viewModel.onEvent(ReceiptScanUiEvent.Cancel) },
        modifier = modifier
    )
}

@VisibleForTesting
@Composable
internal fun ReceiptScanContent(
    uiState: ReceiptScanUiState,
    onEvent: (ReceiptScanUiEvent) -> Unit,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    launcherError: String? = null,
    modifier: Modifier = Modifier
) {
    val success = uiState as? ReceiptScanUiState.Success

    MoneyModalBottomSheet(
        title = "Scan Receipt",
        subtitle = success?.let { "AI itemized split or manual entry" },
        onDismiss = onDismiss,
        modifier = modifier,
        footer = if (success != null) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MoneySecondaryTonalButton(
                        onClick = onDismiss,
                        height = MoneyTokens.PrimaryCtaHeight,
                        modifier = Modifier.weight(0.4f)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    MoneyPrimaryButton(
                        onClick = { onEvent(ReceiptScanUiEvent.SaveSplitExpense) },
                        enabled = !success.isSaving && !success.isAnalyzing,
                        modifier = Modifier.weight(0.6f)
                    ) {
                        Text(
                            text = if (success.isSaving) "Saving..." else "Save Split Expense",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            null
        }
    ) {
        when (uiState) {
            ReceiptScanUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is ReceiptScanUiState.Error -> {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Couldn't open receipt scanner",
                    subtitle = uiState.message,
                    actionLabel = "Retry",
                    onAction = { onEvent(ReceiptScanUiEvent.Retry) }
                )
            }

            is ReceiptScanUiState.Success -> {
                ReceiptScanSuccessBody(
                    state = uiState,
                    launcherError = launcherError,
                    onEvent = onEvent,
                    onTakePhoto = onTakePhoto,
                    onPickGallery = onPickGallery,
                    onOpenSettings = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun ReceiptScanSuccessBody(
    state: ReceiptScanUiState.Success,
    launcherError: String?,
    onEvent: (ReceiptScanUiEvent) -> Unit,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val finance = MaterialTheme.financeColors

    LocalReceiptPhoto(
        photoPath = state.photoPath,
        contentDescription = "Receipt photo preview",
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MoneySecondaryTonalButton(
            onClick = onTakePhoto,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                modifier = Modifier.size(MoneyTokens.ButtonIconSize)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (state.photoPath == null) "Take Photo" else "Retake Photo",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        MoneySecondaryTonalButton(
            onClick = onPickGallery,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                modifier = Modifier.size(MoneyTokens.ButtonIconSize)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Pick Gallery",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (state.isAnalyzing) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp
                )
                Text(
                    text = "Analyzing receipt line items...",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    } else if (state.photoPath != null && (state.errorMessage != null || state.analysisSource == AnalysisSource.DEMO || state.analysisSource == AnalysisSource.MANUAL)) {
        val isError = state.errorMessage != null
        val bannerColor = if (isError) finance.expenseRed else finance.warningAmber
        val bannerText = state.errorMessage ?: state.confidenceNote.ifBlank {
            "Demo receipt scan — add your Gemini or DeepSeek API key in Settings for live parsing."
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MoneyTokens.TonalCornerRadius),
            color = bannerColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.28f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = bannerColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyFilterPill(
                        label = "Retry",
                        selected = false,
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = { onEvent(ReceiptScanUiEvent.RetryAnalysis) }
                    )
                    MoneyFilterPill(
                        label = "Setup Key",
                        selected = true,
                        leadingIcon = Icons.Rounded.Settings,
                        onClick = onOpenSettings
                    )
                }
            }
        }
    }

    if (!launcherError.isNullOrBlank()) {
        Text(
            text = launcherError,
            style = MaterialTheme.typography.labelSmall,
            color = finance.expenseRed,
            fontWeight = FontWeight.SemiBold
        )
    }

    if (state.lineItems.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val checkedCount = state.lineItems.count { it.isChecked }
            SectionMicroHeader(
                title = "Detected Line Items",
                trailingText = "$checkedCount/${state.lineItems.size} selected"
            )
            GroupedCardContainer {
                state.lineItems.forEachIndexed { idx, item ->
                    if (idx > 0) GroupedCardDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Checkbox(
                                checked = item.isChecked,
                                onCheckedChange = { onEvent(ReceiptScanUiEvent.ToggleLineItem(item.index)) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (item.quantity > 1) "${item.name} ×${item.quantity}" else item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.isChecked) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            RichCurrencyText(
                                amountMinor = item.amountMinor,
                                currencyCode = state.currencyCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (item.isChecked) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                masked = false
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 44.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MoneyFilterPill(
                                label = item.categoryName,
                                selected = item.isChecked,
                                onClick = { onEvent(ReceiptScanUiEvent.CycleItemCategory(item.index)) }
                            )
                        }
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionMicroHeader(title = "Wallet")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.wallets, key = { it.wallet.id }) { item ->
                MoneyFilterPill(
                    label = item.wallet.name,
                    selected = item.wallet.id == state.selectedWalletId,
                    onClick = { onEvent(ReceiptScanUiEvent.SelectWallet(item.wallet.id)) }
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = state.merchant,
            onValueChange = { onEvent(ReceiptScanUiEvent.UpdateMerchant(it)) },
            label = { Text("Merchant") },
            singleLine = true,
            shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = state.totalText,
            onValueChange = { onEvent(ReceiptScanUiEvent.UpdateTotalText(it)) },
            label = { Text("Total (${CurrencyFormatter.symbolFor(state.currencyCode)})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(MoneyTokens.SecondaryButtonCornerRadius),
            modifier = Modifier.weight(0.75f)
        )
    }

    if (!state.validationError.isNullOrBlank()) {
        Text(
            text = state.validationError,
            style = MaterialTheme.typography.labelSmall,
            color = finance.expenseRed,
            fontWeight = FontWeight.SemiBold
        )
    }
}
