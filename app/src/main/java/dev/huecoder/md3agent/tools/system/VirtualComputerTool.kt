package dev.huecoder.md3agent.tools.system

import dev.huecoder.md3agent.data.chat.ChatRepository
import dev.huecoder.md3agent.data.settings.SettingsRepository
import dev.huecoder.md3agent.data.settings.ToolPermission
import dev.huecoder.md3agent.data.settings.ToolSettings
import dev.huecoder.md3agent.data.settings.VirtualComputerProvider
import dev.huecoder.md3agent.data.virtualcomputer.VirtualComputerClient
import dev.huecoder.md3agent.data.virtualcomputer.VmException
import dev.huecoder.md3agent.llm.ToolSpec
import dev.huecoder.md3agent.tools.ContextualTool
import dev.huecoder.md3agent.tools.ToolContext
import dev.huecoder.md3agent.tools.ToolOutcome
import dev.huecoder.md3agent.tools.integerProperty
import dev.huecoder.md3agent.tools.objectSchema
import dev.huecoder.md3agent.tools.optionalInt
import dev.huecoder.md3agent.tools.requireString
import dev.huecoder.md3agent.tools.stringProperty
import kotlinx.serialization.json.JsonObject

class VirtualComputerTool(
    private val settingsRepo: SettingsRepository,
    private val chats: ChatRepository,
    private val client: VirtualComputerClient,
) : ContextualTool {
    override val defaultPermission = ToolPermission.OFF

    override val timeoutMs = (MAX_TIMEOUT_S + TIMEOUT_GRACE_S) * MS_PER_SECOND

    override val spec = ToolSpec(
        name = NAME,
        description = "Runs one shell command inside THIS agent's own virtual computer " +
            "(the E2B or Instabox sandbox the user configured for this agent on this device) " +
            "and returns the real stdout, stderr and exit code. Use it when the task needs real " +
            "execution, files or computation. Files written in the sandbox persist between calls " +
            "in the same sandbox. Run one command per call and actually look at the exit code and output.",
        parameters = objectSchema(required = listOf("command")) {
            stringProperty(
                "command",
                "Shell command to run in the virtual computer, e.g. ls, python3 script.py, mkdir -p app",
            )
            integerProperty("timeout_seconds", "Max seconds, default 60, max 240", 1, MAX_TIMEOUT_S)
        },
    )

    override fun promptNote(settings: ToolSettings): String? =
        if (settings.permission(NAME, ToolPermission.OFF) != ToolPermission.OFF) PROMPT_NOTE else null

    override suspend fun execute(arguments: JsonObject, settings: ToolSettings, context: ToolContext): ToolOutcome {
        val command = arguments.requireString("command")
        val timeoutSeconds = (arguments.optionalInt("timeout_seconds") ?: DEFAULT_TIMEOUT_S)
            .coerceIn(1, MAX_TIMEOUT_S)
        val current = settingsRepo.current()
        val agent = current.agents.forChat(chats.chat(context.chatId)?.agentId)
        val config = current.virtualComputer.forAgent(agent.id)
        if (config.provider == VirtualComputerProvider.NONE || config.apiKey.isBlank()) {
            return ToolOutcome.error(
                "Virtual computer is not configured for this agent (no provider/API key saved on this device). " +
                    "Tell the user, in their language, to open the agent panel > Virtual computer and set it up with an adult.",
            )
        }
        if (!config.workEnabled) {
            return ToolOutcome.error(
                "Working in the virtual computer is not enabled for this agent. " +
                    "Tell the user, in their language, to turn on 'Work in the virtual computer' in the agent panel > Virtual computer.",
            )
        }
        return try {
            val (result, sandboxId) = client.runCommand(config, agent.id, command, timeoutSeconds)
            if (sandboxId.isNotBlank() && sandboxId != config.sandboxId) {
                settingsRepo.updateVirtualComputer { it.withSandboxId(agent.id, sandboxId) }
            }
            val text = buildString {
                append("Command: ")
                append(command)
                append("\n--- stdout ---\n")
                append(result.stdout.take(MAX_OUTPUT_CHARS))
                append("\n--- stderr ---\n")
                append(result.stderr.take(MAX_OUTPUT_CHARS))
                append("\nExit code: ")
                append(result.exitCode)
                if (result.timedOut) append("\nTimed out after $timeoutSeconds s")
            }
            ToolOutcome(text, isError = result.exitCode != 0 || result.timedOut)
        } catch (e: VmException) {
            ToolOutcome.error("Virtual computer error (${e.kind}): ${e.message}. Explain this to the user in their language.")
        }
    }

    companion object {
        const val NAME = "virtual_computer_run"
        private const val DEFAULT_TIMEOUT_S = 60
        private const val MAX_TIMEOUT_S = 240
        private const val TIMEOUT_GRACE_S = 30
        private const val MS_PER_SECOND = 1_000L
        private const val MAX_OUTPUT_CHARS = 20_000
        private const val PROMPT_NOTE =
            "virtual_computer_run executes real shell commands inside this agent's virtual computer " +
                "(E2B/Instabox sandbox configured by the user). Use it when the task needs real execution, " +
                "files or computation: run commands one at a time, check the exit code and real output, and only " +
                "claim a file or result exists when the output shows it. Tell the user in their language what ran " +
                "and the real result."
    }
}
