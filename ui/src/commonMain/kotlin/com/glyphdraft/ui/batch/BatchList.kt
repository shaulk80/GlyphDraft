package com.glyphdraft.ui.batch

/** [files] come after the others, in order by name; one that is in the list already is not added again. */
internal fun List<BatchEntry>.withAdded(files: List<BatchFile>): List<BatchEntry> {
    val known = mapTo(mutableSetOf()) { it.id }
    val added = files.filter { known.add(it.id) }
    return this + added.map { BatchEntry(it) }.sortedByName()
}

internal fun List<BatchEntry>.sortedByName(): List<BatchEntry> = sortedWith(compareBy(NaturalOrder) { it.file.name })

/** The files [ids] go up or down by one place. Those that have reached the end stay there. */
internal fun List<BatchEntry>.movedByOne(ids: Set<String>, up: Boolean): List<BatchEntry> {
    val moved = toMutableList()
    val step = if (up) -1 else 1
    // From the end they move to, so that files side by side stay together.
    val places = if (up) indices else indices.reversed()
    for (place in places) {
        val entry = moved[place]
        val neighbour = moved.getOrNull(place + step)
        if (neighbour != null && entry.id in ids && neighbour.id !in ids) {
            moved[place + step] = entry
            moved[place] = neighbour
        }
    }

    return moved
}

/** Puts the files [ids] together, before the file [target] or [after] it; dropped on one of themselves they stay. */
internal fun List<BatchEntry>.movedBeside(ids: Set<String>, target: String, after: Boolean): List<BatchEntry> {
    val (moved, others) = partition { it.id in ids }
    val place = others.indexOfFirst { it.id == target }
    if (place < 0) {
        return this
    }

    val split = if (after) place + 1 else place
    return others.take(split) + moved + others.drop(split)
}

/** The list with [entry] in the place of the one of the same file. */
internal fun List<BatchEntry>.with(entry: BatchEntry): List<BatchEntry> = map { if (it.id == entry.id) entry else it }
