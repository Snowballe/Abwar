package io.github.snowballe.abwar.engine

/** Fourchettes de gorgées, bornes incluses. */
private const val EASY_MIN = 1
private const val EASY_MAX = 3
private const val MEDIUM_MIN = 1
private const val MEDIUM_MAX = 6
private const val HARD_MIN = 1
private const val HARD_MAX = 9

enum class Difficulty(val sips: IntRange) {
    EASY(EASY_MIN..EASY_MAX),
    MEDIUM(MEDIUM_MIN..MEDIUM_MAX),
    HARD(HARD_MIN..HARD_MAX),
}
