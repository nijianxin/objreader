# OBJ Studio

A lightweight Android app for viewing Wavefront `.obj` models. Open an OBJ file
from your device, drag with one finger to orbit through 360 degrees, pinch to
zoom, or reset the view. A faceted crystal model is included to try immediately.

## Build

Open this project in Android Studio, or build from the repository root with
Gradle 8.7 and Android SDK 34:

```sh
gradle assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions
also builds the app on pushes to `main`/`master` and manual workflow dispatch,
stores the APK as an artifact, and uploads it to the configured delivery server.
