package com.cangjie.practice.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList

/**
 * 六個主頁各自一條 back stack，再攤平做一條交俾 `NavDisplay`。
 *
 * Nav3 本身冇「tab」呢個概念，所以呢個係官方 recipe 嗰隻做法：每個底欄項目
 * 開一條自己嘅 stack，`backStack` 就係全部攤平（**行緊嗰個 tab 一定排最後**，
 * 所以尾巴就係而家見到嗰版）。咁樣做嘅好處係：
 *
 *  - 喺「字典」入面撳咗個字入詳情，跳去「練習」再撳返「字典」，仲係停喺詳情度；
 *  - 其他 tab 嘅 entry 一直留喺攤平嗰條 list 度，所以 `NavDisplay` 嘅
 *    `SaveableStateHolder` 會幫佢哋保住畫面狀態（碌到邊、打咗幾多字）。
 *
 * 個 stack 會跟住 `rememberSaveable` 過 process death（見 [Saver]），
 * 逐個 key 用 [CjKey.id] 存字串，唔靠反射亦唔怕 R8 改名。
 */
class TopLevelBackStack private constructor(rows: List<List<CjKey>>) {

    constructor(start: TopLevelKey) : this(listOf(listOf(start)))

    /** tab → 佢自己嗰條 stack。LinkedHashMap 嘅次序就係攤平嘅次序。 */
    private val stacks = LinkedHashMap<CjKey, SnapshotStateList<CjKey>>().apply {
        rows.filter { it.isNotEmpty() }.forEach { row ->
            put(row.first(), mutableStateListOf<CjKey>().apply { addAll(row) })
        }
    }

    /** 而家揀住邊個底欄項目。 */
    var topLevelKey by mutableStateOf(stacks.keys.last())
        private set

    /** 攤平咗、直接餵俾 `NavDisplay` 嗰條。 */
    val backStack: SnapshotStateList<CjKey> = mutableStateListOf<CjKey>().also { flatten(it) }

    /** 而家見到嗰版。 */
    val current: CjKey get() = backStack.last()

    /** 而家係咪停喺某個底欄項目本身（唔係佢下面嘅內頁）。 */
    val atTopLevel: Boolean get() = current is TopLevelKey

    private fun flatten(into: SnapshotStateList<CjKey> = backStack) {
        into.clear()
        stacks.values.forEach { into.addAll(it) }
    }

    /** 撳底欄／側欄。已經喺嗰度就當「返去嗰個 tab 嘅第一頁」。 */
    fun switchTo(key: TopLevelKey) {
        if (key == topLevelKey) {
            // 撳返同一個掣：收返嗰個 tab 開咗嘅內頁，返去頂
            stacks[key]?.let { stack ->
                while (stack.size > 1) stack.removeAt(stack.lastIndex)
            }
        } else {
            // 搬去最尾（LinkedHashMap 要 remove 完再 put 先會換位）
            val existing = stacks.remove(key)
            stacks[key] = existing ?: mutableStateListOf(key)
            topLevelKey = key
        }
        flatten()
    }

    /** 喺而家嗰個 tab 下面開一版。同一版連撳兩次唔會叠上去。 */
    fun push(key: CjKey) {
        val stack = stacks[topLevelKey] ?: return
        if (stack.lastOrNull() == key) return
        stack.add(key)
        flatten()
    }

    /**
     * 返回。剩返最後一版就唔郁 —— 交返俾系統（撳多次就退出 app），
     * 唔係嘅話個 back stack 會變空，`NavDisplay` 會直接掟 exception。
     */
    fun pop() {
        if (backStack.size <= 1) return
        val stack = stacks[topLevelKey] ?: return
        stack.removeAt(stack.lastIndex)
        if (stack.isEmpty()) {
            stacks.remove(topLevelKey)
            topLevelKey = stacks.keys.last()
        }
        flatten()
    }

    companion object {
        /** 一個 tab 一行，行入面用 `>` 分隔（例：`lookup>char:35492`）。 */
        val Saver = listSaver<TopLevelBackStack, String>(
            save = { it.stacks.values.map { stack -> stack.joinToString(">") { k -> k.id } } },
            restore = { rows ->
                val parsed = rows.map { row -> row.split('>').mapNotNull(::keyOfId) }
                    .filter { it.isNotEmpty() && it.first() is TopLevelKey }
                if (parsed.isEmpty()) TopLevelBackStack(PracticeKey) else TopLevelBackStack(parsed)
            }
        )
    }
}

@Composable
fun rememberTopLevelBackStack(start: TopLevelKey = PracticeKey): TopLevelBackStack =
    rememberSaveable(saver = TopLevelBackStack.Saver) { TopLevelBackStack(start) }
