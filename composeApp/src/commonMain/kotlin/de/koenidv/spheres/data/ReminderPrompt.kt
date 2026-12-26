package de.koenidv.spheres.data

import de.koenidv.spheres.platform.PlatformNotifications
import de.koenidv.spheres.platform.PlatformStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Offers reminders once, after someone was added. The app waits until nothing else is open, so nobody is interrupted.
 * Per device, like the permission.
 */
object ReminderPrompt {
    private const val KEY_ASKED = "reminders_asked"

    private val _due = MutableStateFlow(false)
    val due: StateFlow<Boolean> = _due.asStateFlow()

    private val open
        get() = PlatformStorage.getString(KEY_ASKED) == null &&
            PlatformNotifications.isSupported() && !PlatformNotifications.isGranted()

    fun personAdded() {
        if (!_due.value && open) _due.value = true
    }

    fun show() {
        // Reminders may have been switched on in the settings in the meantime
        val ask = _due.value && open && SpheresStore.state.value.people.isNotEmpty()
        _due.value = false
        if (!ask) return
        PlatformStorage.putString(KEY_ASKED, "1")
        SpheresStore.openSheet(SheetState.Reminders)
    }
}
