package de.koenidv.spheres.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.koenidv.spheres.platform.systemLanguages

/** The languages there are. The first one is for everyone who speaks none of them. */
val LANGUAGES: List<Strings> = listOf(Strings(), German())

private var current: Strings by mutableStateOf(languageFor(systemLanguages()))

/** Everything the app says, in the user's language. Compose notices when it changes. */
val strings: Strings get() = current

/** The first of the [preferred] languages the app speaks. They look like "de-AT". */
fun languageFor(preferred: List<String>): Strings =
    preferred.firstNotNullOfOrNull { tag ->
        LANGUAGES.firstOrNull { it.code == tag.substringBefore('-').substringBefore('_').lowercase() }
    } ?: LANGUAGES.first()

fun useLanguage(language: Strings) {
    current = language
}

/** Looks up the system's language again. True if it's another one now. */
fun refreshLanguage(): Boolean {
    val now = languageFor(systemLanguages())
    if (now === current) return false
    current = now
    return true
}

/**
 * [text] in the current language, if it's what one of the [phrases] says in any of them. The app's own names for
 * things are saved along with what the user made of them, maybe on a device in another language.
 */
fun inCurrentLanguage(text: String, phrases: List<Strings.() -> String>): String {
    val clean = text.trim()
    val phrase = phrases.firstOrNull { say -> LANGUAGES.any { it.say().equals(clean, ignoreCase = true) } } ?: return text
    return strings.phrase()
}
