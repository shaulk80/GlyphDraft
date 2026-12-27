package com.glyphdraft.ui.batch

/** The files that are selected in the list, to move or remove them together. [anchor] is where a click with Shift starts. */
internal data class FileSelection(val ids: Set<String> = emptySet(), val anchor: String? = null) {
    val size: Int get() = ids.size

    operator fun contains(id: String): Boolean = id in ids

    /**
     * A click on the file [id]: alone it selects this one only, with [adds] (Ctrl, or the box of the file) it adds or takes
     * away, and with [reaches] (Shift) it selects all of the [shown] files from the anchor up to here.
     */
    fun clicked(id: String, shown: List<String>, adds: Boolean = false, reaches: Boolean = false): FileSelection {
        val from = shown.indexOf(anchor)
        val to = shown.indexOf(id)
        if (reaches && from >= 0 && to >= 0) {
            return copy(ids = shown.subList(minOf(from, to), maxOf(from, to) + 1).toSet())
        }

        val chosen =
            when {
                !adds -> setOf(id)
                id in ids -> ids - id
                else -> ids + id
            }
        return FileSelection(chosen, anchor = id)
    }

    /** What a button or a drag on the file [id] is about: every selected file when it is one of them. */
    fun with(id: String): Set<String> = if (id in ids) ids else setOf(id)

    fun without(removed: Set<String>): FileSelection = copy(ids = ids - removed)
}
