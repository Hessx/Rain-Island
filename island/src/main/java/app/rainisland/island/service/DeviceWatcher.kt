package app.rainisland.island.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import app.rainisland.island.EventKind
import app.rainisland.island.Extra
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState

/** Earbud battery and the phone's own charging, shown for a moment and then gone. */
internal class DeviceWatcher(private val ctx: Context) {
    private var nextId = 3_000_000L
    private var started = false
    private val lastLevel = HashMap<String, Int>()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BatteryChanged -> earbuds(intent)
                BluetoothDevice.ACTION_ACL_DISCONNECTED ->
                    IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        ?.let { lastLevel.remove(it.address) }
                Intent.ACTION_POWER_CONNECTED -> charging()
            }
        }
    }

    fun start() {
        val filter = IntentFilter(BatteryChanged).apply {
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(Intent.ACTION_POWER_CONNECTED)
        }
        // Exported, because Bluetooth messages come from another system app.
        ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        started = true
    }

    fun stop() {
        if (started) ctx.unregisterReceiver(receiver)
        started = false
    }

    @SuppressLint("MissingPermission") // Checked in the first line.
    private fun earbuds(intent: Intent) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        val level = intent.getIntExtra(BatteryLevel, -1)
        if (level !in 0..100) return
        // Show it when the earbuds connect, and once more when they get low.
        val before = lastLevel.put(device.address, level)
        if (before != null && !(before > 20 && level <= 20)) return
        show(device.name ?: "Bluetooth device", "Connected", level, "device:${device.address}")
    }

    private fun charging() {
        val level = ctx.getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (level in 0..100) show("This phone", "Charging", level, "device:phone")
    }

    private fun show(name: String, text: String, level: Int, key: String) = IslandState.show(
        IslandEvent(
            id = nextId++, kind = EventKind.Device,
            label = name.take(18), detail = "$level%", title = name, text = text,
            glyph = name.take(1).uppercase(), accent = 0xFF74ADFF, live = false, key = key,
            extra = Extra.Device(single = level),
        ),
    )

    private companion object {
        // Android sends these, but doesn't document them. Test after One UI updates.
        const val BatteryChanged = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val BatteryLevel = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
