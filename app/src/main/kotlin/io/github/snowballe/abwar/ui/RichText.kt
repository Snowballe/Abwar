package io.github.snowballe.abwar.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle

/** Texte de carte : les passages entre `**` sont soulignés et en gras, les `**` disparaissent. */
fun cardText(text: String): AnnotatedString = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) {
            withStyle(SpanStyle(fontWeight = FontWeight.Black, textDecoration = TextDecoration.Underline)) { append(part) }
        } else {
            append(part)
        }
    }
}
