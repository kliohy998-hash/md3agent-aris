package dev.huecoder.md3agent.feature.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Delete_sweep
import com.composables.icons.materialsymbols.rounded.Edit
import com.composables.icons.materialsymbols.rounded.Smart_toy
import com.composables.icons.materialsymbols.rounded.Terminal
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.data.chat.ChatLook
import dev.huecoder.md3agent.data.settings.VirtualComputerAgentConfig
import dev.huecoder.md3agent.data.settings.VirtualComputerProvider
import dev.huecoder.md3agent.ui.components.AppBottomSheet
import dev.huecoder.md3agent.ui.components.ChatBadge
import dev.huecoder.md3agent.ui.components.SectionHeader

@Composable
fun AgentPanelSheet(
    agentName: String,
    modelText: String?,
    prompt: String,
    vmConfig: VirtualComputerAgentConfig,
    look: ChatLook = ChatLook.Default,
    onDismiss: () -> Unit,
    onOpenVirtualComputer: () -> Unit,
    onEditAgent: () -> Unit,
    onPickModel: () -> Unit,
    onOpenConversation: (() -> Unit)? = null,
    onClearConversation: (() -> Unit)? = null,
) {
    var confirmingClear by rememberSaveable { mutableStateOf(false) }
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ChatBadge(look, size = 64.dp)
            Spacer(Modifier.height(10.dp))
            Text(agentName, style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(
                modelText?.takeIf { it.isNotBlank() } ?: stringResource(R.string.aris_agent_model_unknown),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            SectionHeader(stringResource(R.string.aris_agent_prompt), Modifier.align(Alignment.Start))
            Text(
                prompt.ifBlank { stringResource(R.string.aris_agent_model_unknown) },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.Start).padding(start = 12.dp, end = 12.dp),
            )
            SectionHeader(stringResource(R.string.aris_vm_title), Modifier.align(Alignment.Start))
            Row(
                Modifier.align(Alignment.Start).padding(start = 12.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(MaterialSymbols.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(vmStatusText(vmConfig), style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                if (vmConfig.sandboxId.isBlank()) stringResource(R.string.aris_vm_sandbox_none)
                else stringResource(R.string.aris_vm_sandbox, vmConfig.sandboxId.take(16)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Start).padding(start = 40.dp, end = 12.dp, top = 4.dp),
            )
            Spacer(Modifier.height(18.dp))
            Button(onClick = onOpenVirtualComputer, modifier = Modifier.fillMaxWidth()) {
                Icon(MaterialSymbols.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.aris_agent_open_virtual_computer), modifier = Modifier.padding(start = 8.dp))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onEditAgent, modifier = Modifier.fillMaxWidth()) {
                Icon(MaterialSymbols.Rounded.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.aris_agent_edit), modifier = Modifier.padding(start = 8.dp))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onPickModel, modifier = Modifier.fillMaxWidth()) {
                Icon(MaterialSymbols.Rounded.Smart_toy, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.aris_agent_provider_model), modifier = Modifier.padding(start = 8.dp))
            }
            onOpenConversation?.let { open ->
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = open, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.aris_agent_open_conversation))
                }
            }
            onClearConversation?.let { clear ->
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { confirmingClear = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        MaterialSymbols.Rounded.Delete_sweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        stringResource(R.string.aris_clear_conversation),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmingClear && onClearConversation != null) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text(stringResource(R.string.aris_clear_conversation_title)) },
            text = { Text(stringResource(R.string.aris_clear_conversation_body)) },
            confirmButton = {
                TextButton(onClick = { confirmingClear = false; onClearConversation() }) {
                    Text(stringResource(R.string.aris_clear_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) {
                    Text(stringResource(R.string.home_delete_chat_cancel))
                }
            },
        )
    }
}

@Composable
private fun vmStatusText(config: VirtualComputerAgentConfig): String = when {
    config.provider == VirtualComputerProvider.NONE -> stringResource(R.string.aris_vm_status_none)
    !config.isConfigured -> stringResource(R.string.aris_vm_status_no_key)
    config.workEnabled -> stringResource(R.string.aris_vm_status_on)
    else -> stringResource(R.string.aris_vm_status_off)
}
