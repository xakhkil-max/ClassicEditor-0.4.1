# Classic Editor v0.3

An original, offline-first Android video-editor prototype inspired by familiar multi-track mobile editing workflows. It does not include KineMaster proprietary code, branding, or protected assets.

## Implemented
- Import a local video with Android's document picker.
- Preview/playback with AndroidX Media3 ExoPlayer.
- Set a trim start/end range.
- Export the selected range as MP4 with AndroidX Media3 Transformer.
- Save exported MP4 files to `Movies/ClassicEditor`.
- Select an audio file (selection only; mixing is not implemented).
- Add split markers at the playhead (markers only; physical cutting/rearranging is not implemented).

## Offline and permissions
The manifest does not request the `INTERNET` permission. Basic import, preview, trim, and export are local operations. Online assets, cloud sync, and downloaded effects are not included.

## Build
Use the included GitHub Actions workflow from a private repository, or open the project in Android Studio and build `assembleDebug`. Minimum Android: 8.0 (API 26). Package: `com.classiceditor.app`.

## Status
This source has not been compiled or tested on a physical Android device in this environment. A successful cloud build and device test are required before relying on the APK.
