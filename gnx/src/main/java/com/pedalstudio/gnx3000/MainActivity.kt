package com.pedalstudio.gnx3000

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiReceiver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var midiManager: MidiManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private val devices = mutableStateListOf<MidiDeviceInfo>()
    private val status = mutableStateOf("Connect the GNX3000 to your phone using a USB data cable and OTG adapter.")
    private val receivedBytes = mutableStateOf(0)
    private var opened: MidiDevice? = null
    private var receivePort: android.media.midi.MidiOutputPort? = null
    private var sendPort: android.media.midi.MidiInputPort? = null

    private val callback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(info: MidiDeviceInfo) = refresh()
        override fun onDeviceRemoved(info: MidiDeviceInfo) {
            if (opened?.info?.id == info.id) closeDevice()
            refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        midiManager = getSystemService(Context.MIDI_SERVICE) as? MidiManager
        midiManager?.registerDeviceCallback(callback, handler)
        refresh()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("GNX3000 EDITOR", style = MaterialTheme.typography.headlineMedium)
                        Text("Standalone USB-MIDI companion app")
                        Text(status.value)
                        Text("Received MIDI data: ${receivedBytes.value} bytes")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { refresh() }) { Text("Refresh") }
                            Button(onClick = { closeDevice(); status.value = "Disconnected." }) { Text("Disconnect") }
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(devices, key = { it.id }) { info ->
                                val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI device ${info.id}"
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(name, style = MaterialTheme.typography.titleMedium)
                                        Text("Input ports: ${info.inputPortCount} • Output ports: ${info.outputPortCount}")
                                        Button(onClick = { connect(info) }) { Text("Connect") }
                                    }
                                }
                            }
                        }
                        Text(
                            "Connection and incoming MIDI monitoring are the first milestone. Preset decoding, editable controls, safe preset backup/export and sending edited SysEx are not implemented yet. Do not send unverified data to the pedal.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun refresh() {
        devices.clear()
        devices.addAll(midiManager?.devices?.toList().orEmpty())
        if (devices.isEmpty()) status.value = "No MIDI device detected. Check OTG, cable and pedal power, then tap Refresh."
        else status.value = "Found ${devices.size} MIDI device(s). Select the GNX3000 device."
    }

    private fun connect(info: MidiDeviceInfo) {
        closeDevice()
        status.value = "Opening MIDI device…"
        midiManager?.openDevice(info, { device ->
            handler.post {
                if (device == null) {
                    status.value = "Could not open device. Check the cable and try again."
                    return@post
                }
                opened = device
                try {
                    if (info.outputPortCount > 0) {
                        receivePort = device.openOutputPort(0)
                        receivePort?.connect(object : MidiReceiver() {
                            override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                                handler.post { receivedBytes.value += count }
                            }
                        })
                    }
                    if (info.inputPortCount > 0) sendPort = device.openInputPort(0)
                    status.value = "Connected to ${info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI device"}. Incoming MIDI monitor is ready."
                } catch (e: Exception) {
                    closeDevice()
                    status.value = "MIDI port error: ${e.message ?: "unknown error"}"
                }
            }
        }, handler)
    }

    private fun closeDevice() {
        try { receivePort?.disconnect() } catch (_: Exception) {}
        try { receivePort?.close() } catch (_: Exception) {}
        try { sendPort?.close() } catch (_: Exception) {}
        try { opened?.close() } catch (_: Exception) {}
        receivePort = null
        sendPort = null
        opened = null
    }

    override fun onDestroy() {
        closeDevice()
        midiManager?.unregisterDeviceCallback(callback)
        super.onDestroy()
    }
}