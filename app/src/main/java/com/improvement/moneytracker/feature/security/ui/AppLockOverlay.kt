package com.improvement.moneytracker.feature.security.ui

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.ui.components.MoneyPrimaryButton
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme
import com.improvement.moneytracker.ui.theme.financeColors

private const val PIN_LENGTH = 4

/**
 * Full-screen Compose app lock gate supporting platform Biometric / Device Credential
 * authentication (`android.hardware.biometrics.BiometricPrompt`) and an optional 4-digit PIN pad.
 */
@Composable
fun AppLockOverlay(
    hasPin: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    autoPromptBiometric: Boolean = true
) {
    val context = LocalContext.current
    val finance = MaterialTheme.financeColors

    var pinInput by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val canUseBiometric = remember(context) {
        canAuthenticateWithBiometricsOrCredential(context)
    }

    fun triggerBiometricPrompt() {
        launchPlatformBiometricPrompt(
            context = context,
            onSuccess = {
                errorMessage = null
                onUnlocked()
            },
            onError = { msg ->
                if (!msg.isNullOrBlank()) {
                    errorMessage = msg
                }
            }
        )
    }

    LaunchedEffect(autoPromptBiometric, canUseBiometric) {
        if (autoPromptBiometric && canUseBiometric) {
            triggerBiometricPrompt()
        }
    }

    fun submitDigit(digit: String) {
        if (pinInput.length >= PIN_LENGTH) return
        val next = pinInput + digit
        pinInput = next
        errorMessage = null
        if (next.length == PIN_LENGTH) {
            if (onVerifyPin(next)) {
                pinInput = ""
                errorMessage = null
                onUnlocked()
            } else {
                pinInput = ""
                errorMessage = "Incorrect PIN. Try again."
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Brand emblem
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(MoneyTokens.CardCornerRadius))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Unlock MoneyTracker",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (hasPin) {
                            "Enter your 4-digit PIN or use device biometrics"
                        } else {
                            "Verify with device biometrics or screen lock"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                if (hasPin) {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Animated 4-dot PIN indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(PIN_LENGTH) { idx ->
                            val filled = idx < pinInput.length
                            val dotColor by animateColorAsState(
                                targetValue = when {
                                    errorMessage != null -> finance.expenseRed
                                    filled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                animationSpec = tween(durationMillis = 150),
                                label = "pinDotColor_$idx"
                            )
                            val dotScale by animateFloatAsState(
                                targetValue = if (filled) 1.2f else 1f,
                                animationSpec = tween(durationMillis = 150),
                                label = "pinDotScale_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .scale(dotScale)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = finance.expenseRed,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // 4-digit circular PIN Pad (48.dp+ keys, tabular numerals)
                    PinKeypadGrid(
                        showBiometricKey = canUseBiometric,
                        canBackspace = pinInput.isNotEmpty(),
                        onDigit = ::submitDigit,
                        onBackspace = {
                            if (pinInput.isNotEmpty()) {
                                pinInput = pinInput.dropLast(1)
                                errorMessage = null
                            }
                        },
                        onBiometric = ::triggerBiometricPrompt
                    )
                } else {
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = finance.expenseRed,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MoneyPrimaryButton(
                        onClick = {
                            if (canUseBiometric) {
                                triggerBiometricPrompt()
                            } else {
                                onUnlocked()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (canUseBiometric) "Unlock with Biometrics" else "Continue",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (hasPin && canUseBiometric) {
                    MoneyPrimaryButton(
                        onClick = ::triggerBiometricPrompt,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(MoneyTokens.ButtonIconSize)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Use Biometrics / Device Lock",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKeypadGrid(
    showBiometricKey: Boolean,
    canBackspace: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { rowDigits ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowDigits.forEach { digit ->
                    PinDigitCircleButton(
                        digit = digit,
                        onClick = { onDigit(digit) }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBiometricKey) {
                Surface(
                    onClick = onBiometric,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(64.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Unlock with biometrics",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.size(64.dp))
            }

            PinDigitCircleButton(
                digit = "0",
                onClick = { onDigit("0") }
            )

            Surface(
                onClick = onBackspace,
                enabled = canBackspace,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(64.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer.copy(
                    alpha = if (canBackspace) 1f else 0.45f
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Delete digit",
                        tint = if (canBackspace) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PinDigitCircleButton(
    digit: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(64.dp)
            .semantics { contentDescription = "Digit $digit" },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.financeColors.cardBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun canAuthenticateWithBiometricsOrCredential(context: Context): Boolean {
    return runCatching {
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        val authenticators =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)
}

private fun launchPlatformBiometricPrompt(
    context: Context,
    onSuccess: () -> Unit,
    onError: (String?) -> Unit
) {
    runCatching {
        val authenticators =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val prompt = BiometricPrompt.Builder(context)
            .setTitle("Unlock MoneyTracker")
            .setSubtitle("Confirm your identity to access your finances")
            .setAllowedAuthenticators(authenticators)
            .build()

        val cancellationSignal = CancellationSignal()
        prompt.authenticate(
            cancellationSignal,
            context.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        onError(errString?.toString())
                    }
                }
            }
        )
    }.onFailure {
        onError("Biometric prompt unavailable. Use your PIN.")
    }
}

@Preview(name = "AppLockOverlay PIN Light", showBackground = true)
@Composable
private fun AppLockOverlayPinLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        AppLockOverlay(
            hasPin = true,
            onVerifyPin = { it == "1234" },
            onUnlocked = {},
            autoPromptBiometric = false
        )
    }
}

@Preview(name = "AppLockOverlay PIN Dark", showBackground = true)
@Composable
private fun AppLockOverlayPinDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        AppLockOverlay(
            hasPin = true,
            onVerifyPin = { it == "1234" },
            onUnlocked = {},
            autoPromptBiometric = false
        )
    }
}
