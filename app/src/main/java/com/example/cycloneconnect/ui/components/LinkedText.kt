package com.example.cycloneconnect.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.example.cycloneconnect.navigation.AppRoutes

private fun setting(key: String) = "settings_detail/$key?openDeleteAccount=false"

private val links = mapOf(
    "sinchanabm.cd24@bmsce.ac.in" to "mailto:sinchanabm.cd24@bmsce.ac.in",
    "github.com/sinchanabm-ux/cycloneconnect/issues" to "https://github.com/sinchanabm-ux/cycloneconnect/issues",
    "Settings → Location & Safety" to setting("location_safety"),
    "Settings → Account Security" to setting("account_security"),
    "Settings → Accessibility" to setting("accessibility"),
    "Settings → Offline & Connectivity" to setting("offline_connectivity"),
    "My Profile" to AppRoutes.PROFILE,
    "Privacy Policy" to AppRoutes.PRIVACY,
    "Open SOS" to AppRoutes.SOS,
    "In Contacts" to AppRoutes.CONTACTS
)

@Composable
fun LinkedText(text: String, style: TextStyle, color: Color, onNavigate: (String) -> Unit) {
    val uriHandler = LocalUriHandler.current
    val linkStyles = TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    )
    val annotated = buildAnnotatedString {
        var start = 0
        while (start < text.length) {
            val next = links.keys
                .map { it to text.indexOf(it, start) }
                .filter { it.second >= 0 }
                .minByOrNull { it.second } ?: break
            val (phrase, at) = next
            val target = links.getValue(phrase)
            append(text.substring(start, at))
            withLink(LinkAnnotation.Clickable(target, linkStyles) {
                if (target.startsWith("mailto:") || target.startsWith("https:")) {
                    runCatching { uriHandler.openUri(target) }
                } else {
                    onNavigate(target)
                }
            }) { append(phrase) }
            start = at + phrase.length
        }
        append(text.substring(start))
    }
    Text(text = annotated, style = style, color = color)
}
