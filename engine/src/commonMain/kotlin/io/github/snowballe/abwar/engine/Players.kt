package io.github.snowballe.abwar.engine

/** Raison pour laquelle une liste de noms ne forme pas une partie valide. */
sealed interface PlayersError {
    data object EmptyName : PlayersError
    data class Duplicate(val name: String) : PlayersError
    data class TooFew(val min: Int) : PlayersError
}

/** Liste de joueurs aux noms uniques (espaces normalisés, casse ignorée). */
class Players private constructor(val names: List<String>) {
    val size: Int get() = names.size

    companion object {
        const val MIN_PLAYERS = 3

        /** Première erreur trouvée dans [names], ou null s'ils forment une partie valide. */
        fun validate(names: List<String>): PlayersError? {
            val trimmed = names.map(::normalize)
            if (trimmed.any { it.isEmpty() }) return PlayersError.EmptyName
            val duplicate = trimmed.groupBy { it.lowercase() }.values.firstOrNull { it.size > 1 }
            if (duplicate != null) return PlayersError.Duplicate(duplicate.first())
            if (trimmed.size < MIN_PLAYERS) return PlayersError.TooFew(MIN_PLAYERS)
            return null
        }

        fun of(names: List<String>): Players {
            val error = validate(names)
            require(error == null) { "Joueurs invalides : $error" }
            return Players(names.map(::normalize))
        }

        fun of(vararg names: String): Players = of(names.toList())

        private fun normalize(name: String): String = name.trim().replace(Regex("\\s+"), " ")
    }
}
