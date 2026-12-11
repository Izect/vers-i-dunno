# BuildARecord

**BuildARecord** is a Kotlin Multiplatform (Android & iOS) material measurement and voice-recording application built with Compose Multiplatform.

## Features
- **Material & Dimension Recording:** Capture structured material records (`Material`, `Length`, `Width`, `Height`, `Thickness`, and calculated `Volume`) via voice dictation or manual entry.
- **Live Voice Dictation:** Speak material measurements naturally (e.g., `"Wood length 12 width 5 height 2 thickness 0.5"` or `"Oak 10 by 5 by 2"`) to populate fields in real time and save records automatically on stop.
- **Bluetooth & Earbud Controls:** Supports connected Bluetooth microphones and headset/earbud media button triggers to toggle recording.
- **Deep Link & Shortcut Launch:** Supports `buildarecord://record` and the launcher **Start recording** shortcut to open straight into a new recording session.
- **Offline Storage & Export:** Saves records locally via SQLDelight and supports exporting notes.
