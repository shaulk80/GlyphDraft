package spike

/**
 * When the open window is read. Written as `name:key=value,...`.
 *
 * - [pause] s of quiet end a phrase, which is then read.
 * - [commit] s: from this length on the window is finished at the end of a phrase; 0 finishes every phrase by itself.
 *   A shorter window stays open: the next phrase is read together with it, and its text may change.
 * - [interim] s: the open window is also read in the middle of a phrase, after this much new sound; 0: never.
 * - [max] s: a window of this length is cut, in the longest pause of its second half.
 * - [vad]: quiet is what the voice detector does not take for speech; else the product's level rule.
 * - [gate]: a window in which the voice detector heard less than 0.3 s of speech is not read.
 * - [mixed]: what is read in the middle of a phrase is read by base, the rest by the model of the run.
 */
data class Rule(
    val name: String,
    val pause: Double,
    val commit: Double,
    val interim: Double,
    val max: Double,
    val vad: Boolean,
    val gate: Boolean,
    val mixed: Boolean,
) {
    companion object {
        fun parse(text: String): Rule {
            val name = text.substringBefore(':')
            val values = text.substringAfter(':', "").split(',').filter { it.isNotEmpty() }.associate { it.substringBefore('=') to it.substringAfter('=') }
            fun number(key: String, usual: Double) = values[key]?.toDouble() ?: usual

            return Rule(
                name,
                pause = number("pause", 0.6),
                commit = number("commit", 0.0),
                interim = number("interim", 0.0),
                max = number("max", 30.0),
                vad = number("vad", 1.0) > 0,
                gate = number("gate", 1.0) > 0,
                mixed = number("mixed", 0.0) > 0,
            )
        }
    }
}
