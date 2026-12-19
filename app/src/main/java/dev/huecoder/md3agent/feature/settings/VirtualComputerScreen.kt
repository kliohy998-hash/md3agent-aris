package dev.huecoder.md3agent.feature.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Dns
import com.composables.icons.materialsymbols.rounded.Terminal
import dev.huecoder.md3agent.App
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.data.settings.VirtualComputerAgentConfig
import dev.huecoder.md3agent.data.settings.VirtualComputerProvider
import dev.huecoder.md3agent.data.virtualcomputer.VirtualComputerClient
import dev.huecoder.md3agent.data.virtualcomputer.VmErrorKind
import dev.huecoder.md3agent.data.virtualcomputer.VmException
import dev.huecoder.md3agent.ui.components.DropdownOption
import dev.huecoder.md3agent.ui.components.FormField
import dev.huecoder.md3agent.ui.components.SaveAction
import dev.huecoder.md3agent.ui.components.SettingsScaffold
import kotlinx.coroutines.launch

private const val E2B_OFFICIAL_URL = "https://e2b.dev"
private const val INSTABOX_OFFICIAL_URL = "https://instabox.sh"

@Composable
fun VirtualComputerScreen(agentId: String?, onBack: () -> Unit) {
    val container = (LocalContext.current.applicationContext as App).container
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf<VirtualComputerAgentConfig?>(null) }
    var resolvedAgentId by remember { mutableStateOf<String?>(null) }
    var agentName by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf(VirtualComputerProvider.NONE) }
    var workEnabled by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf("") }
    var keyCleared by remember { mutableStateOf(false) }
    var sandboxIdSaved by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val current = container.settings.current()
        val agent = current.agents.resolve(agentId)
        resolvedAgentId = agent.id
        agentName = agent.name
        val config = current.virtualComputer.forAgent(agent.id)
        loaded = config
        provider = config.provider
        workEnabled = config.workEnabled
        sandboxIdSaved = config.sandboxId
    }

    val savedConfig = loaded
    val effectiveKey = when {
        keyDraft.isNotBlank() -> keyDraft.trim()
        keyCleared -> ""
        else -> savedConfig?.apiKey.orEmpty()
    }
    val hasSavedKey = keyDraft.isBlank() && !keyCleared && !savedConfig?.apiKey.isNullOrBlank()
    val isDirty = savedConfig != null && (
        provider != savedConfig.provider || workEnabled != savedConfig.workEnabled || keyDraft.isNotBlank() || keyCleared
    )
    val save = savedConfig?.let {
        SaveAction(isDirty = isDirty, canSave = true) {
            val id = resolvedAgentId
            if (id == null) return@SaveAction
            scope.launch {
                val updated = VirtualComputerAgentConfig(
                    provider = provider,
                    apiKey = effectiveKey,
                    sandboxId = if (provider == savedConfig.provider) sandboxIdSaved else "",
                    workEnabled = workEnabled,
                )
                container.settings.updateVirtualComputer { settings -> settings.withAgent(id, updated) }
                loaded = updated
                sandboxIdSaved = updated.sandboxId
                keyDraft = ""
                keyCleared = false
                onBack()
            }
        }
    }

    fun openOfficialSite() {
        val url = when (provider) {
            VirtualComputerProvider.E2B -> E2B_OFFICIAL_URL
            VirtualComputerProvider.INSTABOX -> INSTABOX_OFFICIAL_URL
            VirtualComputerProvider.NONE -> return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            notice = context.getString(R.string.aris_vm_no_open)
        }
    }

    SettingsScaffold(stringResource(R.string.aris_vm_title), onBack, save = save) { padding ->
        val current = savedConfig ?: return@SettingsScaffold
        Column(Modifier.settingsPage(padding)) {
            Text(
                stringResource(R.string.aris_vm_agent, agentName),
                style = MaterialTheme.typography.titleMediumEmphasized,
                modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
            )
            SectionCaption(
                when {
                    provider == VirtualComputerProvider.NONE -> stringResource(R.string.aris_vm_status_none)
                    effectiveKey.isBlank() -> stringResource(R.string.aris_vm_status_no_key)
                    workEnabled -> stringResource(R.string.aris_vm_status_on)
                    else -> stringResource(R.string.aris_vm_status_off)
                },
            )
            CardGroup {
                card {
                    MenuCard(
                        icon = MaterialSymbols.Rounded.Dns,
                        title = stringResource(R.string.aris_vm_provider),
                        options = listOf(
                            DropdownOption(VirtualComputerProvider.NONE, context.getString(R.string.aris_vm_provider_none)),
                            DropdownOption(VirtualComputerProvider.E2B, context.getString(R.string.aris_vm_provider_e2b)),
                            DropdownOption(VirtualComputerProvider.INSTABOX, context.getString(R.string.aris_vm_provider_instabox)),
                        ),
                        selected = provider,
                        onSelect = { provider = it },
                        shape = it,
                    )
                }
                card { shape ->
                    SwitchCard(
                        icon = MaterialSymbols.Rounded.Terminal,
                        title = stringResource(R.string.aris_vm_work_title),
                        summary = stringResource(R.string.aris_vm_work_summary),
                        checked = workEnabled,
                        onCheckedChange = { workEnabled = it },
                        shape = shape,
                    )
                }
                card { shape ->
                    FieldsCard(shape) {
                        FormField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it; if (it.isNotBlank()) keyCleared = false },
                            label = stringResource(R.string.aris_vm_api_key),
                            placeholder = if (hasSavedKey) stringResource(R.string.aris_vm_key_saved) else null,
                            supportingText = if (hasSavedKey) stringResource(R.string.aris_vm_key_saved_hint) else stringResource(R.string.aris_vm_key_hint),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!current.apiKey.isNullOrBlank() && !keyCleared) {
                            TextButton(onClick = { keyCleared = true; keyDraft = "" }) {
                                Text(stringResource(R.string.aris_vm_clear_key))
                            }
                        }
                    }
                }
            }
            SectionCaption(stringResource(R.string.aris_vm_cost_warning), Modifier.padding(top = 12.dp))
            CardGroup(Modifier.padding(top = 4.dp)) {
                card { shape ->
                    FieldsCard(shape) {
                        val loginEnabled = provider != VirtualComputerProvider.NONE
                        Button(onClick = { openOfficialSite() }, enabled = loginEnabled, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.aris_vm_login_google))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { openOfficialSite() }, enabled = loginEnabled, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.aris_vm_login_email))
                        }
                        Text(
                            stringResource(R.string.aris_vm_login_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                card { shape ->
                    FieldsCard(shape) {
                        val testEnabled = provider != VirtualComputerProvider.NONE && effectiveKey.isNotBlank() && !busy && resolvedAgentId != null
                        Button(
                            onClick = {
                                val id = resolvedAgentId ?: return@Button
                                busy = true
                                notice = null
                                scope.launch {
                                    try {
                                        val config = VirtualComputerAgentConfig(
                                            provider = provider,
                                            apiKey = effectiveKey,
                                            sandboxId = if (provider == current.provider) sandboxIdSaved else "",
                                            workEnabled = workEnabled,
                                        )
                                        val result = VirtualComputerClient(container.httpClients).testConnection(config, id)
                                        val updated = config.copy(sandboxId = result.sandboxId)
                                        container.settings.updateVirtualComputer { settings -> settings.withAgent(id, updated) }
                                        loaded = updated
                                        sandboxIdSaved = result.sandboxId
                                        keyDraft = ""
                                        keyCleared = false
                                        notice = context.getString(R.string.aris_vm_test_ok, result.output)
                                    } catch (e: VmException) {
                                        notice = when (e.kind) {
                                            VmErrorKind.UNAUTHORIZED -> context.getString(R.string.aris_vm_test_unauthorized, e.httpCode ?: 0)
                                            else -> context.getString(R.string.aris_vm_test_failed, e.kind.name, e.message ?: "")
                                        }
                                    } catch (e: Exception) {
                                        notice = context.getString(R.string.aris_vm_test_failed, e.javaClass.simpleName, e.message ?: "")
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            enabled = testEnabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(if (busy) R.string.aris_vm_testing else R.string.aris_vm_test))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val id = resolvedAgentId ?: return@OutlinedButton
                                busy = true
                                notice = null
                                scope.launch {
                                    try {
                                        val config = VirtualComputerAgentConfig(
                                            provider = provider,
                                            apiKey = effectiveKey,
                                            sandboxId = sandboxIdSaved,
                                            workEnabled = workEnabled,
                                        )
                                        val deleted = VirtualComputerClient(container.httpClients).stopComputer(config)
                                        val cleared = config.copy(sandboxId = "")
                                        container.settings.updateVirtualComputer { settings -> settings.withAgent(id, cleared) }
                                        loaded = cleared
                                        sandboxIdSaved = ""
                                        notice = context.getString(if (deleted) R.string.aris_vm_stopped_e2b else R.string.aris_vm_stopped_instabox)
                                    } catch (e: VmException) {
                                        notice = context.getString(R.string.aris_vm_stop_failed, e.kind.name, e.message ?: "")
                                    } catch (e: Exception) {
                                        notice = context.getString(R.string.aris_vm_stop_failed, e.javaClass.simpleName, e.message ?: "")
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            enabled = sandboxIdSaved.isNotBlank() && provider != VirtualComputerProvider.NONE && effectiveKey.isNotBlank() && !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.aris_vm_stop))
                        }
                        Text(
                            if (sandboxIdSaved.isBlank()) stringResource(R.string.aris_vm_sandbox_none)
                            else stringResource(R.string.aris_vm_sandbox, sandboxIdSaved.take(16)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        notice?.let { text ->
                            Text(
                                text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
