package com.wkonda.cubesuite

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wkonda.cubesuite.mvave.CubeBaby
import com.wkonda.cubesuite.mvave.Preset
import com.wkonda.cubesuite.mvave.Setting
import com.wkonda.cubesuite.mvave.Settings
import com.wkonda.cubesuite.ui.MainContent
import com.wkonda.cubesuite.ui.theme.CubeSuiteTheme
import com.wkonda.cubesuite.usb.UsbConnectionHandler
import com.wkonda.cubesuite.usb.UsbReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val cube by lazy { CubeBaby(UsbConnectionHandler(getSystemService(USB_SERVICE) as UsbManager)) }
    private val actions = MutableSharedFlow<Pair<Setting, Byte>>(extraBufferCapacity = 1)
    private val receiver by lazy {
        UsbReceiver(cube, lifecycleScope) {
            allSettings = it
            isSuccess = null
        }
    }
    private var allSettings by mutableStateOf<Map<Preset, Settings>?>(null)
    private var activePreset by mutableStateOf(Preset.A)
    private var isSuccess by mutableStateOf<Boolean?>(null)
    private var selectedDevice by mutableStateOf<String?>(null)

    private val launcher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
            if (result) receiver.start(this) else finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            receiver.start(this)
            lifecycleScope.launch(Dispatchers.IO) {
                @OptIn(FlowPreview::class) actions.debounce(250)
                    .collect { cube.send(activePreset, it.first, it.second) }
            }
        } else {
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }

        setContent {
            DisposableEffect(Unit) {
                receiver.register(this@MainActivity)
                onDispose { receiver.unregister(this@MainActivity) }
            }

            CubeSuiteTheme {
                when (selectedDevice) {
                    null -> DeviceChooser(
                        onCubeBaby = { selectedDevice = "cube" },
                        onGnx3000 = { selectedDevice = "gnx" }
                    )
                    "cube" -> MainContent(allSettings, activePreset, isSuccess, { activePreset = it }, {
                        isSuccess = null
                        lifecycleScope.launch(Dispatchers.IO) {
                            val ok = cube.save(allSettings!!)
                            withContext(Dispatchers.Main) { isSuccess = ok }
                        }
                    }) { type, value ->
                        actions.tryEmit(type to value)
                        allSettings = allSettings?.plus(
                            activePreset to allSettings!![activePreset]!!.update(
                                type, value
                            )
                        )
                    }
                    else -> Gnx3000Screen(onBack = { selectedDevice = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) receiver.start(this)
    }
}


@androidx.compose.runtime.Composable
private fun DeviceChooser(onCubeBaby: () -> Unit, onGnx3000: () -> Unit) {
    androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PEDAL STUDIO", style = MaterialTheme.typography.headlineLarge)
            Text("Choose your guitar processor", modifier = Modifier.padding(top = 12.dp, bottom = 28.dp))
            Button(onClick = onCubeBaby, modifier = Modifier.fillMaxSize(fraction = 0.16f)) {
                Text("M-VAVE / CUVAVE Cube Baby")
            }
            Button(onClick = onGnx3000, modifier = Modifier.padding(top = 12.dp)) {
                Text("DigiTech GNX3000")
            }
            Text(
                "One app for both devices. Connect the selected pedal by USB.",
                modifier = Modifier.padding(top = 24.dp)
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun Gnx3000Status(onBack: () -> Unit) {
    androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("DigiTech GNX3000", style = MaterialTheme.typography.headlineMedium)
            Text(
                "GNX3000 support is being added. USB-MIDI connection, preset reading, editing and saving are not implemented yet.",
                modifier = Modifier.padding(vertical = 20.dp)
            )
            Button(onClick = onBack) { Text("Back to device selection") }
        }
    }
}
