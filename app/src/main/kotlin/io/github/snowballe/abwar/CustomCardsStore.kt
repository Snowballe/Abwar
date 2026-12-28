package io.github.snowballe.abwar

import io.github.snowballe.abwar.engine.CardDraft
import io.github.snowballe.abwar.engine.CustomDeck
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Cartes perso, dans un fichier au format [CustomDeck.encode]. */
class CustomCardsStore(private val file: File) {

    /** Résultat de la lecture : les cartes, et si un fichier illisible a été mis de côté. */
    data class Loaded(val drafts: List<CardDraft>, val brokenFileKept: Boolean)

    /**
     * Lit les cartes. Un fichier illisible n'est jamais écrasé : il est renommé à côté
     * (`custom_cards.json.illisible`), et on repart d'une liste vide.
     */
    fun load(): Loaded {
        if (!file.exists()) return Loaded(emptyList(), brokenFileKept = false)
        return try {
            Loaded(CustomDeck.decode(file.readText()), brokenFileKept = false)
        } catch (_: IllegalArgumentException) {
            val aside = File(file.parentFile, file.name + ".illisible")
            Files.move(file.toPath(), aside.toPath(), StandardCopyOption.REPLACE_EXISTING)
            Loaded(emptyList(), brokenFileKept = true)
        }
    }

    /** Écrit de façon atomique : fichier temporaire synchronisé sur le disque, puis renommage. */
    fun save(drafts: List<CardDraft>) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            out.write(CustomDeck.encode(drafts).toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    companion object {
        const val FILE_NAME = "custom_cards.json"
    }
}
