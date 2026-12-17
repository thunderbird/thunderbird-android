package net.thunderbird.feature.mail.message.composer.internal.ui.editor

import net.thunderbird.feature.mail.message.composer.internal.ui.editor.HtmlMessageEditorContract.State

private const val DEFAULT_MAX_SNAPSHOTS = 50

/** Bounded undo and redo stacks of editor states. */
internal class EditorHistory(
    private val maxSnapshots: Int = DEFAULT_MAX_SNAPSHOTS,
) {
    private val undoStack = ArrayDeque<State>()
    private val redoStack = ArrayDeque<State>()
    private var lastCoalesceKey: String? = null

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** Records the state before a change. Consecutive changes with the same [coalesceKey] are undone together. */
    fun record(previous: State, coalesceKey: String? = null) {
        if (coalesceKey == null || coalesceKey != lastCoalesceKey) {
            undoStack.addLast(previous)
            if (undoStack.size > maxSnapshots) undoStack.removeFirst()
        }
        redoStack.clear()
        lastCoalesceKey = coalesceKey
    }

    fun undo(current: State): State? = move(from = undoStack, to = redoStack, current = current)

    fun redo(current: State): State? = move(from = redoStack, to = undoStack, current = current)

    fun endCoalescing() {
        lastCoalesceKey = null
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        lastCoalesceKey = null
    }

    private fun move(from: ArrayDeque<State>, to: ArrayDeque<State>, current: State): State? {
        lastCoalesceKey = null
        return from.removeLastOrNull()?.also { to.addLast(current) }
    }
}
