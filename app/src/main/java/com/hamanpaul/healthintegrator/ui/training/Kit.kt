package com.hamanpaul.healthintegrator.ui.training

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

const val DECIMAL = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

// Material 3 淺色主題中用到的顏色。
const val PRIMARY = 0xFF6750A4.toInt()
const val ON_SURFACE = 0xFF1D1B20.toInt()
const val ON_SURFACE_VARIANT = 0xFF49454F.toInt()
const val OUTLINE = 0xFF79747E.toInt()
const val CARD = 0xFFE6E0E9.toInt()
const val DIALOG = 0xFFECE6F0.toInt()
const val SELECTED = 0xFFE8DEF8.toInt()
const val ERROR = 0xFFB3261E.toInt()
const val ORANGE = 0xFFFF9800.toInt()

/** Material 3 字級：字高、行高、字距（sp）。 */
enum class Type(val size: Float, val line: Float, val spacing: Float, val medium: Boolean = false) {
    HEADLINE(24f, 32f, 0f), TITLE(22f, 28f, 0f), BODY(16f, 24f, 0.5f), BODY_MEDIUM(14f, 20f, 0.25f),
    BODY_SMALL(12f, 16f, 0.4f), LABEL(14f, 20f, 0.1f, true), LABEL_SMALL(11f, 16f, 0.5f, true),
    CHIP(9f, 16f, 0.5f, true),
}

private val metrics get() = Resources.getSystem().displayMetrics
val Int.dp: Int get() = (this * metrics.density).roundToInt()
private val Float.sp: Float get() = this * metrics.scaledDensity

fun TextView.style(type: Type, color: Int) {
    textSize = type.size
    letterSpacing = type.spacing / type.size
    if (type.medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    setLineSpacing(type.line.sp - paint.getFontMetricsInt(null), 1f)
    minHeight = type.line.sp.roundToInt() // 行距不影響單行文字的高度
    gravity = Gravity.CENTER_VERTICAL
    setTextColor(color)
}

/** 在背景執行緒讀寫資料。 */
suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

val ViewGroup.children: List<View> get() = List(childCount, ::getChildAt)

fun View.pad(horizontal: Int = 0, vertical: Int = 0) = setPadding(horizontal.dp, vertical.dp, horizontal.dp, vertical.dp)

/** 內距加在行高之外，與單行文字的最小高度一致。 */
fun TextView.pad(horizontal: Int = 0, vertical: Int = 0) {
    (this as View).pad(horizontal, vertical)
    minHeight += 2 * vertical.dp
}

fun View.margin(left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0) {
    (layoutParams as ViewGroup.MarginLayoutParams).setMargins(left.dp, top.dp, right.dp, bottom.dp)
}

fun rounded(color: Int, radius: Int, stroke: Int = 0) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radius.dp.toFloat()
    if (stroke != 0) setStroke(1.dp, stroke)
}

/**
 * 點擊時有漣漪效果；[content] 是平常的底色，[mask] 限制漣漪範圍。
 * 漣漪在第一次觸碰時才建立：RippleDrawable 遇到任何狀態改變都會跑動畫，視窗一取得焦點，整頁就會多畫十幾個 frame。
 */
@SuppressLint("ClickableViewAccessibility")
fun View.onTap(content: Drawable? = null, mask: Drawable = rounded(Color.WHITE, 0), action: (() -> Unit)?) {
    background = content
    if (action == null) return
    setOnClickListener { action() }
    setOnTouchListener { _, event ->
        if (event.actionMasked == MotionEvent.ACTION_DOWN && foreground == null) {
            foreground = RippleDrawable(ColorStateList.valueOf(0x1F1D1B20), null, mask)
        }
        false
    }
}

fun <V : View> ViewGroup.put(view: V, width: Int = WRAP, height: Int = WRAP, weight: Float = 0f): V {
    addView(view, LinearLayout.LayoutParams(if (weight > 0 && this is LinearLayout && orientation == 0) 0 else width, height, weight))
    return view
}

fun ViewGroup.column(width: Int = MATCH, height: Int = WRAP, weight: Float = 0f, build: LinearLayout.() -> Unit = {}) =
    put(LinearLayout(context), width, height, weight).apply { orientation = LinearLayout.VERTICAL; build() }

fun ViewGroup.row(width: Int = MATCH, height: Int = WRAP, weight: Float = 0f, build: LinearLayout.() -> Unit = {}) =
    put(LinearLayout(context), width, height, weight).apply { gravity = Gravity.CENTER_VERTICAL; build() }

/** 佔滿剩餘高度的捲動區；回傳裡面的直向容器。 */
fun ViewGroup.scroll(tag: String? = null, build: LinearLayout.() -> Unit = {}): LinearLayout {
    val scroller = put(ScrollView(context), MATCH, 0, 1f)
    scroller.tag = tag
    scroller.isVerticalScrollBarEnabled = false
    return scroller.column(build = build)
}

fun ViewGroup.text(
    text: CharSequence, type: Type = Type.BODY, color: Int = ON_SURFACE, width: Int = WRAP, weight: Float = 0f, tag: String? = null,
) = put(TextView(context).apply { style(type, color); this.text = text; this.tag = tag }, width, WRAP, weight)

/** 會回收列的清單；[row] 依序號回傳列，第二個參數是可重用的舊列。不能重用舊列的列要讓 [reusable] 回 false。 */
fun ViewGroup.list(count: () -> Int, reusable: (Int) -> Boolean = { true }, row: (Int, View?) -> View): BaseAdapter {
    val rows = object : BaseAdapter() {
        override fun getCount() = count()
        override fun getItem(position: Int) = position
        override fun getItemId(position: Int) = position.toLong()
        override fun getItemViewType(position: Int) = if (reusable(position)) 0 else IGNORE_ITEM_VIEW_TYPE
        override fun getView(position: Int, old: View?, parent: ViewGroup) = row(position, old)
    }
    put(ListView(context), MATCH, 0, 1f).apply {
        divider = null; setSelector(android.R.color.transparent); isVerticalScrollBarEnabled = false
        adapter = rows
    }
    return rows
}

/** 一個元件顯示多行：第一行用一般文字色，其餘沿用元件的顏色。比一行一個元件省記憶體。 */
fun TextView.titled(title: String, vararg rest: String?) {
    text = SpannableString(listOfNotNull(title, *rest).joinToString("\n"))
        .apply { setSpan(ForegroundColorSpan(ON_SURFACE), 0, title.length, 0) }
}

/** 觸控範圍 48dp、外觀 40dp 的按鈕；[filled] 為主要動作。 */
fun ViewGroup.button(
    label: String, tag: String? = null, filled: Boolean = false, enabled: Boolean = true,
    width: Int = WRAP, weight: Float = 0f, onClick: () -> Unit,
): TextView = text(label, Type.LABEL, 0, width, weight, tag).apply {
    val states = arrayOf(intArrayOf(android.R.attr.state_enabled), intArrayOf())
    setTextColor(ColorStateList(states, intArrayOf(if (filled) Color.WHITE else PRIMARY, 0x611D1B20)))
    gravity = Gravity.CENTER
    minHeight = 48.dp
    minWidth = 58.dp
    val pill = rounded(Color.WHITE, 20)
    if (filled) pill.color = ColorStateList(states, intArrayOf(PRIMARY, 0x1F1D1B20))
    val shape = InsetDrawable(pill, 0, 4.dp, 0, 4.dp)
    onTap(if (filled) shape else null, shape, onClick)
    pad(if (filled) 24 else 12)
    isEnabled = enabled
}

/** 單選標籤；[weight] 大於 0 時平分整列寬度。 */
fun ViewGroup.chip(
    label: String, selected: Boolean, weight: Float = 0f, tag: String? = null, onClick: () -> Unit,
) = text(label, Type.LABEL, if (selected) ON_SURFACE else ON_SURFACE_VARIANT, weight = weight, tag = tag).apply {
    gravity = Gravity.CENTER
    minHeight = 48.dp
    isSelected = selected
    fun shape(color: Int, stroke: Int) = InsetDrawable(rounded(color, 8, stroke), 0, 8.dp, 0, 8.dp)
    onTap(if (selected) shape(SELECTED, 0) else shape(0, OUTLINE), shape(Color.WHITE, 0), onClick)
    pad(if (weight > 0) 0 else 16)
    margin(right = 4)
}

/** Material 3 外框輸入欄；[label] 在有內容或取得焦點時浮到框線上。 */
class Field(
    context: Context, private val label: String?, initial: String, type: Int, private val onText: (String) -> Unit,
) : EditText(context) {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f.sp }
    private val top = if (label == null) 0 else 8.dp
    private var notify = false // 建構途中與程式改寫時不通知
    var isError = false
        set(value) { field = value; invalidate() }

    /** 由程式改寫；不會觸發 onText，內容相同時不動，避免游標跳動。 */
    var value: String
        get() = text.toString()
        set(value) {
            if (value != this.value) { notify = false; setText(value); setSelection(value.length); notify = true }
        }

    init {
        style(Type.BODY, ON_SURFACE)
        background = null
        hint = label
        isSingleLine = true
        setRawInputType(type) // 只決定鍵盤；內容對不對由畫面檢查並顯示錯誤
        imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN
        minHeight = 56.dp + top
        setPadding(16.dp, top, 16.dp, 0)
        gravity = Gravity.CENTER_VERTICAL
        value = initial
        notify = true
    }

    override fun onTextChanged(text: CharSequence, start: Int, before: Int, after: Int) {
        if (notify) onText(text.toString())
    }

    override fun onDraw(canvas: Canvas) {
        val color = if (isError) ERROR else if (isFocused) PRIMARY else OUTLINE
        val floating = label != null && (isFocused || text.isNotEmpty())
        setHintTextColor(if (floating) Color.TRANSPARENT else ON_SURFACE_VARIANT)
        canvas.save()
        canvas.translate(scrollX.toFloat(), scrollY.toFloat())
        if (floating) {
            small.color = if (color == OUTLINE) ON_SURFACE_VARIANT else color
            canvas.drawText(label!!, 16.dp.toFloat(), top + 4.dp.toFloat(), small)
            canvas.clipOutRect(12.dp.toFloat(), 0f, 20.dp + small.measureText(label), top * 2f)
        }
        line.color = color
        line.strokeWidth = (if (isFocused) 2 else 1).dp.toFloat()
        val inset = line.strokeWidth / 2
        val radius = 4.dp.toFloat()
        canvas.drawRoundRect(inset, top + inset, width - inset, height - inset, radius, radius, line)
        canvas.restore()
        super.onDraw(canvas)
    }
}

fun ViewGroup.field(
    label: String?, value: String = "", tag: String? = null, type: Int = InputType.TYPE_CLASS_TEXT,
    width: Int = MATCH, weight: Float = 0f, onText: (String) -> Unit,
): Field = put(Field(context, label, value, type, onText).apply { this.tag = tag }, width, WRAP, weight)

/** 目前開著的對話框。 */
var openDialog: OnceDialog? = null

/** 對話框外框：同時只會開一個；確認後鎖定兩個按鈕，連點只會送出一次；由呼叫端在寫入結束後 dismiss。 */
class OnceDialog(
    context: Context, title: String, tag: String, confirmLabel: String,
    onDismiss: () -> Unit, onConfirm: OnceDialog.() -> Unit, content: LinearLayout.(OnceDialog) -> Unit,
) : Dialog(context, android.R.style.Theme_Material_Light_Dialog_NoActionBar) {
    private val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private lateinit var confirm: TextView
    var valid = true
        set(value) { field = value; confirm.isEnabled = value }

    init {
        setContentView(FrameLayout(context).apply {
            background = rounded(DIALOG, 28)
            column {
                pad(24, 24)
                text(title, Type.HEADLINE).margin(bottom = 16)
                put(ScrollView(context), MATCH, WRAP, 1f).addView(body)
                row {
                    margin(top = 24)
                    gravity = Gravity.END
                    val cancel = button("取消", "$tag-cancel") { cancel() }
                    confirm = button(confirmLabel, "$tag-confirm") {
                        if (!confirm.isEnabled) return@button // 連點時，第二次點擊可能已經在排隊
                        setCancelable(false)
                        (body.children + cancel + confirm).forEach { it.isEnabled = false }
                        onConfirm()
                    }
                }
            }
        })
        body.content(this)
        setOnCancelListener { onDismiss() }
        window!!.setBackgroundDrawableResource(android.R.color.transparent)
        window!!.setLayout(minOf(480.dp, metrics.widthPixels - 48.dp), WRAP)
        if (openDialog == null) openDialog = this.apply { show() }
    }

    override fun dismiss() {
        super.dismiss()
        if (openDialog === this) openDialog = null
    }
}
