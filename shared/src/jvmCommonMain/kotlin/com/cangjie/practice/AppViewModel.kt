package com.cangjie.practice

import com.cangjie.practice.ui.prepareHanFonts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cangjie.practice.data.Backup
import com.cangjie.practice.data.CangjieDb
import com.cangjie.practice.data.Prefs
import com.cangjie.practice.data.ProgressDb
import com.cangjie.practice.data.Scope
import com.cangjie.practice.engine.QuizGlyph
import com.cangjie.practice.engine.RadicalQuiz
import com.cangjie.practice.engine.SplitQuiz
import com.cangjie.practice.engine.SurvivalGame
import com.cangjie.practice.engine.TypingSession
import com.cangjie.practice.platform.BackupSink
import com.cangjie.practice.platform.BackupSource
import com.cangjie.practice.platform.platformName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

class AppViewModel : ViewModel() {

    val prefs = Prefs()

    /**
     * 進度資料庫。lazy：開檔同建表係 I/O，唔好喺主執行緒 construct view model 嗰陣做 ——
     * 第一個用到佢嘅係 loadDb 入面寫入線嗰個 migrate，所以實際上一開 App 就喺背景開好。
     * 所有畫面都係喺 `Dispatchers.IO` 或者寫入線度先掂佢。
     */
    val progress: ProgressDb by lazy { ProgressDb() }

    var ready by mutableStateOf(false)
        private set
    var prepareBytes by mutableStateOf(0L)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var _db: CangjieDb? = null
    private var loadJob: Job? = null
    val db: CangjieDb get() = _db!!

    /** 各模式各自保留進度，切換頁面唔會遺失。 */
    val practice = TypingSession("practice")
    val challenge = TypingSession("challenge")
    val survival = TypingSession("survival")
    val survivalGame = SurvivalGame()
    val passage = TypingSession("passage")
    val review = TypingSession("review")
    val lesson = TypingSession("lesson")

    /** 字根測驗。放喺度同上面幾節一樣：轉咗去第個 tab 再返嚟，題目同分數都仲喺度。 */
    private val thirdQuiz by lazy { RadicalQuiz(glyphs = RadicalQuiz.glyphsFor(3)) }
    private val fifthQuiz by lazy { RadicalQuiz(glyphs = RadicalQuiz.glyphsFor(5)) }
    val quiz: RadicalQuiz get() = if (prefs.generation == 3) thirdQuiz else fifthQuiz

    /**
     * 課程入面嗰個字根測驗。同上面個 [quiz] 分開兩個 instance —— 嗰個係同一代嘅全部字形，
     * 呢個淨係考課程教過嘅。一樣擺喺 view model 度，轉 tab 返嚟題目同分數都仲喺度。
     */
    var lessonQuiz by mutableStateOf<RadicalQuiz?>(null)
        private set

    /** [lessonQuiz] 係邊一課（[com.cangjie.practice.data.Lesson.id]）嗰個。 */
    var lessonQuizAt by mutableStateOf("")
        private set

    /**
     * 開一個新嘅課程測驗。[glyphs] 係呢一課考嘅字形（課程教過嗰批），
     * 干擾項就用返同一代全部字形 —— 出題池得一兩個字母嘅時候，四揀一要三個唔同字母先夠。
     */
    fun startLessonQuiz(id: String, glyphs: List<QuizGlyph>, generation: Int) {
        if (glyphs.isEmpty()) return
        lessonQuiz = RadicalQuiz(glyphs = glyphs, distractors = RadicalQuiz.glyphsFor(generation))
        lessonQuizAt = id
    }

    /**
     * 課程第三步嘅拆碼練習。同 [lessonQuiz] 一樣擺喺 view model，轉 tab 返嚟做到邊仲喺度。
     * 出題要查碼表（拆解、部件碼），所以由課程畫面喺背景砌好再交入嚟。
     */
    var lessonSplit by mutableStateOf<SplitQuiz?>(null)
        private set

    /** [lessonSplit] 係邊一課、邊一代嗰個（`lesson:3/5`）。 */
    var lessonSplitAt by mutableStateOf("")
        private set

    fun startLessonSplit(key: String, quiz: SplitQuiz) {
        lessonSplit = quiz
        lessonSplitAt = key
    }

    /**
     * 新開一輪之前清走舊嗰個（由字根測驗入嚟、撳「再做一次」）。唔清嘅話，
     * 再入同一課就會攞住上一輪做完咗嗰份接落去，一入就「完成」。
     */
    fun resetLessonSplit() {
        lessonSplit = null
        lessonSplitAt = ""
    }

    /**
     * 寫入 progress.db 專用嘅執行緒 —— 得一條。
     *
     * 之前每答一個字就 `launch(Dispatchers.IO)`，打得快嗰陣可以幾個 coroutine
     * 同時開 writableDatabase 撞埋一齊等鎖（IO dispatcher 有 64 條線）。
     * 限死一條就變咗排隊，順序又有保證，而且唔會霸住 IO 嗰個池。
     */
    private val dbWriter = processWriter
    private val progressWrites = processWrites

    private var startupWarning: Throwable? = prefs.store.startupFailure
    var storageError by mutableStateOf<Throwable?>(startupWarning)
        private set
    var retryingSave by mutableStateOf(false)
        private set

    /** Wait without blocking Main; failures keep the queued writes available for retry. */
    suspend fun flushPendingWrites(): Throwable? {
        progressWrites.flush()?.let { return it }
        val failure = withContext(dbWriter) {
            try {
                prefs.store.flushPending()
                null
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                failure
            }
        }
        if (failure == null) startupWarning = null
        return failure
    }

    fun retryPendingWrites() {
        if (retryingSave) return
        retryingSave = true
        viewModelScope.launch {
            try {
                storageError = flushPendingWrites()
            } finally {
                retryingSave = false
            }
        }
    }

    /**
     * 作答紀錄一定要離開主執行緒寫，唔係每答一個字都會卡一下。
     *
     * @param hintLevel 用到第幾級提示。排程器分得出「淨係睇咗碼長」同「露咗成個答案」，
     *   所以打字嗰幾版要傳真數；挑戰同小遊戲冇分級，唔傳就由 `hinted` 推。
     * @param codeLen 個碼幾多位 —— 排程器要將毫秒換算做「每碼幾多毫秒」先至比較到快慢。
     */
    fun record(
        cp: Int, gen: Int, ok: Boolean, ms: Int, hinted: Boolean, mode: String,
        hintLevel: Int = -1, codeLen: Int = 0
    ) {
        if (cp == 0) return
        val retention = targetRetention()
        val now = System.currentTimeMillis()
        progressWrites.enqueue {
            progress.targetRetention = retention
            progress.record(cp, gen, ok, ms, hinted, mode, hintLevel, codeLen, now)
        }
    }

    /** 字根測驗答完一題。 */
    fun recordGlyph(id: String, ok: Boolean, ms: Int) {
        val retention = targetRetention()
        val now = System.currentTimeMillis()
        progressWrites.enqueue {
            progress.targetRetention = retention
            progress.recordGlyph(id, ok, ms, now)
        }
    }

    /**
     * 目標保留率由設定嚟，而 `Prefs` 係 Compose state，唔可以喺寫入線度讀 ——
     * 所以喺主執行緒（即係呢度）讀咗個數，再帶落寫入線。
     */
    private fun targetRetention(): Double = prefs.targetRetention.coerceIn(70, 98) / 100.0

    /** 破紀錄先寫。同作答紀錄行同一條線，唔會撞。 */
    fun recordBest(key: String, value: Int) {
        progressWrites.enqueue { progress.recordBest(key, value) }
    }

    /**
     * 學習資料改咗第幾次。清除、還原備份同移除錯字成功後都會加一 —— 進度頁靠佢知道要重新查，
     * 唔係嘅話喺設定度清完，撳返去進度頁仲會見返啲舊數（嗰版嘅 state 保住咗）。
     */
    var dataVersion by mutableIntStateOf(0)
        private set

    fun clearAll(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val failure = runCatching {
                progressWrites.flush()?.let { throw it }
                withContext(dbWriter) { progress.clearAll() }
            }.exceptionOrNull()
            if (failure is CancellationException) throw failure
            if (failure == null) {
                dataVersion++
                onDone()
            } else storageError = failure
        }
    }

    // ---------------------------------------------------------------- 備份

    /** 設定頁最底撳咗「關於」。對話框喺 `CangjieApp` 度出，兩個平台同一個。 */
    var showAboutRequest by mutableStateOf(false)

    /** 設定頁撳咗「鍵盤快捷鍵一覽」，同桌面「說明」餐單（Ctrl+/）開同一個對話框。 */
    var showShortcutsRequest by mutableStateOf(false)

    /**
     * 桌面餐單撳咗「備份」／「還原」，等設定頁一開就接手。
     * true 係備份、false 係還原、null 係冇嘢等緊。見 `ui/nav/AppCommands.kt`。
     */
    var pendingBackupAction by mutableStateOf<Boolean?>(null)


    /**
     * 砌個備份檔出嚟，寫落使用者揀嗰個位置。行喺寫入專用嗰條線 ——
     * 唔可以喺主執行緒讀成本錯字簿再 gzip 再 PBKDF2（密碼模式行足廿一萬圈）。
     *
     * @param password null 就係內置簽章模式，見 [Backup]。
     */
    fun backupTo(sink: BackupSink, password: CharArray?, onDone: (Throwable?) -> Unit) {
        viewModelScope.launch {
            val pendingFailure = progressWrites.flush()
            if (pendingFailure != null) {
                onDone(pendingFailure)
                return@launch
            }
            val err = withContext(dbWriter) {
                runCatching {
                    sink.write(
                        Backup.build(
                            settings = prefs.store,
                            progress = progress,
                            appVersion = AppInfo.VERSION,
                            platform = platformName,
                            password = password
                        )
                    )
                }.exceptionOrNull()
            }
            onDone(err)
        }
    }

    /** 讀個備份檔返嚟驗簽／解密，**唔會**寫落去。 */
    fun readBackup(
        source: BackupSource,
        password: CharArray?,
        onDone: (Result<Backup.Parsed>) -> Unit
    ) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { Backup.parse(source.read(), password) }
            }
            onDone(r)
        }
    }

    /** 真係還原。設定同學習資料一次過換走，換完重新讀返落畫面。 */
    fun applyBackup(parsed: Backup.Parsed, onDone: (Throwable?) -> Unit) {
        // 先喺主執行緒攞定份 schema，寫入線度唔掂 Prefs
        val schema = prefs.schema
        viewModelScope.launch {
            val pendingFailure = progressWrites.flush()
            if (pendingFailure != null) {
                onDone(pendingFailure)
                return@launch
            }
            val err = withContext(dbWriter) {
                runCatching { Backup.restore(parsed, prefs.store, progress, schema) }.exceptionOrNull()
            }
            if (err == null) {
                prefs.reload()
                dataVersion++
            }
            onDone(err)
        }
    }

    /**
     * 碼表嘅 meta（收咗幾多字…）。設定頁要五個值，以前係喺 composition 入面
     * 逐個 `db.meta()` 查 —— 即係喺主執行緒撞五次 SQLite。而家一次過喺背景攞曬。
     */
    var meta by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun loadMeta() {
        if (meta.isNotEmpty() || !ready) return
        viewModelScope.launch {
            val m = withContext(Dispatchers.IO) { db.allMeta() }
            meta = m
        }
    }

    /**
     * 各練習範圍嘅字數。COUNT 要掃成個 chars 表，開一次範圍選單就 11 個 COUNT，
     * 所以計完就記住，同一代唔使再計。未計好嗰陣回 null，畫面唔顯示字數住。
     */
    private val scopeCounts = mutableStateMapOf<String, Int>()
    private val counting = HashSet<String>()

    fun scopeCount(scope: Scope, gen: Int): Int? {
        val options = prefs.practiceOptions
        val key = "${scope.name}/$gen/" + if (scope.regional) options else ""
        scopeCounts[key]?.let { return it }
        if (ready && counting.add(key)) {
            viewModelScope.launch {
                val n = withContext(Dispatchers.IO) { db.countIn(scope, gen, options) }
                scopeCounts[key] = n
            }
        }
        return null
    }

    /**
     * 由錯字簿剔走一隻字。**一定要行 [dbWriter]**（唔好用 `Dispatchers.IO`）——
     * 嗰度有 64 條線，可以爬頭喺「啱啱答完、仲排緊隊」嗰次作答之前刪走，
     * 跟住嗰次作答一落地就將隻字寫返入錯字簿同排程度，等於剔唔走。
     */
    fun forget(cp: Int, gen: Int) {
        progressWrites.enqueue {
            progress.forget(cp, gen)
            viewModelScope.launch { dataVersion++ }
        }
    }

    init {
        viewModelScope.launch {
            progressWrites.status.collect { storageError = it.failure ?: startupWarning }
        }
        loadDb()
    }

    /**
     * 載入碼表（第一次開就先解壓）。
     *
     * 重點：ready / prepareBytes 一律喺主執行緒寫。碼表已經解壓過嘅時候，
     * 背景執行緒可以喺首次 composition 仲未行完就寫入，個 invalidation 會被丟掉，
     * 畫面就會永遠卡喺載入頁。
     */
    private fun loadDb() {
        if (loadJob?.isActive == true) return
        error = null
        loadJob = viewModelScope.launch {
            val counter = AtomicLong(0)
            try {
                // Prepare both stores before exposing the app. Migration/open failures must reach
                // the retry screen instead of escaping from an unobserved background launch.
                withContext(dbWriter) { progress.migrateAsync() }
                if (!withContext(Dispatchers.IO) { CangjieDb.isReady() }) {
                    val ticker = launch {
                        while (isActive) {
                            prepareBytes = counter.get()
                            delay(120)
                        }
                    }
                    try {
                        withContext(Dispatchers.IO) {
                            CangjieDb.prepare { counter.set(it) }
                        }
                    } finally {
                        ticker.cancel()
                    }
                    prepareBytes = counter.get()
                }
                _db = withContext(Dispatchers.IO) {
                    prepareHanFonts()
                    CangjieDb.get()
                }
                ready = true
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                error = t.message ?: t.toString()
            }
        }
    }

    /**
     * 載入失敗（例如解壓到一半冇位）之後撳「再試」。以前冇得再試，要殺咗個 App 重開。
     */
    fun retryLoad() {
        if (ready) return
        prepareBytes = 0
        loadDb()
    }

    private companion object {
        @OptIn(ExperimentalCoroutinesApi::class)
        val processWriter = Dispatchers.IO.limitedParallelism(1)
        val processWrites = PendingWrites(processWriter)
    }
}
