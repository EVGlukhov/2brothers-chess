package com.evglukhov.twobrotherschess.data.bluetooth

import java.io.IOException

enum class Side(val code: Int) {
    Random(0),
    White(1),
    Black(2);

    fun resolveHost(guest: Side, toss: () -> Boolean = { kotlin.random.Random.nextBoolean() }): Side =
        when {
            this != Random -> this
            guest == White -> Black
            guest == Black -> White
            toss() -> White
            else -> Black
        }

    companion object {
        fun fromCode(code: Int): Side = entries.firstOrNull { it.code == code }
            ?: throw IOException("Missing or invalid side preference")
    }
}
