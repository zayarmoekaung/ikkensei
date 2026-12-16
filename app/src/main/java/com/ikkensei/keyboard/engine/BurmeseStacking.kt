package com.ikkensei.keyboard.engine

/**
 * Turns unstacked spelling into ပါဌ်ဆင့်: သဒ်ဓါ -> သဒ္ဓါ, သင်ဘော -> သင်္ဘော.
 *
 * A stacked letter is just an အသက် letter with the next consonant under it, but most
 * အသက် + consonant pairs must stay as they are (မြန်မာ). Only pairs that Pali spelling allows
 * are stacked: letters from the same row (ဝဂ်), လ်လ, သ်သ (-> ဿ), and င် before the letters it rides on.
 */
internal object BurmeseStacking {
    private const val ASAT = '်'    // ်
    private const val VIRAMA = '္'  // ္
    private const val NGA = 'င'

    private val ROWS = listOf("ကခဂဃင", "စဆဇဈဉ", "ဋဌဍဎဏ", "တထဒဓန", "ပဖဗဘမ")
    private const val AFTER_KINZI = "ကခဂဃဘ"

    /** Stacks the last pair in [word] that can be stacked, or returns null if there is none. */
    fun stackLast(word: String): String? {
        for (i in word.length - 3 downTo 0) {
            val stacked = if (word[i + 1] == ASAT) stack(word[i], word[i + 2]) else null
            if (stacked != null) return word.substring(0, i) + stacked + word.substring(i + 3)
        }
        return null
    }

    private fun stack(upper: Char, lower: Char): String? = when {
        upper == NGA -> if (lower in AFTER_KINZI) "$NGA$ASAT$VIRAMA$lower" else null
        upper == 'သ' && lower == 'သ' -> "ဿ"
        upper == 'လ' && lower == 'လ' || sameRowPair(upper, lower) -> "$upper$VIRAMA$lower"
        else -> null
    }

    /** က်က က်ခ, ဂ်ဂ ဂ်ဃ, and a row's nasal (ဉ ဏ န မ) before any letter of its row. */
    private fun sameRowPair(upper: Char, lower: Char): Boolean {
        val row = ROWS.find { upper in it } ?: return false
        val below = row.indexOf(lower)
        return when (row.indexOf(upper)) {
            0 -> below in 0..1
            2 -> below in 2..3
            4 -> below >= 0
            else -> false
        }
    }
}
