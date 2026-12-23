package com.hamanpaul.healthintegrator.ui.training

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hamanpaul.healthintegrator.data.ExerciseSeeder
import com.hamanpaul.healthintegrator.data.TrainingRepository
import com.hamanpaul.healthintegrator.data.db.AppDatabase
import com.hamanpaul.healthintegrator.training.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 縮圖淘汰時會立刻回收；正在顯示的圖一旦被回收，下次繪製就會閃退。 */
class ExerciseThumbTest {
    @get:Rule val compose = ViewRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val ids = context.assets.list("exercise_images")!!.map { it.removeSuffix(".webp") }

    private fun ExerciseThumb.loadAndWait(id: String) {
        compose.onMain { load(id) }
        compose.waitUntil(5_000) { bitmap != null }
    }

    @Test fun a_bitmap_is_recycled_only_after_its_last_row_lets_go() {
        lateinit var row: LinearLayout
        lateinit var thumbs: List<ExerciseThumb>
        compose.setContent { row = row { thumbs = List(3) { put(ExerciseThumb(context, compose.scope), 48.dp, 48.dp) } } }
        val (first, second, other) = thumbs
        first.loadAndWait(ids[0])
        second.loadAndWait(ids[0])
        val shared = second.bitmap!!
        first.loadAndWait(ids[1]) // 其中一列換圖，另一列還在顯示
        ids.subList(2, 40).forEach { other.loadAndWait(it) } // 把快取擠滿，淘汰共用的那張
        assertFalse("還在顯示的圖不能回收", shared.isRecycled)
        compose.runOnIdle { second.invalidate() } // 重新繪製，用到已回收的圖會閃退
        compose.runOnIdle { row.removeView(second) }
        assertFalse("剛放手的圖先留在快取", shared.isRecycled)
        ids.subList(40, 60).forEach { other.loadAndWait(it) }
        assertTrue("擠出快取後要立刻回收", shared.isRecycled)
    }

    @Test fun two_rows_loading_the_same_picture_and_closing_while_loading_leave_nothing_behind() {
        lateinit var row: LinearLayout
        lateinit var thumbs: List<ExerciseThumb>
        compose.setContent { row = row { thumbs = List(2) { put(ExerciseThumb(context, compose.scope), 48.dp, 48.dp) } } }
        compose.onMain { thumbs.forEach { it.load(ids[50]) } }
        compose.waitUntil(5_000) { thumbs.all { it.bitmap != null } }
        assertFalse(thumbs.any { it.bitmap!!.isRecycled })
        compose.runOnIdle { thumbs.forEach { it.load(ids[51]) }; row.removeAllViews() }
        Thread.sleep(300)
        assertEquals(0, compose.onMain { showing.size })
    }

    /** 每次換頁或收合都會丟棄一些列；丟掉的列不能還拿著圖，留在畫面上的列要能點、圖不能被回收。 */
    @Test fun picker_rows_release_their_pictures_and_stay_usable() {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        ExerciseSeeder(context, db.exerciseDao()).seedIfEmpty()
        val repo = TrainingRepository(db.exerciseDao(), db.workoutDao())
        compose.setContent { put(ExercisePicker(context, compose.scope, repo, 1L, WeightUnit.KG, {}, {}), MATCH, MATCH) }
        fun <T> all(view: View, pick: (View) -> T?): List<T> =
            listOfNotNull(pick(view)) + (view as? ViewGroup)?.children.orEmpty().flatMap { all(it, pick) }
        fun thumbs() = compose.onMain { all(compose.content) { it as? ExerciseThumb } }
        fun check() {
            compose.waitUntil(5_000) { thumbs().let { it.isNotEmpty() && it.all { thumb -> thumb.bitmap != null } } }
            assertFalse("畫面上的圖被回收", thumbs().any { it.bitmap!!.isRecycled })
            assertTrue("畫面上的列沒有接上視窗", thumbs().all { it.isAttachedToWindow })
            assertEquals("丟掉的列還拿著圖", thumbs().toSet(), compose.onMain { showing.toSet() })
        }
        compose.waitUntil(5_000) { repo.allExercises().isNotEmpty() }
        compose.onNodeWithText("腿 系").performClick()
        check()
        val list = compose.onMain { all(compose.content) { it as? ListView }.single() }
        fun scroll(times: Int, dy: Int) = repeat(times) { compose.runOnIdle { list.scrollListBy(dy) } }
        scroll(8, 154)
        check()
        scroll(8, -154)
        check()
        // 重新綁定並排版後，還沒讓出主執行緒就檢查：這時有圖才代表不必重新解碼、不會閃。
        val blank = compose.onMain {
            (list.adapter as BaseAdapter).notifyDataSetChanged()
            fun exactly(size: Int) = View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
            list.measure(exactly(list.width), exactly(list.height))
            list.layout(list.left, list.top, list.right, list.bottom)
            all(list) { it as? ExerciseThumb }.count { it.bitmap == null }
        }
        assertEquals("清單更新時縮圖閃爍", 0, blank)
        repeat(3) { round ->
            scroll(20 + round, 700)
            check()
            scroll(12 + round, -500)
            check()
            compose.onNodeWithText("歷史").performClick()
            assertEquals(0, compose.onMain { showing.size })
            compose.onNodeWithText("型態").performClick()
            compose.onNodeWithText("推").performClick()
            check()
            compose.onNodeWithText("推").performClick()
            compose.onNodeWithText("系").performClick()
            check()
        }
        compose.runOnIdle { compose.content.removeAllViews() }
        assertEquals(0, compose.onMain { showing.size })
        db.close()
    }
}
