package de.koenidv.spheres

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import de.koenidv.spheres.i18n.strings
import kotlinx.browser.document
import kotlinx.browser.window

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    document.documentElement?.setAttribute("lang", strings.code)
    ComposeViewport(document.body!!) {
        App()
    }
    window.requestAnimationFrame {
        document.getElementById("splash")?.remove()
    }
}
