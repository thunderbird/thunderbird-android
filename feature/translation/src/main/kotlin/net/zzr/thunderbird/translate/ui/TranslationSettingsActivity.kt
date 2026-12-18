package net.zzr.thunderbird.translate.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.thunderbird.components.ui.bolt.atom.DividerHorizontal
import net.thunderbird.components.ui.bolt.atom.Surface
import net.thunderbird.components.ui.bolt.atom.button.ButtonFilled
import net.thunderbird.components.ui.bolt.atom.button.ButtonOutlined
import net.thunderbird.components.ui.bolt.atom.button.ButtonText
import net.thunderbird.components.ui.bolt.atom.button.RadioButton
import net.thunderbird.components.ui.bolt.atom.card.CardOutlined
import net.thunderbird.components.ui.bolt.atom.text.TextBodyMedium
import net.thunderbird.components.ui.bolt.atom.text.TextBodySmall
import net.thunderbird.components.ui.bolt.atom.text.TextTitleMedium
import net.thunderbird.components.ui.bolt.atom.text.TextTitleSmall
import net.thunderbird.components.ui.bolt.atom.textfield.TextFieldOutlined
import net.thunderbird.components.ui.bolt.atom.textfield.TextFieldOutlinedPassword
import net.thunderbird.components.ui.bolt.theme.thunderbird.ThunderbirdBoltTheme
import net.zzr.thunderbird.translate.R
import net.zzr.thunderbird.translate.api.EngineKind
import net.zzr.thunderbird.translate.api.PrimaryEngineChoice
import net.zzr.thunderbird.translate.internal.TranslationManager
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore.StoredEngine
import org.koin.android.ext.android.inject

class TranslationSettingsActivity : ComponentActivity() {
    private val store: TranslationSettingsStore by inject()
    private val manager: TranslationManager by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { store.ensureDefaults() }
        setContent {
            ThunderbirdBoltTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TranslationSettingsScreen(
                        store = store,
                        manager = manager,
                        onMessage = { msg -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show() },
                        onBack = { finish() },
                    )
                }
            }
        }
    }
}

private fun kindLabel(kind: EngineKind): String = when (kind) {
    EngineKind.GOOGLE -> "Google Cloud Translation"
    EngineKind.BAIDU -> "百度翻译"
    EngineKind.OPENAI_COMPATIBLE -> "OpenAI 兼容 AI"
    EngineKind.CUSTOM -> "自定义 API"
}

private fun hasAppId(e: StoredEngine) = !e.appId.isNullOrBlank() || e.hasStoredSecret("appId")
private fun hasAppSecret(e: StoredEngine) = !e.appSecret.isNullOrBlank() || e.hasStoredSecret("appSecret")
private fun hasApiKey(e: StoredEngine) = !e.apiKey.isNullOrBlank() || e.hasStoredSecret("apiKey")

private fun isConfigured(e: StoredEngine): Boolean = when (e.kind) {
    EngineKind.BAIDU -> hasAppId(e) && hasAppSecret(e)
    EngineKind.GOOGLE -> hasApiKey(e)
    EngineKind.OPENAI_COMPATIBLE -> !e.endpoint.isNullOrBlank() && !e.model.isNullOrBlank()
    EngineKind.CUSTOM -> !e.endpoint.isNullOrBlank()
}

@Suppress("LongMethod")
@Composable
private fun TranslationSettingsScreen(
    store: TranslationSettingsStore,
    manager: TranslationManager,
    onMessage: (String) -> Unit,
    onBack: () -> Unit,
) {
    var primary by remember { mutableStateOf(store.getPrimaryEngineChoice()) }
    var fallbackId by remember { mutableStateOf(store.getFallbackEngineId()) }
    var configs by remember { mutableStateOf(store.listConfigs()) }
    var editingId by remember { mutableStateOf<String?>(null) }
    val testResults = remember { mutableStateMapOf<String, String>() }
    val testing = remember { mutableStateMapOf<String, Boolean>() }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonText(text = stringResource(R.string.tt_back), onClick = onBack)
            TextTitleMedium(text = stringResource(R.string.tt_settings_title))
        }
        TextBodySmall(text = stringResource(R.string.tt_privacy_body))
        TextBodySmall(text = stringResource(R.string.tt_settings_rules))

        DividerHorizontal()
        TextTitleSmall(text = stringResource(R.string.tt_primary_engine_choose))
        RadioButton(
            selected = primary == PrimaryEngineChoice.GOOGLE,
            label = "Google 翻译",
            onClick = {
                primary = PrimaryEngineChoice.GOOGLE
                store.setPrimaryEngineChoice(PrimaryEngineChoice.GOOGLE)
            },
        )
        RadioButton(
            selected = primary == PrimaryEngineChoice.BAIDU,
            label = "百度翻译",
            onClick = {
                primary = PrimaryEngineChoice.BAIDU
                store.setPrimaryEngineChoice(PrimaryEngineChoice.BAIDU)
            },
        )
        if (primary == null) {
            TextBodySmall(text = stringResource(R.string.tt_primary_not_chosen))
        }

        DividerHorizontal()
        TextTitleSmall(text = stringResource(R.string.tt_fallback_engine_choose))
        val fallbackCandidates = configs.filter {
            it.kind == EngineKind.OPENAI_COMPATIBLE || it.kind == EngineKind.CUSTOM
        }
        RadioButton(
            selected = fallbackId == null,
            label = stringResource(R.string.tt_fallback_none),
            onClick = {
                fallbackId = null
                store.setFallbackEngineId(null)
            },
        )
        fallbackCandidates.forEach { cfg ->
            RadioButton(
                selected = fallbackId == cfg.id,
                label = cfg.displayName + "（" + kindLabel(cfg.kind) + "）",
                onClick = {
                    fallbackId = cfg.id
                    store.setFallbackEngineId(cfg.id)
                },
            )
        }

        DividerHorizontal()
        TextTitleSmall(text = stringResource(R.string.tt_engine_configs))
        configs.forEach { cfg ->
            CardOutlined(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextTitleSmall(text = cfg.displayName)
                    TextBodySmall(
                        text = kindLabel(cfg.kind) + " · " + stringResource(
                            if (isConfigured(cfg)) R.string.tt_status_configured else R.string.tt_status_not_configured,
                        ),
                    )
                    if (editingId == cfg.id) {
                        EngineEditor(
                            initial = cfg,
                            onSave = { updated ->
                                val saved = try {
                                    store.upsert(updated)
                                    true
                                } catch (e: IllegalStateException) {
                                    onMessage(e.message ?: "保存失败")
                                    false
                                }
                                if (saved) {
                                    configs = store.listConfigs()
                                    editingId = null
                                    testResults.remove(cfg.id)
                                    onMessage("已保存 " + updated.displayName)
                                }
                            },
                            onCancel = { editingId = null },
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ButtonOutlined(
                                text = stringResource(R.string.tt_edit),
                                onClick = { editingId = cfg.id },
                            )
                            ButtonOutlined(
                                text = stringResource(R.string.tt_test_response),
                                enabled = testing[cfg.id] != true,
                                onClick = {
                                    testing[cfg.id] = true
                                    testResults[cfg.id] = "测试中…"
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { manager.testEngine(cfg.id) }
                                        testResults[cfg.id] = result.fold(
                                            { "成功：" + it },
                                            { "失败：" + (it.message ?: it.toString()) },
                                        )
                                        testing[cfg.id] = false
                                    }
                                },
                            )
                            if (cfg.kind == EngineKind.CUSTOM || cfg.kind == EngineKind.OPENAI_COMPATIBLE) {
                                ButtonText(
                                    text = stringResource(R.string.tt_delete),
                                    onClick = {
                                        store.delete(cfg.id)
                                        configs = store.listConfigs()
                                        fallbackId = store.getFallbackEngineId()
                                        testResults.remove(cfg.id)
                                    },
                                )
                            }
                        }
                        testResults[cfg.id]?.let { TextBodyMedium(text = it) }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonFilled(
                text = stringResource(R.string.tt_add_openai),
                onClick = {
                    val created = StoredEngine(
                        id = "openai-" + UUID.randomUUID().toString(),
                        kind = EngineKind.OPENAI_COMPATIBLE,
                        displayName = "OpenAI 兼容接口 " + (configs.count { it.kind == EngineKind.OPENAI_COMPATIBLE } + 1),
                    )
                    store.upsert(created)
                    configs = store.listConfigs()
                    editingId = created.id
                },
            )
            ButtonFilled(
                text = stringResource(R.string.tt_add_custom),
                onClick = {
                    val created = StoredEngine(
                        id = "custom-" + UUID.randomUUID().toString(),
                        kind = EngineKind.CUSTOM,
                        displayName = "自定义 API " + (configs.count { it.kind == EngineKind.CUSTOM } + 1),
                    )
                    store.upsert(created)
                    configs = store.listConfigs()
                    editingId = created.id
                },
            )
        }

        DividerHorizontal()
        TextTitleSmall(text = stringResource(R.string.tt_privacy_title))
        val accepted = configs.filter { store.privacyAccepted(it.id) }
        if (accepted.isEmpty()) {
            TextBodySmall(text = stringResource(R.string.tt_privacy_none_accepted))
        }
        accepted.forEach { cfg ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextBodyMedium(text = cfg.displayName, modifier = Modifier.padding(top = 12.dp))
                ButtonText(
                    text = stringResource(R.string.tt_privacy_revoke),
                    onClick = {
                        store.revokePrivacy(cfg.id)
                        configs = store.listConfigs()
                    },
                )
            }
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun EngineEditor(
    initial: StoredEngine,
    onSave: (StoredEngine) -> Unit,
    onCancel: () -> Unit,
) {
    var name by remember(initial.id) { mutableStateOf(initial.displayName) }
    var endpoint by remember(initial.id) { mutableStateOf(initial.endpoint.orEmpty()) }
    var model by remember(initial.id) { mutableStateOf(initial.model.orEmpty()) }
    // Secrets are never echoed back; blank means "keep the saved value".
    var apiKey by remember(initial.id) { mutableStateOf("") }
    var appId by remember(initial.id) { mutableStateOf(initial.appId.orEmpty()) }
    var appSecret by remember(initial.id) { mutableStateOf("") }
    var clearKey by remember(initial.id) { mutableStateOf(false) }

    val savedKeyHint = stringResource(R.string.tt_secret_saved_hint)
    val emptyHint = stringResource(R.string.tt_secret_empty_hint)
    val unreadableHint = stringResource(R.string.tt_secret_unreadable_hint)

    fun secretHint(saved: Boolean, unreadable: Boolean) = when {
        unreadable -> unreadableHint
        saved -> savedKeyHint
        else -> emptyHint
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextFieldOutlined(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.tt_field_name),
            modifier = Modifier.fillMaxWidth(),
        )
        TextFieldOutlined(
            value = endpoint,
            onValueChange = { endpoint = it },
            label = stringResource(
                if (initial.kind == EngineKind.OPENAI_COMPATIBLE) R.string.tt_field_endpoint_openai else R.string.tt_field_endpoint,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (initial.kind == EngineKind.OPENAI_COMPATIBLE || initial.kind == EngineKind.CUSTOM) {
            TextFieldOutlined(
                value = model,
                onValueChange = { model = it },
                label = stringResource(R.string.tt_field_model),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (initial.kind == EngineKind.BAIDU) {
            TextFieldOutlined(
                value = appId,
                onValueChange = { appId = it },
                label = "APP ID",
                modifier = Modifier.fillMaxWidth(),
            )
            TextFieldOutlinedPassword(
                value = appSecret,
                onValueChange = { appSecret = it },
                label = stringResource(R.string.tt_field_baidu_secret),
                modifier = Modifier.fillMaxWidth(),
            )
            TextBodySmall(text = secretHint(hasAppSecret(initial), "appSecret" in initial.unreadableSecrets))
        } else {
            TextFieldOutlinedPassword(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = "API Key",
                modifier = Modifier.fillMaxWidth(),
            )
            TextBodySmall(text = secretHint(hasApiKey(initial), "apiKey" in initial.unreadableSecrets))
        }
        if (hasApiKey(initial) || hasAppSecret(initial)) {
            Row {
                ButtonText(
                    text = stringResource(if (clearKey) R.string.tt_clear_secret_marked else R.string.tt_clear_secret),
                    onClick = { clearKey = !clearKey },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonFilled(
                text = stringResource(R.string.tt_save),
                onClick = {
                    val newApiKey = when {
                        clearKey -> null
                        apiKey.isNotBlank() -> apiKey.trim()
                        else -> initial.apiKey
                    }
                    val newSecret = when {
                        clearKey -> null
                        appSecret.isNotBlank() -> appSecret.trim()
                        else -> initial.appSecret
                    }
                    onSave(
                        initial.copy(
                            displayName = name.ifBlank { initial.displayName },
                            endpoint = endpoint.trim().ifBlank { null },
                            model = model.trim().ifBlank { null },
                            apiKey = newApiKey,
                            appId = appId.trim().ifBlank { null },
                            appSecret = newSecret,
                            clearedSecrets = if (clearKey) setOf("apiKey", "appSecret") else emptySet(),
                        ),
                    )
                },
            )
            ButtonText(text = stringResource(R.string.tt_cancel), onClick = onCancel)
        }
        TextBodySmall(text = stringResource(R.string.tt_save_then_test))
    }
}
