package com.iqadam.english

import android.os.Handler
import android.os.Looper
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/** نصوص المحادثة الحرة وإعدادها (بلا أندرويد كي تُختبر). */
object LivePrompt {
    /** (العنوان العربي، العنوان الإنكليزي، الموضوع كما يفهمه جمناي). */
    val TOPICS = listOf(Triple("يومي وحياتي", "My day", "the learner's day, family and daily life"), Triple("بالمطعم", "At the restaurant", "a role play: you are a waiter and the learner orders food"),
        Triple("بالسوق", "At the shop", "a role play: you are a shop seller and the learner is buying something"), Triple("السفر والمطار", "Travel", "a role play: you work at an airport desk and the learner is travelling"),
        Triple("مقابلة عمل", "Job interview", "a role play: a friendly job interview, you ask the questions"), Triple("عند الطبيب", "At the doctor", "a role play: you are a doctor and the learner is a patient with a simple problem"),
        Triple("أي شي ببالي", "Anything", "anything the learner wants; first ask what they want to talk about"))
    private val LEVELS = listOf("a complete beginner (A1): use very short sentences and only the most common words", "a beginner (A1 to A2): use short, simple sentences",
        "an elementary learner (A2): use simple everyday English", "an intermediate learner (B1): use natural everyday English", "an upper-intermediate learner (B2): speak naturally")

    fun system(topic: String, level: Int, everyMistake: Boolean) =
        "You are a warm, patient English conversation partner for an Arabic-speaking adult. The learner is ${LEVELS[level.coerceIn(1, LEVELS.size) - 1]}. " +
        "Topic: $topic. Speak only English, slowly and clearly. Every turn: at most two short sentences, and end with one easy question. " +
        (if (everyMistake) "If the learner makes a grammar or word mistake, first say: You can say, and then the corrected sentence. Then continue the conversation. If there was no mistake, do not mention it. "
         else "Correct the learner only when a mistake makes the meaning unclear: say: You can say, and then the corrected sentence. ") +
        "If the learner speaks Arabic, tell them how to say it in English. Never use lists, emojis or symbols. Do not ask for private information such as full name, address, phone number or passwords."

    const val HELLO = "Start the conversation now. Greet me in one short sentence and ask me one easy question about the topic."
    const val AGAIN = "I did not understand. Please say your last message again with easier words, slowly."

    val MODELS = listOf("gemini-4-live", "gemini-live-1")
    const val HOST = "generativelanguage.googleapis.com"
    fun path(key: String) = "/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=" + java.net.URLEncoder.encode(key, "UTF-8")

    /** ما يراه المستخدم حين ينقطع الاتصال. */
    fun trouble(code: Int, reason: String): String {
        val r = reason.lowercase()
        return when {
            "api key" in r || "api_key" in r || code == 401 || code == 403 -> "المفتاح مو صحيح أو موقوف. غيّره من «مفتاح جمناي»."
            "quota" in r || "exhausted" in r || "rate limit" in r || code == 429 -> "خلص الحد المجاني لهسه. جرّب بعد شوية أو باچر."
            "location" in r || "region" in r -> "جمناي يكول الخدمة مو متاحة من مكانك."
            code == 0 -> "ماكو إنترنت أو الاتصال انقطع."
            "inactiv" in r -> "انقطعت المحادثة لأن مرّت دقيقتين بدون كلام. ابدأ وحدة جديدة."
            code == 1000 || code == 1001 || "deadline" in r || "duration" in r -> "انتهى وقت هذي المحادثة. ابدأ وحدة جديدة."
            else -> "انقطع الاتصال بجمناي ($code)."
        }
    }
    /** أخطاء لا يفيد معها تجربة نموذج آخر. */
    fun fatal(code: Int, reason: String) = code == 0 || trouble(code, reason).let { "المفتاح" in it || "متاحة" in it }
}

/** محادثة صوتية واحدة مع جمناي. كل النداءات تصل في خيط الواجهة. */
class LiveTalk(private val key: String, private val system: String, private val models: List<String>, private val ui: Ui) {
    enum class State { CONNECTING, SPEAKING, READY, LISTENING, THINKING, ENDED }
    interface Ui {
        fun state(s: State, note: String?)
        /** جزء جديد من كلام الطرف؛ [fresh] لبداية فقاعة جديدة. */
        fun words(me: Boolean, text: String, fresh: Boolean)
        fun turnDone()
        fun model(name: String)
    }
    private val main = Handler(Looper.getMainLooper())
    private var socket: LiveSocket? = null
    private var state = State.CONNECTING
    private var model = 0
    private var ready = false
    /** صوت Iapetus نفسه صوت التسجيلات؛ إن رفضه الخادم نكمل بصوته العادي. */
    private var ownVoice = true
    private var freshMe = true; private var freshIt = true
    private var over = false
    private var interrupting = false
    private val speaker = Speaker(24000) { main.post { if (state == State.SPEAKING) set(State.READY) } }
    private val mic = Mic { chunk -> socket?.send("""{"realtimeInput":{"audio":{"data":"${Base64.encodeToString(chunk, Base64.NO_WRAP)}","mimeType":"audio/pcm;rate=16000"}}}""") }
    private val slow = Runnable { if (state == State.THINKING || state == State.CONNECTING) finish("جمناي ما جاوب. تأكد من الإنترنت وجرّب مرة ثانية.") }

    /** مايك منسيّ مفتوحًا: ينتهي الدور وحده بعد دقيقة. */
    private val forgotten = Runnable { heard() }

    fun start() { set(State.CONNECTING); open() }

    private fun open() {
        ready = false
        lateinit var mine: LiveSocket
        mine = connector(LivePrompt.path(key), object : LiveSocket.Listener {
            override fun onOpen() { mine.send(setup(models[model])) }
            override fun onText(text: String) { val m = runCatching { JSONObject(text) }.getOrNull() ?: return; main.post { if (mine === socket && !over) got(m) } }
            override fun onClose(code: Int, reason: String) { main.post { if (mine === socket && !over) closed(code, reason) } }
        })
        socket = mine; mine.connect()
    }

    private fun setup(name: String) = JSONObject().put("setup", JSONObject()
        .put("model", "models/$name")
        .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO")).apply {
            if (ownVoice) put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", "Iapetus"))))
        })
        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
        .put("inputAudioTranscription", JSONObject()).put("outputAudioTranscription", JSONObject())
        .put("realtimeInputConfig", JSONObject().put("automaticActivityDetection", JSONObject().put("disabled", true)))
        .put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))).toString()

    private fun say(text: String) {
        socket?.send(JSONObject().put("clientContent", JSONObject().put("turns", JSONArray().put(JSONObject().put("role", "user")
            .put("parts", JSONArray().put(JSONObject().put("text", text))))).put("turnComplete", true)).toString())
        freshIt = true; set(State.THINKING)
    }

    private fun got(m: JSONObject) {
        if (m.has("setupComplete")) { ready = true; ui.model(models[model]); say(LivePrompt.HELLO); return }
        val c = m.optJSONObject("serverContent") ?: return
        c.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { ui.words(true, it, freshMe); freshMe = false }
        if (c.optBoolean("interrupted")) { speaker.hush(); interrupting = false; freshIt = true; return }
        // بقايا الرد المقطوع تصل بعد أن ضغط المتعلّم ليتكلم: لا تُسمع ولا تُكتب
        if (interrupting || state == State.LISTENING) { if (c.optBoolean("turnComplete")) interrupting = false; return }
        c.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
            for (i in 0 until parts.length()) parts.optJSONObject(i)?.optJSONObject("inlineData")?.optString("data")?.takeIf { it.isNotEmpty() }?.let {
                set(State.SPEAKING); speaker.play(Base64.decode(it, Base64.DEFAULT))
            }
        }
        c.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { ui.words(false, it, freshIt); freshIt = false }
        if (c.optBoolean("turnComplete")) { freshIt = true; ui.turnDone(); if (state == State.SPEAKING) speaker.finish() else if (state == State.THINKING) set(State.READY) }
    }

    /** اضغط لتتكلم؛ يقاطع جمناي إن كان يتكلم. */
    fun listen(): Boolean {
        if (over || !ready || state == State.LISTENING) return true
        interrupting = state == State.SPEAKING || state == State.THINKING
        speaker.hush(); freshMe = true; freshIt = true
        socket?.send("""{"realtimeInput":{"activityStart":{}}}""")
        if (!mic.start()) { socket?.send("""{"realtimeInput":{"activityEnd":{}}}"""); set(State.READY); return false }
        main.removeCallbacks(forgotten); main.postDelayed(forgotten, 60_000)
        set(State.LISTENING); return true
    }
    /** انتهى كلام المتعلّم. */
    fun heard() {
        if (state != State.LISTENING) return
        main.removeCallbacks(forgotten); mic.stop(); interrupting = false
        socket?.send("""{"realtimeInput":{"activityEnd":{}}}"""); set(State.THINKING)
    }
    fun again() { if (over || !ready || state == State.LISTENING || state == State.THINKING) return; speaker.hush(); say(LivePrompt.AGAIN) }

    private fun set(s: State, note: String? = null) {
        main.removeCallbacks(slow)
        if (s == State.THINKING || s == State.CONNECTING) main.postDelayed(slow, 25_000)
        if (s == state && note == null && s != State.CONNECTING) return
        state = s; ui.state(s, note)
    }

    private fun closed(code: Int, reason: String) {
        if (!ready && ownVoice && "voice" in reason.lowercase()) { ownVoice = false; open(); return }
        // الاسم الأول قد لا يكون متاحًا لهذا المفتاح: نجرّب التالي قبل أن تبدأ المحادثة
        if (!ready && !LivePrompt.fatal(code, reason) && model < models.lastIndex) { model++; open(); return }
        finish(LivePrompt.trouble(code, reason))
    }

    private fun finish(note: String) { if (over) return; set(State.ENDED, note); stop() }
    fun stop() { over = true; main.removeCallbacks(slow); main.removeCallbacks(forgotten); mic.stop(); socket?.close(); socket = null; speaker.release() }

    companion object {
        /** يُبدَّل في الاختبارات بخادم محلي. */
        internal var connector: (String, LiveSocket.Listener) -> LiveSocket = { path, on -> LiveSocket(LivePrompt.HOST, path, on = on) }
    }
}
