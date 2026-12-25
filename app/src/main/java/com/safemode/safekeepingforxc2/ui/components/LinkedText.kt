package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.linkSpans

/**
 * Text in which the names of [links] are underlined and open their entry.
 *
 * A line with a single link opens it wherever it is tapped, since one word is a small target. A line
 * with several, or one inside a row with a tap of its own ([wholeLine] false), opens only what is
 * under the finger.
 */
@Composable
fun LinkedText(
    text: String,
    links: List<EntryLink>,
    onOpenLink: ((EntryLink) -> Unit)?,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    wholeLine: Boolean = true
) {
    val spans = remember(text, links) { text.linkSpans(links) }
    if (spans.isEmpty() || onOpenLink == null) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }
    val linkStyle = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    val single = spans.singleOrNull()?.link?.takeIf { wholeLine }
    val annotated = buildAnnotatedString {
        append(text)
        spans.forEach { span ->
            if (single != null) {
                addStyle(linkStyle, span.start, span.end)
            } else {
                addLink(
                    LinkAnnotation.Clickable(span.link.itemId, TextLinkStyles(linkStyle)) { onOpenLink(span.link) },
                    span.start,
                    span.end
                )
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        color = color,
        modifier = if (single == null) {
            modifier
        } else {
            modifier
                .clickable(onClickLabel = "Show ${single.name}") { onOpenLink(single) }
                .padding(vertical = 4.dp)
        }
    )
}
