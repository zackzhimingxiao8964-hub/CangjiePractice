package com.cangjie.practice.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.cangjie.practice.ui.UiLanguage

/**
 * Navigation 3 嘅目的地。
 *
 * Nav3 冇路由字串、冇 graph —— back stack 就係一條 `List<NavKey>`，push 就係 `+=`，
 * pop 就係 `removeLastOrNull()`。所以呢度淨係定義「有邊啲頁」同佢個標題，
 * 至於邊個 key 擺喺邊條 stack 就交俾 [TopLevelBackStack]。
 *
 * [id] 係存檔用嘅穩定代號。**唔可以**用 `this::class.simpleName` —— release build
 * 開咗 R8，類別名會俾佢改走。
 */
sealed interface CjKey : NavKey {
    val id: String

    /** 頂欄標題。空即係用 app 名。 */
    val title: String
    fun title(language: UiLanguage): String = title

    /**
     * 呢一版算唔算「仲喺個 tab 入面」—— 算嘅話底欄／側欄照出。
     *
     * 字典嘅字卡就係噉：喺闊螢幕佢根本同清單並排（同一個 scene），
     * 收起底欄會好突兀；喺窄機佢係獨立一版，但都仲係字典嘅一部分，
     * 留住底欄反而轉得快。相反，字根表、拆碼法、設定、遊戲嗰啲係真・內頁，
     * 收起底欄慳返嗰十幾 dp 俾內容。
     */
    val staysInTab: Boolean get() = false
}

/** 底欄／側欄嗰六個主頁。 */
sealed interface TopLevelKey : CjKey {
    val label: String
    override val title: String get() = label
    val icon: ImageVector
}

data object PracticeKey : TopLevelKey {
    override val id = "practice"
    override val label = "練習"
    override val icon = Icons.Default.Edit
}

/**
 * 字根課程。擺喺「練習」之後 —— 由零開始嗰個人，第一件事應該係跟住課程行，
 * 唔係喺十萬字度隨機出題。
 */
data object CurriculumKey : TopLevelKey {
    override val id = "curriculum"
    override val label = "課程"
    override val icon = Icons.Default.School
}

data object ChallengeKey : TopLevelKey {
    override val id = "challenge"
    override val label = "挑戰"
    override val icon = Icons.Default.SportsEsports
}

data object PassageKey : TopLevelKey {
    override val id = "passage"
    override val label = "文章"
    override val icon = Icons.AutoMirrored.Filled.MenuBook
}

data object LookupKey : TopLevelKey {
    override val id = "lookup"
    override val label = "字典"
    override val icon = Icons.Default.Search
}

data object StatsKey : TopLevelKey {
    override val id = "stats"
    override val label = "進度"
    override val icon = Icons.Default.Insights
}

val TOP_LEVEL: List<TopLevelKey> =
    listOf(PracticeKey, CurriculumKey, ChallengeKey, PassageKey, LookupKey, StatsKey)

// ---------------------------------------------------------------- 內頁

data object RadicalKey : CjKey {
    override val id = "radical"
    override val title = "字根表"
}

data object QuizKey : CjKey {
    override val id = "quiz"
    override val title = "字根測驗"
}

/** 拆碼法：八條取碼規則。逐字拆解喺字典嘅字卡度（撳字例會開字卡）。 */
data object SplitKey : CjKey {
    override val id = "split"
    override val title = "拆碼法"
}

data object SettingsKey : CjKey {
    override val id = "settings"
    override val title = "設定"
}

/** 資料來源與授權：設定頁、關於、字卡底嘅出處標籤都開呢版。 */
data object SourcesKey : CjKey {
    override val id = "sources"
    override val title = "資料來源與授權"
}

data object ReviewKey : CjKey {
    override val id = "review"
    override val title = "錯字重溫"
    override fun title(language: UiLanguage) = language.text(title, "錯字複習")
}

/** 限時挑戰。由挑戰頁揀完玩法先入。 */
data object TimeAttackKey : CjKey {
    override val id = "timeAttack"
    override val title = "限時挑戰"
}

/** 生存挑戰（新小遊戲）。 */
data object SurvivalKey : CjKey {
    override val id = "survival"
    override val title = "生存挑戰"
}

/** 課程入面嘅一課：認字根 → 字根測驗 → 打字。由課程總覽撳入去。 */
data class LessonKey(val n: Int) : CjKey {
    override val id = "lesson:$n"
    override val title = "第 $n 課"
}

/** 課程入面嘅階段溫習（學完一類字母之後）。[n] 係佢跟住嗰一課。 */
data class CheckpointKey(val n: Int) : CjKey {
    override val id = "checkpoint:$n"
    override val title = "階段溫習"
    override fun title(language: UiLanguage) = language.text(title, "階段複習")
}

/**
 * 字典嘅字卡。喺闊螢幕會同字典清單並排（見 `ListDetailSceneStrategy`），
 * 窄機就係一版獨立嘅頁，撳返回就返清單。
 */
data class CharDetailKey(val cp: Int) : CjKey {
    override val id = "char:$cp"
    override val title = String(Character.toChars(cp))
    override val staysInTab = true
}

// ---------------------------------------------------------------- 存檔

private val BY_ID: Map<String, CjKey> = listOf(
    PracticeKey, CurriculumKey, ChallengeKey, PassageKey, LookupKey, StatsKey,
    RadicalKey, QuizKey, SplitKey, SettingsKey, ReviewKey,
    TimeAttackKey, SurvivalKey, SourcesKey
).associateBy { it.id }

/** [CjKey.id] 轉返個 key。認唔到（例如舊版存落嘅頁而家冇咗）就回 null。 */
fun keyOfId(id: String): CjKey? {
    BY_ID[id]?.let { return it }
    if (id.startsWith("char:")) {
        return id.removePrefix("char:").toIntOrNull()?.let { CharDetailKey(it) }
    }
    if (id.startsWith("lesson:")) {
        return id.removePrefix("lesson:").toIntOrNull()?.let { LessonKey(it) }
    }
    if (id.startsWith("checkpoint:")) {
        return id.removePrefix("checkpoint:").toIntOrNull()?.let { CheckpointKey(it) }
    }
    return null
}
