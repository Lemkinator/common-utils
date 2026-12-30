/*
 * Copyright 2024-2026 Leonard Lemke
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.lemke.commonutils.ui.utils

import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.lemke.commonutils.DestroyActivitiesRule
import de.lemke.commonutils.DrainMainLooperRule
import de.lemke.commonutils.track
import dev.oneuiproject.oneui.recyclerview.util.MultiSelector
import dev.oneuiproject.oneui.recyclerview.util.MultiSelectorDelegate
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import java.util.concurrent.TimeUnit.MILLISECONDS
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val ROW_HEIGHT = 100

private class RowHolder(
    row: View,
) : RecyclerView.ViewHolder(row)

private class RowAdapter(
    private val onLongClick: (View) -> Unit,
) : RecyclerView.Adapter<RowHolder>(),
    MultiSelector<Long> by MultiSelectorDelegate(onAllSelectorStateChanged = {}, onBlockActionMode = null) {
    val ids = mutableListOf(10L, 11L, 12L)

    init {
        setHasStableIds(true)
    }

    override fun getItemCount() = ids.size

    override fun getItemId(position: Int) = ids[position]

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): RowHolder {
        val row = TextView(parent.context)
        row.layoutParams = RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, ROW_HEIGHT)
        row.isFocusable = true
        row.setOnLongClickListener {
            onLongClick(it)
            true
        }
        return RowHolder(row)
    }

    override fun onBindViewHolder(
        holder: RowHolder,
        position: Int,
    ) = Unit
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SelectionUtilsRobolectricTest {
    @get:Rule
    val destroyActivities = DestroyActivitiesRule()

    @get:Rule
    val drainMainLooper = DrainMainLooperRule()

    private lateinit var list: RecyclerView
    private lateinit var adapter: RowAdapter
    private var actionModeStarts = 0

    @Before
    fun showList() {
        val activity =
            Robolectric
                .buildActivity(AppCompatActivity::class.java)
                .setup()
                .track(destroyActivities)
                .get()
        list = RecyclerView(activity)
        adapter = RowAdapter(::longClick)
        list.layoutManager = LinearLayoutManager(activity)
        list.adapter = adapter
        adapter.configureWith(list)
        activity.setContentView(list)
        idle()
    }

    private fun longClick(row: View) = list.startSelectionFromLongClick(row, ::startActionMode, ::toggle)

    private fun startActionMode() {
        actionModeStarts++
        adapter.toggleActionMode(true)
    }

    private fun toggle(position: Int) = adapter.toggleItem(adapter.getItemId(position), position)

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun idleForLongPress() {
        val timeout = ViewConfiguration.getTapTimeout() + ViewConfiguration.getLongPressTimeout()
        shadowOf(Looper.getMainLooper()).idleFor(timeout.toLong(), MILLISECONDS)
    }

    private fun row(position: Int): View = checkNotNull(list.findViewHolderForAdapterPosition(position)).itemView

    private fun longClickWithoutFinger(position: Int) {
        row(position).performAccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, null).shouldBeTrue()
        idle()
    }

    private fun touch(
        action: Int,
        position: Int,
        downTime: Long,
    ) {
        val row = row(position)
        val event =
            MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, row.width / 2f, row.top + row.height / 2f, 0)
        list.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun tap(position: Int) {
        val downTime = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, position, downTime)
        touch(MotionEvent.ACTION_UP, position, downTime)
        idle()
    }

    private fun dragWithFinger(
        from: Int,
        to: Int,
        holdFirst: Boolean,
    ) {
        val downTime = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, from, downTime)
        if (holdFirst) idleForLongPress()
        touch(MotionEvent.ACTION_MOVE, to, downTime)
        touch(MotionEvent.ACTION_UP, to, downTime)
        idle()
    }

    @Test
    fun `a long click without a finger on an untouched list selects that row`() {
        longClickWithoutFinger(1)

        actionModeStarts shouldBe 1
        adapter.getSelectedIds() shouldBe setOf(11L)
    }

    @Test
    fun `a long click without a finger after a tap on another row selects only the clicked row`() {
        tap(2)

        longClickWithoutFinger(0)

        adapter.getSelectedIds() shouldBe setOf(10L)
    }

    @Test
    fun `a held Enter key selects the focused row`() {
        val row = row(1)
        row.isFocusableInTouchMode = true
        row.requestFocus().shouldBeTrue()

        row.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        idleForLongPress()
        row.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        idle()

        adapter.getSelectedIds() shouldBe setOf(11L)
    }

    @Test
    fun `a long press and drag with a finger selects the dragged rows`() {
        dragWithFinger(from = 0, to = 1, holdFirst = true)

        adapter.getSelectedIds() shouldBe setOf(10L, 11L)
    }

    @Test
    fun `a swipe after a long click without a finger selects nothing more`() {
        tap(2)
        longClickWithoutFinger(0)

        dragWithFinger(from = 2, to = 1, holdFirst = false)

        adapter.getSelectedIds() shouldBe setOf(10L)
    }

    @Test
    fun `a long click without a finger adds the row to an active selection`() {
        longClickWithoutFinger(0)
        longClickWithoutFinger(1)

        adapter.getSelectedIds() shouldBe setOf(10L, 11L)
    }

    @Test
    fun `a long click on a row that just left the list does nothing`() {
        val row = row(1)
        adapter.ids.removeAt(1)
        adapter.notifyItemRemoved(1)

        longClick(row)

        actionModeStarts shouldBe 0
        adapter.getSelectedIds() shouldBe emptySet()
    }
}
