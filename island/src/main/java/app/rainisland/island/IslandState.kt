package app.rainisland.island

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The last notification seen, kept only so onboarding can prove the listener works. */
data class SeenNotification(val app: String, val title: String)

data class IslandStatus(
    val listenerConnected: Boolean = false,
    val overlayConnected: Boolean = false,
    val lastSeen: SeenNotification? = null,
)

/**
 * Shared state between the two services and the app's screens.
 * Step 2 adds the island's shape and event queue here.
 */
object IslandState {
    private val _status = MutableStateFlow(IslandStatus())
    val status: StateFlow<IslandStatus> = _status.asStateFlow()

    fun setListenerConnected(on: Boolean) = _status.update { it.copy(listenerConnected = on) }
    fun setOverlayConnected(on: Boolean) = _status.update { it.copy(overlayConnected = on) }
    fun noteSeen(n: SeenNotification) = _status.update { it.copy(lastSeen = n) }
}
