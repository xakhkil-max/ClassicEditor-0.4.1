# Classic Editor v0.4 source package

## Included in this build
- Import a video using Android's document picker
- Preview video with Media3 ExoPlayer
- Set trim start/end and export the trimmed clip to Movies/ClassicEditor
- Add a text overlay to the **preview** (not burned into exported video)
- Change preview playback speed (0.5x, 1x, 1.5x, 2x)
- Add split-position markers (markers only; this is not destructive clip splitting)

## Important limitations
- Audio picker selects an audio file but does not mix it into the exported video.
- Text overlay is preview-only and is not included in the exported MP4.
- Playback speed affects preview only; exported video retains source speed.
- No multi-clip timeline, transitions, keyframes, chroma key, stickers, or color grading yet.
- Offline operation depends on Android's media access and the device's supported codecs. No account or cloud service is required by this starter project.

## Build
Open the `ClassicEditor_v0_3` folder in Android Studio and build the `app` debug APK, or use the included GitHub Actions workflow. The source package has not been compiled or device-tested in this environment. Do not treat it as a verified installable APK.
