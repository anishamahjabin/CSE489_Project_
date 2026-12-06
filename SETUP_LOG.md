# Setup Log

What was installed and configured, in order.

1. **Machine check:** Windows 11, JDK 24 (builds Java 17 bytecode), Android SDK in
   `%LOCALAPPDATA%\Android\Sdk`, Node.js (for the Firebase CLI via `npx`), Git.
2. **Android project:** Gradle 9.9.3 wrapper (checksum-pinned), AGP 9.5.3 with built-in Kotlin 2.5.0,
   compile/target SDK 37, minSdk 26, ViewBinding, Material 3, version catalog in
   `gradle/libs.versions.toml`. `local.properties` points to the SDK (git-ignored).
3. **Firebase CLI:** run through `npx firebase-tools` (no global install). `firebase login` succeeded.
4. **Firebase project:** creating a cloud project failed because the Firebase console requires
   2-Step Verification on the Google account. Three empty Google Cloud projects were created by the
   failed attempts. They cost nothing (no billing) and can be deleted from the Google Cloud console.
5. **Local Emulator Suite instead:** `firebase.json` (Auth 9099, Firestore 8080, UI 4000),
   `.firebaserc` → `demo-campusconnect`, `firestore.rules`, `start-emulators.bat` (imports and exports
   `./emulator-data` so the data survives restarts).
6. **App wiring:** `FirebaseSetup` uses real Firebase when `app/google-services.json` exists.
   Otherwise, in debug builds, it uses the emulator at `10.0.2.2`, or at the host given by
   `-PemulatorHost=...`.
7. **Phone-only mode:** `-Pbackend=local` builds an APK that keeps all data on the phone (no PC needed).
8. **Verified:** build, 36 unit tests, app on the Android emulator, and 12 security-rule checks.

No billing was enabled. No paid products were used. No secrets are committed.
