# Vector X 2.0

Persian Android companion prototype for Android 8.0+.

- Animated on-device face.
- User-started movable floating face bubble.
- Optional Android speech input and text-to-speech.
- Optional OpenAI-compatible chat endpoint; API key stored in app preferences.
- Private face-presence detection using CameraX + ML Kit. Frames are processed in memory on-device; no image upload, capture, or image-file storage is implemented.

**Scope:** Face detection reports face presence/count. It does not identify a person's identity or recognize a saved familiar person.

Build with `gradle assembleDebug`. APK: `app/build/outputs/apk/debug/app-debug.apk`.
