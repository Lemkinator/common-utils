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

import android.view.View
import androidx.recyclerview.widget.RecyclerView

/**
 * Starts a selection from a long click on [row]. Without a finger on [row] it toggles only [row]: a long click from an
 * accessibility service or a held Enter key has no touch to drag from.
 *
 * [startActionMode] runs on every long click, also in an active selection. The position that [toggle] gets is the position in
 * the list's whole adapter, and [row] is a direct child of the list.
 *
 * [row] must not be `focusableInTouchMode`: a finger then counts as none, and its drag is lost.
 */
public fun RecyclerView.startSelectionFromLongClick(
    row: View,
    startActionMode: () -> Unit,
    toggle: (position: Int) -> Unit,
) {
    val position = getChildAdapterPosition(row)
    // A held Enter key presses the row too, so only an unfocused pressed row has a finger on it.
    val isTouched = row.isPressed && !row.isFocused
    if (position == RecyclerView.NO_POSITION) return
    startActionMode()
    // seslStartLongPressMultiSelection() selects at the last touch position and only a finger's ACTION_UP ends it.
    if (isTouched) seslStartLongPressMultiSelection() else toggle(position)
}
