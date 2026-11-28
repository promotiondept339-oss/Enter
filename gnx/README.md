# GNX3000 Editor

A separate Android app module and APK for DigiTech GNX3000.

Current milestone:
- Android MIDI device discovery
- Open/close MIDI connection
- Count incoming MIDI bytes for connection diagnostics

Not yet implemented:
- GNX3000 SysEx format decoding and validation
- Preset editor controls
- Backup file export/import
- Writing edited presets back to the pedal

The GNX3000 manual documents USB MIDI SysEx bulk dumps. The app must identify and validate the actual device protocol before writing any data. Never send guessed SysEx messages to the hardware.