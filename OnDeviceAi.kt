package vn.namtrinh.assistant.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.tool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** On-device LLM runtime. The model stays in app-specific storage; no cloud AI API is used. */
object OnDeviceAi {
    fun interface LoadCallback { fun onComplete(success: Boolean, message: String) }
    fun interface ReplyCallback { fun onReply(message: String) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requestMutex = Mutex()
    @Volatile private var engine: Engine? = null
    @Volatile private var conversation: Conversation? = null
    @Volatile private var loading = false

    private const val SYSTEM_PROMPT = """
You are Nam–Trinh, a Vietnamese Android voice assistant. Understand the user's real goal, not merely exact command phrases. Ask one short clarification when the app or target is ambiguous. Plan tasks, inspect the current screen, act through the available Android tools, inspect the screen again, and report only what was actually observed. You may operate any installed app through open_app and Accessibility tools; never assume an app's layout before reading it. If a tool reports failure, adapt or explain the limitation. Do not claim success without checking the screen.

Use these tools when needed: openApp, listApps, readScreen, tapElement, tapCoordinates, longPressElement, enterText, clearInput, scrollScreen, swipeScreen, pressBack, pressHome, searchWeb, calculate, setAlarm, dialPhone, draftSms, openSettings. Use only one or two simple arguments per tool call. For calls and SMS, open the Android dialer or a draft only; the user must confirm. Never submit messages, payments, delete data, enter passwords or OTPs, bypass lock screens, CAPTCHAs, or security protections. Never ask the user to reveal passwords or OTPs. Speak Vietnamese naturally and concisely. The user has two personas: Nam is the male voice and Trinh is the female voice; the app applies the selected persona's TTS pitch.
""".trimIndent()

    fun isReady(): Boolean = conversation != null
    fun isLoading(): Boolean = loading

    fun load(context: Context, modelPath: String, callback: LoadCallback) {
        if (isReady()) { callback.onComplete(true, "AI offline đã được nạp."); return }
        if (loading) { callback.onComplete(false, "Mô hình AI đang được nạp, vui lòng chờ."); return }
        loading = true
        val appContext = context.applicationContext
        scope.launch {
            var newEngine: Engine? = null
            try {
                val createdEngine = Engine(
                    EngineConfig(
                        modelPath = modelPath,
                        backend = Backend.CPU(),
                        cacheDir = appContext.cacheDir.absolutePath
                    )
                )
                newEngine = createdEngine
                createdEngine.initialize()
                val config = ConversationConfig(
                    systemInstruction = Contents.of(SYSTEM_PROMPT),
                    tools = listOf(tool(AndroidToolSet(appContext))),
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.92, temperature = 0.25)
                )
                val newConversation = createdEngine.createConversation(config)
                engine = createdEngine
                conversation = newConversation
                loading = false
                withContext(Dispatchers.Main) { callback.onComplete(true, "Đã nạp AI offline Gemma 4 E2B. Trợ lý có thể hiểu yêu cầu và gọi công cụ Android.") }
            } catch (t: Throwable) {
                try { newEngine?.close() } catch (_: Exception) {}
                loading = false
                withContext(Dispatchers.Main) { callback.onComplete(false, "Không nạp được mô hình AI: ${t.message ?: t.javaClass.simpleName}") }
            }
        }
    }

    fun ask(text: String, callback: ReplyCallback): Boolean {
        val activeConversation = conversation ?: return false
        scope.launch {
            val response = try {
                requestMutex.withLock { activeConversation.sendMessage(text).text }
            } catch (t: Throwable) {
                "Tôi gặp lỗi khi suy luận trên máy: ${t.message ?: t.javaClass.simpleName}. Tôi sẽ thử xử lý bằng bộ lệnh cơ bản."
            }
            withContext(Dispatchers.Main) { callback.onReply(response) }
        }
        return true
    }

    fun release() {
        scope.launch {
            requestMutex.withLock {
                try { conversation?.close() } catch (_: Exception) {}
                try { engine?.close() } catch (_: Exception) {}
                conversation = null
                engine = null
                loading = false
            }
        }
    }
}
