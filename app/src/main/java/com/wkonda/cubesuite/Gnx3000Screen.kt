package com.wkonda.cubesuite

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun Gnx3000Screen(onBack: () -> Unit) {
    val context = LocalContext.current
    val midiManager = remember {
        context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
    }
    val devices = remember { mutableStateListOf<MidiDeviceInfo>() }
    val status = remember { mutableStateOf("Looking for USB-MIDI devices…") }
    val openedDevice = remember { mutableStateOf<MidiDevice?>(null) }
    val handler = remember { Handler(Looper.getMainLooper()) }

    fun refresh() {
        devices.clear()
        val found = midiManager?.devices?.toList().orEmpty()
        devices.addAll(found)
        status.value = if (found.isEmpty()) {
            "No MIDI device detected. Connect the GNX3000 to your Android phone using a USB data cable and OTG adapter, then tap Refresh."
        } else {
            "Found ${found.size} MIDI device(s). Select a device to open its MIDI connection."
        }
    }

    DisposableEffect(midiManager) {
        var listener: MidiManager.DeviceCallback? = null
        if (midiManager == null) {
            status.value = "Android MIDI service is not available on this phone."
        } else {
            listener = object : MidiManager.DeviceCallback() {
                override fun onDeviceAdded(info: MidiDeviceInfo) { refresh() }
                override fun onDeviceRemoved(info: MidiDeviceInfo) {
                    if (openedDevice.value?.info?.id == info.id) {
                        openedDevice.value?.close()
                        openedDevice.value = null
                    }
                    refresh()
                }
            }
            midiManager.registerDeviceCallback(listener, handler)
            refresh()
        }
        onDispose {
            if (midiManager != null && listener != null) {
                midiManager.unregisterDeviceCallback(listener!!)
            }
            openedDevice.value?.close()
            openedDevice.value = null
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("DigiTech GNX3000", style = MaterialTheme.typography.headlineMedium)
        Text("USB-MIDI connection")
        Text(status.value, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { refresh() }) { Text("Refresh") }
            Button(onClick = onBack) { Text("Back") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(devices, key = { it.id }) { info ->
                val props = info.properties
                val name = props.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI device ${info.id}"
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(name, style = MaterialTheme.typography.titleMedium)
                        Text("Input ports: ${info.inputPortCount}  •  Output ports: ${info.outputPortCount}")
                        Text("Type: ${info.type}")
                        Button(onClick = {
                            openedDevice.value?.close()
                            openedDevice.value = null
                            status.value = "Opening $name…"
                            midiManager?.openDevice(info, { device ->
                                handler.post {
                                    openedDevice.value = device
                                    status.value = if (device == null) {
                                        "Could not open $name. Check the USB connection and try again."
                                    } else {
                                        "$name opened. MIDI ports are available; preset transfer and editing are still being developed."
                                    }
                                }
                            }, handler)
                        }) { Text(if (openedDevice.value?.info?.id == info.id) "Connected" else "Open MIDI device") }
                    }
                }
            }
        }
        Text(
            "Note: device detection is the first connection step. Reading, editing, and saving GNX3000 presets are not available yet.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
