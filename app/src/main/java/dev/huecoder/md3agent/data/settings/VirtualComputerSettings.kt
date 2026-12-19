package dev.huecoder.md3agent.data.settings

import kotlinx.serialization.Serializable

@Serializable
enum class VirtualComputerProvider {
    NONE,
    E2B,
    INSTABOX,
}

@Serializable
data class VirtualComputerAgentConfig(
    val provider: VirtualComputerProvider = VirtualComputerProvider.NONE,
    val apiKey: String = "",
    val sandboxId: String = "",
    val workEnabled: Boolean = false,
) {
    val isConfigured: Boolean
        get() = provider != VirtualComputerProvider.NONE && apiKey.isNotBlank()
}

@Serializable
data class VirtualComputerSettings(
    val agents: Map<String, VirtualComputerAgentConfig> = emptyMap(),
) {
    fun forAgent(agentId: String): VirtualComputerAgentConfig = agents[agentId] ?: VirtualComputerAgentConfig()

    fun withAgent(agentId: String, config: VirtualComputerAgentConfig): VirtualComputerSettings =
        copy(agents = agents + (agentId to config))

    fun withSandboxId(agentId: String, sandboxId: String): VirtualComputerSettings =
        withAgent(agentId, forAgent(agentId).copy(sandboxId = sandboxId))
}
