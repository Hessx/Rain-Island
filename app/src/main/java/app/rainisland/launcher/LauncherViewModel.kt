package app.rainisland.launcher

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LauncherMessage {
    Pinned,
    Unpinned,
    DockFull,
    CouldNotOpen,
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val dockStore = DockStore(application)
    private var loadJob: Job? = null

    private val installed = MutableStateFlow<List<InstalledApp>>(emptyList())

    val loading = MutableStateFlow(true)
    val query = MutableStateFlow("")
    val dockKeys = MutableStateFlow(dockStore.read())
    val drawerOpen = MutableStateFlow(false)
    val focusSearch = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<LauncherMessage>(extraBufferCapacity = 1)
    val messages: SharedFlow<LauncherMessage> = _messages

    val apps: StateFlow<List<InstalledApp>> = installed

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (installed.value.isEmpty()) loading.value = true
            val loaded = withContext(Dispatchers.IO) {
                loadInstalledApps(getApplication())
            }
            installed.value = loaded
            val pruned = pruneDock(dockKeys.value, loaded.map { it.entry })
            if (pruned != dockKeys.value) {
                dockKeys.value = pruned
                dockStore.write(pruned)
            }
            loading.value = false
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun openDrawer(search: Boolean) {
        focusSearch.value = search
        drawerOpen.value = true
    }

    fun closeDrawer() {
        drawerOpen.value = false
        focusSearch.value = false
        query.value = ""
    }

    fun togglePin(entry: AppEntry) {
        when (val result = togglePin(dockKeys.value, entry.key)) {
            is PinResult.Updated -> {
                dockKeys.value = result.keys
                dockStore.write(result.keys)
                val message = if (entry.key in result.keys) {
                    LauncherMessage.Pinned
                } else {
                    LauncherMessage.Unpinned
                }
                _messages.tryEmit(message)
            }
            PinResult.Full -> _messages.tryEmit(LauncherMessage.DockFull)
        }
    }

    fun openApp(entry: AppEntry) {
        val context = getApplication<Application>()
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(entry.packageName, entry.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            _messages.tryEmit(LauncherMessage.CouldNotOpen)
        }
    }
}
