package de.koenidv.spheres.i18n

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a language leaves out would quietly be in English. Only on the JVM, as it takes reflection. */
class CompletenessTest {
    private fun texts(type: Class<*>) = type.declaredMethods
        .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
        .map { it.name + it.parameterTypes.joinToString(prefix = "(", postfix = ")") { p -> p.simpleName } }
        .toSet()

    @Test
    fun everyLanguageSaysEverything() {
        for (language in LANGUAGES.drop(1)) {
            assertEquals(emptySet(), texts(Strings::class.java) - texts(language::class.java), "Missing in ${language.code}")
        }
    }
}
