package net.zzr.thunderbird.translate.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.thunderbird.components.ui.bolt.atom.DividerHorizontal
import net.thunderbird.components.ui.bolt.atom.button.ButtonOutlined
import net.thunderbird.components.ui.bolt.atom.button.ButtonText
import net.thunderbird.components.ui.bolt.atom.card.CardOutlined
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.atom.text.TextBodySmall
import net.thunderbird.components.ui.bolt.atom.text.TextTitleSmall
import net.thunderbird.components.ui.bolt.organism.AlertDialog
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.zzr.thunderbird.translate.R

/**
 * Translation result panel rendered below the original message.
 * The translated text is always rendered as plain Compose text, never as HTML.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun TranslationPanel(
    state: TranslationPanelState,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onToggleCollapse: () -> Unit,
    onCancel: () -> Unit,
    onAcceptConsent: () -> Unit,
    onDeclineConsent: () -> Unit,
    onOpenSettings: () -> Unit,
    onChangeEngine: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.visible) return
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        DividerHorizontal()
        CardOutlined(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TextTitleSmall(text = stringResource(R.string.tt_panel_title))
                when (state.status) {
                    TranslationPanelStatus.LOADING -> {
                        TextBodyMedium(text = stringResource(R.string.tt_loading))
                        Row { ButtonText(text = stringResource(R.string.tt_cancel), onClick = onCancel) }
                    }

                    TranslationPanelStatus.AWAITING_CONSENT -> {
                        TextTitleSmall(text = stringResource(R.string.tt_privacy_title))
                        TextBodyMedium(
                            text = stringResource(
                                R.string.tt_privacy_body_providers,
                                state.consentEngineNames.joinToString(", "),
                            ),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ButtonOutlined(text = stringResource(R.string.tt_privacy_accept), onClick = onAcceptConsent)
                            ButtonText(text = stringResource(R.string.tt_cancel), onClick = onDeclineConsent)
                        }
                    }

                    TranslationPanelStatus.NEEDS_CONFIGURATION -> {
                        TextBodyMedium(text = state.errorMessage ?: stringResource(R.string.tt_needs_configuration))
                        Row {
                            ButtonOutlined(text = stringResource(R.string.tt_open_settings), onClick = onOpenSettings)
                        }
                    }

                    TranslationPanelStatus.FAILED, TranslationPanelStatus.CANCELLED -> {
                        val fallback = if (state.status == TranslationPanelStatus.CANCELLED) {
                            stringResource(R.string.tt_cancelled)
                        } else {
                            stringResource(R.string.tt_failed)
                        }
                        TextBodyMedium(text = state.errorMessage ?: fallback, color = BoltTheme.colors.error)
                        ChangeEngineRow(state, onChangeEngine)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ButtonOutlined(text = stringResource(R.string.tt_retry), onClick = onRetry)
                            ButtonText(text = stringResource(R.string.tt_open_settings), onClick = onOpenSettings)
                        }
                    }

                    TranslationPanelStatus.SUCCESS, TranslationPanelStatus.CACHE_HIT -> {
                        if (state.usedFallback) {
                            TextBodySmall(
                                text = state.fallbackReason ?: stringResource(R.string.tt_fallback_banner),
                                color = BoltTheme.colors.error,
                            )
                        }
                        val engineLabel = buildString {
                            append(stringResource(R.string.tt_engine_label, state.providerName))
                            state.model?.takeIf { it.isNotBlank() }?.let {
                                append(" · ")
                                append(stringResource(R.string.tt_model_label, it))
                            }
                        }
                        TextBodySmall(text = engineLabel)
                        if (state.status == TranslationPanelStatus.CACHE_HIT) {
                            TextBodySmall(text = stringResource(R.string.tt_cache_hit))
                        }
                        ChangeEngineRow(state, onChangeEngine)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ButtonText(
                                text = stringResource(R.string.tt_copy),
                                onClick = {
                                    copyToClipboard(context, state.translatedText)
                                    onCopy()
                                },
                            )
                            ButtonText(text = stringResource(R.string.tt_retranslate), onClick = onRetry)
                            ButtonText(
                                text = stringResource(
                                    if (state.collapsed) R.string.tt_expand else R.string.tt_collapse,
                                ),
                                onClick = onToggleCollapse,
                            )
                        }
                    }

                    TranslationPanelStatus.NOT_STARTED -> Unit
                }
            }
        }
    }
}

@Composable
private fun ChangeEngineRow(state: TranslationPanelState, onChangeEngine: (String?) -> Unit) {
    if (state.engineChoices.isEmpty()) return
    var showDialog by remember { mutableStateOf(false) }
    Row { ButtonText(text = stringResource(R.string.tt_change_engine), onClick = { showDialog = true }) }
    if (showDialog) {
        AlertDialog(
            title = stringResource(R.string.tt_change_engine),
            confirmText = stringResource(R.string.tt_cancel),
            onConfirmClick = { showDialog = false },
            onDismissRequest = { showDialog = false },
        ) {
            Column {
                ButtonText(
                    text = stringResource(R.string.tt_engine_auto) + if (state.selectedEngineId == null) " ✓" else "",
                    onClick = {
                        showDialog = false
                        onChangeEngine(null)
                    },
                )
                state.engineChoices.forEach { engine ->
                    val suffix = if (!engine.apiKeyConfigured) "（" + stringResource(R.string.tt_status_not_configured) + "）" else ""
                    ButtonText(
                        text = engine.displayName + suffix + if (state.selectedEngineId == engine.id) " ✓" else "",
                        onClick = {
                            showDialog = false
                            onChangeEngine(engine.id)
                        },
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("translation", text))
    Toast.makeText(context, R.string.tt_copied, Toast.LENGTH_SHORT).show()
}

fun translationSettingsIntent(context: Context): Intent =
    Intent(context, TranslationSettingsActivity::class.java)
