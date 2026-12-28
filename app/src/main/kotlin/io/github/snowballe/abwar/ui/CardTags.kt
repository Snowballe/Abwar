package io.github.snowballe.abwar.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import io.github.snowballe.abwar.engine.PLAYER_TAG
import io.github.snowballe.abwar.engine.SIPS_TAG

private val tagPattern = Regex(Regex.escape(PLAYER_TAG) + "|" + Regex.escape(SIPS_TAG))

/** Position des marqueurs `%plr%` et `%gog%` dans [text]. */
internal fun findTags(text: String): List<IntRange> = tagPattern.findAll(text).map { it.range }.toList()

/** Libellés affichés à la place des marqueurs, sans toucher au texte stocké. */
internal class TagLabels(val player: String, val sips: String, val style: SpanStyle) {
    fun labelOf(tag: String): String = "\u2009" + (if (tag == PLAYER_TAG) player else sips) + "\u2009"

    /** [text] avec chaque marqueur remplacé par son libellé en puce, pour l'affichage hors du champ. */
    fun render(text: String): AnnotatedString = transform(text).first

    internal fun transform(text: String): Pair<AnnotatedString, List<Segment>> {
        val segments = mutableListOf<Segment>()
        var pos = 0
        val out = AnnotatedString.Builder()
        findTags(text).forEach { range ->
            out.append(text.substring(pos, range.first))
            val start = out.length
            out.withStyle(style) { append(labelOf(text.substring(range))) }
            segments += Segment(range.first, range.last + 1, start, out.length)
            pos = range.last + 1
        }
        out.append(text.substring(pos))
        return out.toAnnotatedString() to segments
    }

    /** Marqueur [originalStart, originalEnd) affiché en [shownStart, shownEnd). */
    internal data class Segment(val originalStart: Int, val originalEnd: Int, val shownStart: Int, val shownEnd: Int)
}

/**
 * Affiche les marqueurs en puces dans le champ. Le curseur ne peut pas se poser au milieu d'une puce :
 * il saute avant ou après le marqueur entier.
 */
internal class TagTransformation(private val labels: TagLabels) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val (shown, segments) = labels.transform(text.text)
        if (segments.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        return TransformedText(shown, TagOffsetMapping(segments, text.length, shown.length))
    }
}

private class TagOffsetMapping(
    private val segments: List<TagLabels.Segment>,
    private val originalLength: Int,
    private val shownLength: Int,
) : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int {
        var shift = 0
        for (s in segments) {
            if (offset <= s.originalStart) break
            if (offset < s.originalEnd) return s.shownEnd
            shift = s.shownEnd - s.originalEnd
        }
        return (offset + shift).coerceIn(0, shownLength)
    }

    override fun transformedToOriginal(offset: Int): Int {
        var shift = 0
        for (s in segments) {
            if (offset <= s.shownStart) break
            if (offset < s.shownEnd) return if (offset - s.shownStart < (s.shownEnd - s.shownStart) / 2) s.originalStart else s.originalEnd
            shift = s.originalEnd - s.shownEnd
        }
        return (offset + shift).coerceIn(0, originalLength)
    }
}

/**
 * Applique une saisie en traitant chaque marqueur comme un bloc : effacer un seul de ses caractères
 * efface le marqueur entier, pour ne jamais laisser un `%plr` à moitié.
 */
internal fun keepTagsWhole(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    val o = old.text
    val n = new.text
    if (o == n) return new
    var prefix = 0
    while (prefix < o.length && prefix < n.length && o[prefix] == n[prefix]) prefix++
    var suffix = 0
    while (suffix < o.length - prefix && suffix < n.length - prefix && o[o.length - 1 - suffix] == n[n.length - 1 - suffix]) suffix++
    var start = prefix
    var end = o.length - suffix
    if (start == end) return new
    findTags(o).forEach { tag ->
        if (tag.first < end && tag.last + 1 > start) {
            start = minOf(start, tag.first)
            end = maxOf(end, tag.last + 1)
        }
    }
    if (start == prefix && end == o.length - suffix) return new
    val inserted = n.substring(prefix, n.length - suffix)
    return TextFieldValue(o.substring(0, start) + inserted + o.substring(end), TextRange(start + inserted.length))
}

/** Insère [tag] à la place de la sélection, entouré d'espaces si un mot le touche. */
internal fun insertTag(value: TextFieldValue, tag: String): TextFieldValue {
    val before = value.text.substring(0, value.selection.min)
    val after = value.text.substring(value.selection.max)
    val lead = if (before.lastOrNull()?.isLetterOrDigit() == true) " " else ""
    val trail = if (after.isEmpty() || after.first().isLetterOrDigit()) " " else ""
    val insert = lead + tag + trail
    return TextFieldValue(before + insert + after, TextRange(before.length + insert.length))
}
