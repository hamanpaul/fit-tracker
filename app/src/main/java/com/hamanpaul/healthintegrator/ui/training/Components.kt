package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import com.hamanpaul.healthintegrator.training.calc.SetSummary
import com.hamanpaul.healthintegrator.training.data.ExerciseImages
import com.hamanpaul.healthintegrator.training.model.Exercise
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import com.hamanpaul.healthintegrator.training.model.WorkoutSet
import com.hamanpaul.healthintegrator.training.model.formatNumber
import kotlinx.coroutines.*

/** MOHOT 動作卡：中文名 + 英文副標 + 摘要，可展開顯示 set 表；長按下移一位。 */
fun ViewGroup.exerciseCard(
    exercise: Exercise, sets: List<WorkoutSet>, unit: WeightUnit, expanded: Boolean, onToggle: () -> Unit,
    editable: Boolean, onAddSet: () -> Unit, onDeleteAction: () -> Unit, onHistory: () -> Unit,
    actionId: Long = 0L, onMoveUp: (() -> Unit)? = null, onMoveDown: (() -> Unit)? = null,
    setRows: LinearLayout.() -> Unit,
) = column {
    background = rounded(CARD, 12)
    margin(top = 4, bottom = 4)
    row {
        onTap(mask = rounded(Color.WHITE, 12), action = onToggle)
        if (editable) setOnLongClickListener { onMoveDown?.invoke(); true }
        pad(12, 12)
        text("", color = ORANGE, weight = 1f).titled(exercise.nameZh, exercise.name, SetSummary.line(sets, unit))
        if (editable) {
            button("▲", "action-move-up-$actionId", enabled = onMoveUp != null) { onMoveUp?.invoke() }
            button("▼", "action-move-down-$actionId", enabled = onMoveDown != null) { onMoveDown?.invoke() }
            button("刪除", "action-delete-header", onClick = onDeleteAction)
        }
    }
    if (expanded) column {
        pad(12, 4)
        setColumns("#", "reps", unit.label, "休息", "疲勞度")
        setRows()
        exerciseActionControls(editable, onAddSet, onDeleteAction, onHistory)
    }
}

/** set 表的一列：第一欄（組序）半寬，其餘等寬。 */
fun ViewGroup.setColumns(vararg cells: String) = row {
    gravity = Gravity.TOP
    cells.forEachIndexed { i, cell -> text(cell, weight = if (i == 0) 0.5f else 1f).margin(left = if (i == 0) 0 else 8) }
}

fun ViewGroup.exerciseActionControls(
    editable: Boolean, onAddSet: () -> Unit, onDeleteAction: () -> Unit, onHistory: () -> Unit,
) = row {
    if (editable) {
        button("＋ 加組", "training-action-add-set", onClick = onAddSet)
        button("刪除動作", "training-action-delete", onClick = onDeleteAction)
    }
    button("參數回顧", onClick = onHistory)
}

fun ViewGroup.trainingSetRow(
    set: WorkoutSet, unit: WeightUnit, editable: Boolean, onEdit: () -> Unit, onDelete: () -> Unit,
) = row {
    column(weight = 1f) {
        tag = "training-set-row-${set.id}"
        onTap(action = onEdit.takeIf { editable })
        pad(vertical = 4)
        setColumns(
            "${set.setIndex}", "${set.reps}", formatNumber(unit.displayFromKg(set.weightKg)),
            set.restSeconds?.toString() ?: "-", set.fatigue?.label ?: "-",
        )
    }
    if (editable) button("刪除", "training-set-delete-${set.id}", onClick = onDelete)
}

/** 正拿著圖的縮圖元件。 */
internal val showing = HashSet<ExerciseThumb>()

/** 最近的縮圖。硬體點陣圖佔 GPU 記憶體，等 GC 太慢，所以沒人用時立刻回收。 */
private val thumbnails = object : LruCache<String, Bitmap>(16) {
    override fun entryRemoved(evicted: Boolean, key: String, old: Bitmap, new: Bitmap?) = recycleIfUnused(old)
}

/** 清單重排時兩列可能短暫共用一張圖，所以要看所有元件，不能只看換圖的那一個。 */
private fun recycleIfUnused(bitmap: Bitmap) {
    if (showing.none { it.bitmap === bitmap } && bitmap !in thumbnails.snapshot().values) bitmap.recycle()
}

/** 一次最多解兩張：快速捲動時，排隊中的圖會隨畫面離開而取消，不會全部解碼。 */
@OptIn(ExperimentalCoroutinesApi::class)
private val decoder = Dispatchers.IO.limitedParallelism(2)

/** 直接解碼成顯示尺寸（圖示是單色，每像素 2 bytes 就夠），再移到 GPU，不留 CPU 端副本。 */
private fun decode(assets: AssetManager, id: String, px: Int): Bitmap? = runCatching {
    // 256 是原圖邊長
    val options = BitmapFactory.Options().apply { inDensity = 256; inTargetDensity = px; inPreferredConfig = Bitmap.Config.RGB_565 }
    val decoded = assets.open(ExerciseImages.assetPath(id)).use { BitmapFactory.decodeStream(it, null, options) }!!
    decoded.copy(Bitmap.Config.HARDWARE, false)?.also { decoded.recycle() } ?: decoded
}.getOrNull()

/** 專案生成的離線動作圖示；動作庫的每個動作都有圖（ExerciseImageAssetsTest）。 */
class ExerciseThumb(context: Context, private val scope: CoroutineScope) : ImageView(context) {
    private var loading: Job? = null
    private var id = ""
    var bitmap: Bitmap? = null
        private set(value) {
            val old = field
            field = value
            setImageBitmap(value)
            if (value != null) showing += this else showing -= this
            old?.let(::recycleIfUnused)
        }

    init { contentDescription = "動作圖示"; background = rounded(0, 6); clipToOutline = true }

    fun load(id: String) {
        release()
        this.id = id
        bitmap = thumbnails.get(id)
        if (bitmap == null) loading = scope.launch {
            withContext(decoder) { decode(context.assets, id, 48.dp).also { if (!isActive) it?.recycle() } }
                ?.let { thumbnails.put(id, it); bitmap = it }
        }
    }

    // ListView 收回的列可能直接丟棄，不會再收到 onDetachedFromWindow，所以兩處都要放掉；重用前一定會再 load。
    override fun onStartTemporaryDetach() { super.onStartTemporaryDetach(); release() }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); release() }

    /** 圖放回快取最前面：清單更新時每一列都會先放手再重新綁定，留著才不會閃一下。 */
    private fun release() {
        loading?.cancel()
        bitmap?.let { if (thumbnails.get(id) == null) thumbnails.put(id, it) }
        bitmap = null
    }
}
