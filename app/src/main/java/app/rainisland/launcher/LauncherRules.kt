package app.rainisland.launcher

/** How many apps fit in the dock. Five matches a thumb-reachable bottom row. */
const val DOCK_CAPACITY = 5

/**
 * One app the person can open. [key] identifies a specific activity, because
 * one package can expose more than one icon.
 */
data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
) {
    val key: String = "$packageName/$activityName"
}

/** What happened when the person long-pressed an app. */
sealed class PinResult {
    data class Updated(val keys: List<String>) : PinResult()
    data object Full : PinResult()
}

fun filterByLabel(
    apps: List<AppEntry>,
    query: String,
): List<AppEntry> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return apps
    return apps.filter { it.label.contains(trimmed, ignoreCase = true) }
}

/** Hide Rain-island itself, then apply the search text. */
fun appsForDrawer(
    apps: List<AppEntry>,
    query: String,
    ownPackage: String,
): List<AppEntry> {
    return filterByLabel(
        apps.filter { it.packageName != ownPackage },
        query,
    )
}

fun togglePin(
    current: List<String>,
    key: String,
    capacity: Int = DOCK_CAPACITY,
): PinResult {
    if (key in current) return PinResult.Updated(current - key)
    if (current.size >= capacity) return PinResult.Full
    return PinResult.Updated(current + key)
}

/** Drop dock entries whose apps are no longer installed. Order stays the same. */
fun pruneDock(
    keys: List<String>,
    apps: List<AppEntry>,
): List<String> {
    val valid = apps.map { it.key }.toSet()
    return keys.filter { it in valid }
}

fun dockedApps(
    apps: List<AppEntry>,
    keys: List<String>,
): List<AppEntry> {
    val byKey = apps.associateBy { it.key }
    return keys.mapNotNull { byKey[it] }
}
