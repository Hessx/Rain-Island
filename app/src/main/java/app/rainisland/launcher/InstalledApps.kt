package app.rainisland.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Locale

/** An installed app plus the icon bitmap we drew for the grid. */
data class InstalledApp(
    val entry: AppEntry,
    val icon: ImageBitmap,
)

fun loadInstalledApps(context: Context): List<InstalledApp> {
    val packageManager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = packageManager.queryIntentActivities(
        intent,
        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
    )
    return resolved
        .map { info ->
            val label = info.loadLabel(packageManager).toString()
            val entry = AppEntry(
                label = label,
                packageName = info.activityInfo.packageName,
                activityName = info.activityInfo.name,
            )
            val icon = loadIcon(packageManager, info, label)
            InstalledApp(entry, icon)
        }
        .sortedBy { it.entry.label.lowercase(Locale.getDefault()) }
}

private fun loadIcon(
    packageManager: PackageManager,
    info: android.content.pm.ResolveInfo,
    label: String,
): ImageBitmap {
    return try {
        val drawable = info.loadIcon(packageManager)
        val size = ICON_SIZE_PX
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    } catch (_: Throwable) {
        letterTile(label)
    }
}

/** Used when an app has no drawable we can paint. The letter is ours, not a borrowed icon. */
fun letterTile(label: String): ImageBitmap {
    val size = ICON_SIZE_PX
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TILE_COLOR }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
    paint.color = LETTER_COLOR
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = size * 0.42f
    val letter = label.trim().take(1).uppercase(Locale.getDefault()).ifEmpty { "?" }
    val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
    canvas.drawText(letter, size / 2f, y, paint)
    return bitmap.asImageBitmap()
}

private const val ICON_SIZE_PX = 192
private const val TILE_COLOR = 0xFF1F3A40.toInt()
private const val LETTER_COLOR = 0xFFF3F6F5.toInt()
