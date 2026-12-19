# AYRI — Desktop Voice Assistant

AYRI is a standalone Windows desktop voice assistant built in Java 21 that connects to the **Google Gemini Live API** over WebSockets for real-time voice-to-voice interaction and local Windows system control.

## Features
- **Real-time voice conversation:** Streams 16 kHz microphone input and plays 24 kHz audio responses using the Windows Sound API.
- **Windows system control:** Supports voice-triggered tool calls such as opening local apps (`openApp`) and shutting down the assistant (`shutdownAyri`).
- **Standalone Windows executable:** Packaged with Maven Shade and `jpackage` into a runnable `AYRI.exe` with a custom icon (`ayri.ico`) and console window (`--win-console`).

## Tech Stack
- **Language:** Java 21
- **Build & Packaging:** Maven (Shade plugin), `jpackage`
- **API:** Google Gemini Live API (`models/gemini-live-1`) via WebSockets
- **Platform:** Windows 11

## Project Structure
```text
ayri-desktop/
├── pom.xml
├── ayri.ico
└── src/main/java/com/ayri/
    ├── AyriMain.java
    └── SystemTools.java
