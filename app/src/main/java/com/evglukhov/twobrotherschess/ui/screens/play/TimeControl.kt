package com.evglukhov.twobrotherschess.ui.screens.play

import com.evglukhov.twobrotherschess.R

private const val BLITZ_MINUTES = 5
private const val RAPID_MINUTES = 10

internal enum class TimeControl(val label: Int, val minutes: Int) {
    Blitz(R.string.pass_blitz, BLITZ_MINUTES),
    Rapid(R.string.pass_rapid, RAPID_MINUTES),
    Unlimited(R.string.pass_unlimited, 0)
}
