package dev.huecoder.md3agent.data.virtualcomputer

import dev.huecoder.md3agent.data.settings.VirtualComputerAgentConfig
import dev.huecoder.md3agent.data.settings.VirtualComputerProvider
import dev.huecoder.md3agent.net.HttpClientProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.util.Base64
import java.util.UUID

enum class VmErrorKind {
    NO_KEY,
    UNAUTHORIZED,
    NOT_RUNNING,
    NETWORK,
    PROVIDER,
    TIMEOUT,
    BAD_RESPONSE,
}

class VmException(
    val kind: VmErrorKind,
    message: String,
    val httpCode: Int? = null,
) : Exception(message)

data class VmExecResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val timedOut: Boolean = false,
)

data class VmTestResult(
    val output: String,
    val sandboxId: String,
)

class VirtualComputerClient(
    private val httpClients: HttpClientProvider,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun testConnection(config: VirtualComputerAgentConfig, agentId: String): VmTestResult {
        val (result, sandboxId) = runCommand(config, agentId, TEST_COMMAND, TEST_TIMEOUT_SECONDS)
        if (result.exitCode != 0 || result.timedOut) {
            throw VmException(
                VmErrorKind.PROVIDER,
                "Test command failed with exit code ${result.exitCode}: ${result.stderr.ifBlank { result.stdout }.take(MAX_DETAIL_CHARS)}",
            )
        }
        val output = result.stdout.trim().ifBlank { result.stderr.trim() }.ifBlank { "(no output)" }
        return VmTestResult(output = output, sandboxId = sandboxId)
    }

    suspend fun runCommand(
        config: VirtualComputerAgentConfig,
        agentId: String,
        command: String,
        timeoutSeconds: Int,
    ): Pair<VmExecResult, String> {
        requireConfigured(config)
        val sandboxId = ensureSandbox(config, agentId)
        val result = when (config.provider) {
            VirtualComputerProvider.INSTABOX -> instaboxExec(config, sandboxId, command, timeoutSeconds)
            VirtualComputerProvider.E2B -> e2bExec(config, sandboxId, command, timeoutSeconds)
            VirtualComputerProvider.NONE -> throw VmException(VmErrorKind.NO_KEY, "No virtual computer provider selected")
        }
        return result to sandboxId
    }

    suspend fun stopComputer(config: VirtualComputerAgentConfig): Boolean {
        requireConfigured(config)
        val sandboxId = config.sandboxId.trim()
        return when (config.provider) {
            VirtualComputerProvider.E2B -> {
                if (sandboxId.isNotBlank()) e2bKill(config, sandboxId)
                true
            }
            VirtualComputerProvider.INSTABOX -> {
                if (sandboxId.isNotBlank()) instaboxStop(config, sandboxId)
                false
            }
            VirtualComputerProvider.NONE -> throw VmException(VmErrorKind.NO_KEY, "No virtual computer provider selected")
        }
    }

    private fun requireConfigured(config: VirtualComputerAgentConfig) {
        if (config.provider == VirtualComputerProvider.NONE || config.apiKey.isBlank()) {
            throw VmException(VmErrorKind.NO_KEY, "No API key saved on this device for this agent")
        }
    }

    private suspend fun ensureSandbox(config: VirtualComputerAgentConfig, agentId: String): String {
        val existing = config.sandboxId.trim()
        if (existing.isNotBlank()) return existing
        return when (config.provider) {
            VirtualComputerProvider.INSTABOX -> instaboxCreate(config, agentId)
            VirtualComputerProvider.E2B -> e2bCreate(config)
            VirtualComputerProvider.NONE -> throw VmException(VmErrorKind.NO_KEY, "No virtual computer provider selected")
        }
    }

    // ---------- Instabox (official REST API, https://api.instabox.sh) ----------

    private suspend fun instaboxCreate(config: VirtualComputerAgentConfig, agentId: String): String {
        val body = buildJsonObject { put("name", instaboxName(agentId)) }.toString()
        val request = Request.Builder()
            .url("$INSTABOX_BASE/machines")
            .header("X-API-Key", config.apiKey.trim())
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val (code, bytes) = raw(request)
        if (code !in 200..299) throwHttp(code, bytes)
        val root = parseObject(bytes)
        val operationId = root.str("id")
        val machineId = root.str("machineId")
        if (!machineId.isNullOrBlank() && operationId.isNullOrBlank()) return machineId
        if (operationId.isNullOrBlank()) {
            throw VmException(VmErrorKind.BAD_RESPONSE, "Instabox create response had no operation id", code)
        }
        return instaboxPollOperation(config, operationId, machineId)
    }

    private suspend fun instaboxPollOperation(
        config: VirtualComputerAgentConfig,
        operationId: String,
        fallbackMachineId: String?,
    ): String {
        repeat(POLL_ATTEMPTS) {
            val request = Request.Builder()
                .url("$INSTABOX_BASE/operations/$operationId")
                .header("X-API-Key", config.apiKey.trim())
                .get()
                .build()
            val (code, bytes) = raw(request)
            if (code !in 200..299) throwHttp(code, bytes)
            val root = parseObject(bytes)
            val state = root.str("state") ?: root.str("status")
            when (state) {
                "succeeded" -> return root.str("machineId") ?: fallbackMachineId
                    ?: throw VmException(VmErrorKind.BAD_RESPONSE, "Instabox operation succeeded without a machine id")
                "failed" -> {
                    val error = root.obj("error")
                    val detail = listOfNotNull(error.str("code"), error.str("message")).joinToString(": ")
                    throw VmException(
                        VmErrorKind.PROVIDER,
                        detail.ifBlank { "Instabox operation failed" },
                    )
                }
                else -> delay(POLL_DELAY_MS)
            }
        }
        throw VmException(VmErrorKind.TIMEOUT, "Instabox operation did not finish in time")
    }

    private suspend fun instaboxExec(
        config: VirtualComputerAgentConfig,
        sandboxId: String,
        command: String,
        timeoutSeconds: Int,
    ): VmExecResult {
        var (code, bytes) = instaboxExecOnce(config, sandboxId, command, timeoutSeconds)
        if (code == HTTP_CONFLICT && isInstaboxNotRunning(bytes)) {
            instaboxStart(config, sandboxId)
            val retry = instaboxExecOnce(config, sandboxId, command, timeoutSeconds)
            code = retry.first
            bytes = retry.second
            if (code == HTTP_CONFLICT && isInstaboxNotRunning(bytes)) {
                throw VmException(VmErrorKind.NOT_RUNNING, "Instabox machine is not running", code)
            }
        }
        if (code !in 200..299) throwHttp(code, bytes)
        val root = parseObject(bytes)
        return VmExecResult(
            stdout = root.str("stdout").orEmpty(),
            stderr = root.str("stderr").orEmpty(),
            exitCode = root.int("exitCode") ?: -1,
            timedOut = root.bool("timedOut") ?: false,
        )
    }

    private suspend fun instaboxExecOnce(
        config: VirtualComputerAgentConfig,
        sandboxId: String,
        command: String,
        timeoutSeconds: Int,
    ): Pair<Int, ByteArray> {
        val body = buildJsonObject {
            put("cmd", command)
            put("timeoutSeconds", timeoutSeconds)
        }.toString()
        val request = Request.Builder()
            .url("$INSTABOX_BASE/machines/$sandboxId/exec")
            .header("X-API-Key", config.apiKey.trim())
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return raw(request, readTimeoutSeconds = timeoutSeconds + TIMEOUT_GRACE_SECONDS)
    }

    private fun isInstaboxNotRunning(bytes: ByteArray): Boolean {
        val root = runCatching { parseObject(bytes) }.getOrNull()
        return root?.obj("error").str("code") == "machine_not_running" ||
            bytes.decodeUtf8().contains("machine_not_running")
    }

    private suspend fun instaboxStart(config: VirtualComputerAgentConfig, sandboxId: String) {
        val (code, bytes) = raw(
            Request.Builder()
                .url("$INSTABOX_BASE/machines/$sandboxId/start")
                .header("X-API-Key", config.apiKey.trim())
                .post("{}".toRequestBody(JSON_MEDIA_TYPE))
                .build(),
        )
        if (code !in 200..299) throwHttp(code, bytes)
        instaboxPollOperation(config, parseObject(bytes).str("id").orEmpty().ifBlank { throw VmException(VmErrorKind.BAD_RESPONSE, "Instabox start response had no operation id", code) }, sandboxId)
    }

    private suspend fun instaboxStop(config: VirtualComputerAgentConfig, sandboxId: String) {
        val (code, bytes) = raw(
            Request.Builder()
                .url("$INSTABOX_BASE/machines/$sandboxId/stop")
                .header("X-API-Key", config.apiKey.trim())
                .post("{}".toRequestBody(JSON_MEDIA_TYPE))
                .build(),
        )
        if (code !in 200..299) throwHttp(code, bytes)
        val operationId = parseObject(bytes).str("id")
        if (!operationId.isNullOrBlank()) instaboxPollOperation(config, operationId, sandboxId)
    }

    private fun instaboxName(agentId: String): String {
        val clean = agentId.lowercase().filter { it.isLetterOrDigit() || it == '-' }.trim('-').take(MAX_NAME_PART)
            .ifBlank { "agent" }
        val suffix = UUID.randomUUID().toString().take(6)
        return "aris-$clean-$suffix".take(63)
    }

    // ---------- E2B (official API on api.e2b.app + envd Connect process API) ----------

    private suspend fun e2bCreate(config: VirtualComputerAgentConfig): String {
        val body = buildJsonObject {
            put("templateID", E2B_TEMPLATE_ID)
            put("timeout", E2B_SANDBOX_TIMEOUT_SECONDS)
        }.toString()
        val request = Request.Builder()
            .url("$E2B_API/v2/sandboxes")
            .header("X-API-Key", config.apiKey.trim())
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val (code, bytes) = raw(request)
        if (code !in 200..299) throwHttp(code, bytes)
        val root = parseObject(bytes)
        return root.str("sandboxID") ?: root.str("sandboxId") ?: root.str("id")
            ?: throw VmException(VmErrorKind.BAD_RESPONSE, "E2B create response had no sandbox id", code)
    }

    private suspend fun e2bConnectToken(config: VirtualComputerAgentConfig, sandboxId: String): String {
        val body = buildJsonObject { put("timeout", E2B_SANDBOX_TIMEOUT_SECONDS) }.toString()
        val v2 = raw(
            Request.Builder()
                .url("$E2B_API/v2/sandboxes/$sandboxId/connect")
                .header("X-API-Key", config.apiKey.trim())
                .post(body.toRequestBody(JSON_MEDIA_TYPE))
                .build(),
        )
        val (code, bytes) = if (v2.first == HTTP_NOT_FOUND) {
            raw(
                Request.Builder()
                    .url("$E2B_API/sandboxes/$sandboxId/connect")
                    .header("X-API-Key", config.apiKey.trim())
                    .post(body.toRequestBody(JSON_MEDIA_TYPE))
                    .build(),
            )
        } else {
            v2
        }
        if (code !in 200..299) throwHttp(code, bytes)
        val root = parseObject(bytes)
        return root.str("envdAccessToken") ?: root.str("envd_access_token") ?: root.str("accessToken")
            ?: throw VmException(VmErrorKind.BAD_RESPONSE, "E2B connect response had no envd access token", code)
    }

    private suspend fun e2bExec(
        config: VirtualComputerAgentConfig,
        sandboxId: String,
        command: String,
        timeoutSeconds: Int,
    ): VmExecResult {
        val token = e2bConnectToken(config, sandboxId)
        val payload = buildJsonObject {
            put(
                "process",
                buildJsonObject {
                    put("cmd", "/bin/bash")
                    put("args", JsonArray(listOf(JsonPrimitive("-lc"), JsonPrimitive(command))))
                },
            )
            put("stdin", false)
        }
        val payloadBytes = payload.toString().toByteArray(Charsets.UTF_8)
        val framed = ByteArray(FRAME_HEADER_BYTES + payloadBytes.size)
        framed[0] = 0
        ByteBuffer.wrap(framed, 1, 4).putInt(payloadBytes.size)
        System.arraycopy(payloadBytes, 0, framed, FRAME_HEADER_BYTES, payloadBytes.size)
        val request = Request.Builder()
            .url(E2B_PROCESS_START_URL)
            .header("Connect-Protocol-Version", "1")
            .header("Connect-Timeout-Ms", ((timeoutSeconds + TIMEOUT_GRACE_SECONDS) * 1000L).toString())
            .header("E2b-Sandbox-Id", sandboxId)
            .header("E2b-Sandbox-Port", E2B_ENVD_PORT.toString())
            .header("X-Access-Token", token)
            .post(framed.toRequestBody(CONNECT_MEDIA_TYPE))
            .build()
        val (code, bytes) = raw(request, readTimeoutSeconds = timeoutSeconds + TIMEOUT_GRACE_SECONDS)
        if (code !in 200..299) throwHttp(code, bytes)
        return parseE2bStream(bytes)
    }

    private fun parseE2bStream(bytes: ByteArray): VmExecResult {
        val stdout = StringBuilder()
        val stderr = StringBuilder()
        var exitCode: Int? = null
        var offset = 0
        while (offset + FRAME_HEADER_BYTES <= bytes.size) {
            val flags = bytes[offset].toInt() and 0xFF
            val length = ByteBuffer.wrap(bytes, offset + 1, 4).int
            offset += FRAME_HEADER_BYTES
            if (length < 0 || offset + length > bytes.size) {
                throw VmException(VmErrorKind.BAD_RESPONSE, "E2B command stream frame is incomplete")
            }
            val frameBytes = bytes.copyOfRange(offset, offset + length)
            val root = runCatching { json.parseToJsonElement(frameBytes.decodeUtf8()).let { it as? JsonObject } }
                .getOrNull()
            if (root != null) {
                if ((flags and CONNECT_FLAG_TRAILER) != 0) {
                    val error = root.obj("error")
                    val message = error.str("message")
                    if (!message.isNullOrBlank() || error.str("code") != null) {
                        val detail = listOfNotNull(error.str("code"), message).joinToString(": ")
                        throw VmException(VmErrorKind.PROVIDER, detail.ifBlank { "E2B command failed" })
                    }
                    break
                }
                val event = root.obj("event") ?: root
                val data = event.obj("data")
                if (data != null) {
                    stdout.append(decodeChunk(data["stdout"]))
                    stderr.append(decodeChunk(data["stderr"]))
                }
                val end = event.obj("end")
                val code = end.int("exitCode") ?: end.int("exit_code") ?: event.int("exitCode") ?: event.int("exit_code")
                if (code != null) exitCode = code
            }
            offset += length
        }
        return VmExecResult(
            stdout = stdout.toString(),
            stderr = stderr.toString(),
            exitCode = exitCode ?: throw VmException(VmErrorKind.BAD_RESPONSE, "E2B command stream ended without an exit code"),
        )
    }

    private fun decodeChunk(element: JsonElement?): String = when (element) {
        is JsonPrimitive -> {
            val rawText = element.contentOrNull.orEmpty()
            if (rawText.isEmpty()) {
                ""
            } else {
                runCatching { String(Base64.getDecoder().decode(rawText), Charsets.UTF_8) }
                    .getOrDefault(rawText)
            }
        }
        is JsonArray -> {
            val decoded = element.mapNotNull { (it as? JsonPrimitive)?.intOrNull()?.toByte() }.toByteArray()
            decoded.decodeUtf8()
        }
        else -> ""
    }

    private suspend fun e2bKill(config: VirtualComputerAgentConfig, sandboxId: String) {
        val (code, bytes) = raw(
            Request.Builder()
                .url("$E2B_API/sandboxes/$sandboxId")
                .header("X-API-Key", config.apiKey.trim())
                .delete()
                .build(),
        )
        if (code in 200..299 || code == HTTP_NOT_FOUND) return
        throwHttp(code, bytes)
    }

    // ---------- shared HTTP + parsing ----------

    private suspend fun raw(request: Request, readTimeoutSeconds: Int? = null): Pair<Int, ByteArray> =
        withContext(Dispatchers.IO) {
            val client = readTimeoutSeconds?.let { seconds ->
                httpClients.current().newBuilder()
                    .readTimeout(seconds.toLong(), java.util.concurrent.TimeUnit.SECONDS)
                    .build()
            } ?: httpClients.current()
            try {
                client.newCall(request).execute().use { response ->
                    response.code to (response.body?.bytes() ?: ByteArray(0))
                }
            } catch (e: SocketTimeoutException) {
                throw VmException(VmErrorKind.TIMEOUT, "Provider took too long to answer", null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                throw VmException(VmErrorKind.NETWORK, e.message ?: "Network error talking to the provider")
            }
        }

    private fun throwHttp(code: Int, bytes: ByteArray): Nothing {
        val detail = errorDetail(bytes)
        throw when (code) {
            HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> VmException(
                VmErrorKind.UNAUTHORIZED,
                detail ?: "Provider rejected the API key (HTTP $code)",
                code,
            )
            HTTP_REQUEST_TIMEOUT -> VmException(VmErrorKind.TIMEOUT, detail ?: "Provider timed out (HTTP $code)", code)
            else -> VmException(
                VmErrorKind.PROVIDER,
                if (detail != null) "HTTP $code: $detail" else "HTTP $code: ${bytes.decodeUtf8().take(MAX_DETAIL_CHARS)}",
                code,
            )
        }
    }

    private fun errorDetail(bytes: ByteArray): String? {
        val root = runCatching { parseObject(bytes) }.getOrNull() ?: return null
        val instaboxError = root.obj("error")
        val code = instaboxError.str("code") ?: root.str("code") ?: root.str("error_code") ?: root.str("status")
        val message = instaboxError.str("message") ?: root.str("message") ?: root.str("error")
        return listOfNotNull(code, message?.take(MAX_DETAIL_CHARS)).joinToString(": ").takeIf { it.isNotBlank() }
    }

    private fun parseObject(bytes: ByteArray): JsonObject {
        val text = bytes.decodeUtf8()
        return runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            ?: throw VmException(VmErrorKind.BAD_RESPONSE, "Provider returned an unexpected response: ${text.take(MAX_DETAIL_CHARS)}")
    }

    private fun ByteArray.decodeUtf8(): String = toString(Charsets.UTF_8)

    private fun JsonObject?.str(name: String): String? =
        (this?.get(name) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject?.int(name: String): Int? = (this?.get(name) as? JsonPrimitive)?.intOrNull

    private fun JsonObject?.bool(name: String): Boolean? = (this?.get(name) as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject?.obj(name: String): JsonObject = this?.get(name) as? JsonObject ?: EMPTY_OBJECT

    private companion object {
        val EMPTY_OBJECT = JsonObject(emptyMap())
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val CONNECT_MEDIA_TYPE = "application/connect+json".toMediaType()

        const val INSTABOX_BASE = "https://api.instabox.sh/v1"
        const val E2B_API = "https://api.e2b.app"
        const val E2B_PROCESS_START_URL = "https://sandbox.e2b.app/process.Process/Start"
        const val E2B_TEMPLATE_ID = "code-interpreter-v1"
        const val E2B_SANDBOX_TIMEOUT_SECONDS = 300
        const val E2B_ENVD_PORT = 49983

        const val TEST_COMMAND = "echo aris-ok"
        const val TEST_TIMEOUT_SECONDS = 60
        const val TIMEOUT_GRACE_SECONDS = 60
        const val MAX_DETAIL_CHARS = 400
        const val MAX_NAME_PART = 20
        const val POLL_ATTEMPTS = 60
        const val POLL_DELAY_MS = 2_000L

        const val FRAME_HEADER_BYTES = 5
        const val CONNECT_FLAG_TRAILER = 2

        const val HTTP_NOT_FOUND = 404
        const val HTTP_REQUEST_TIMEOUT = 408
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val HTTP_CONFLICT = 409
    }
}
