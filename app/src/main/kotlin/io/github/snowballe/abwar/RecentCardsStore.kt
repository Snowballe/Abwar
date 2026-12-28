package io.github.snowballe.abwar

import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Ids des cartes tirées lors des dernières parties, pour les faire passer en dernier à la suivante. */
class RecentCardsStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Cartes vues dans les [KEPT_GAMES] dernières parties. Un fichier illisible compte comme vide. */
    fun recentlySeen(): Set<Int> = games().flatten().toSet()

    /** Ajoute une partie terminée ou quittée ; seules les [KEPT_GAMES] dernières sont gardées. */
    fun record(ids: List<Int>) {
        if (ids.isEmpty()) return
        val games = (games() + listOf(ids)).takeLast(KEPT_GAMES)
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(json.encodeToString(games).toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun games(): List<List<Int>> =
        if (!file.exists()) emptyList() else runCatching { json.decodeFromString<List<List<Int>>>(file.readText()) }.getOrDefault(emptyList())

    companion object {
        const val FILE_NAME = "recent_cards.json"
        const val KEPT_GAMES = 2
    }
}
