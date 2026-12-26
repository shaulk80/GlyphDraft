package com.glyphdraft.ui.batch

import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.state.InputKind
import kotlin.test.Test
import kotlin.test.assertEquals

/** A file whose id is its name, and that nobody opens. */
private fun named(name: String) = BatchFile(name, name, InputKind.Image) { Outcome.Failure("not opened here") }

private fun listOfNames(names: String): List<BatchEntry> = names.split(' ').map { BatchEntry(named(it)) }

private fun List<BatchEntry>.names(): String = joinToString(" ") { it.file.name }

class BatchListTest {
    @Test
    fun namesAreSortedAsAReaderExpects() {
        // the names, in the order expected
        val cases =
            listOf(
                listOf("page 1.jpg", "page 2.jpg", "page 10.jpg"),
                listOf("a.jpg", "B.jpg", "c.jpg"),
                listOf("scan2_1.png", "scan2_12.png", "scan10_1.png"),
                listOf("1.jpg", "007.jpg", "8.jpg", "letter.jpg"),
                listOf("99999999999999999998.jpg", "99999999999999999999.jpg", "100000000000000000000.jpg"),
                listOf("Письмо 2.jpg", "письмо 10.jpg"),
                listOf("", "a", "a1"),
            )

        for (expected in cases) {
            assertEquals(expected, expected.reversed().sortedWith(NaturalOrder))
        }
    }

    @Test
    fun newFilesFollowTheOthersByNameAndNoneIsThereTwice() {
        val list = listOfNames("z b").withAdded(listOf("p10", "b", "p2", "p2").map(::named))

        assertEquals("z b p2 p10", list.names())
    }

    @Test
    fun selectedFilesMoveByOnePlace() {
        // the files moved, up or down, the order expected
        val cases =
            listOf(
                Triple("c", true, "a c b d"),
                Triple("b", false, "a c b d"),
                Triple("b c", true, "b c a d"),
                Triple("b c", false, "a d b c"),
                Triple("b d", true, "b a d c"),
                // The first is at the end already: it stays, and the one beside it does not jump over it.
                Triple("a b", true, "a b c d"),
                Triple("a c", true, "a c b d"),
                Triple("c d", false, "a b c d"),
            )

        for ((moved, up, expected) in cases) {
            assertEquals(expected, listOfNames("a b c d").movedByOne(moved.split(' ').toSet(), up).names(), "$moved, up: $up")
        }
    }

    @Test
    fun selectedFilesMoveTogetherBesideAnother() {
        // the files moved, the target, before or after it, the order expected
        val cases =
            listOf(
                listOf("a c", "d", "after") to "b d a c",
                listOf("a c", "d", "before") to "b a c d",
                listOf("d", "a", "before") to "d a b c",
                listOf("a c", "c", "after") to "a b c d",
                listOf("a", "gone", "after") to "a b c d",
            )

        for ((move, expected) in cases) {
            val (moved, target, side) = move
            assertEquals(expected, listOfNames("a b c d").movedBeside(moved.split(' ').toSet(), target, side == "after").names(), "$move")
        }
    }
}
