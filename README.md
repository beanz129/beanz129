# ClipForge AI Android

Native Android test app project. The current build is a UI/video-picker prototype; automatic Shorts generation is not connected yet.

## Build
GitHub Actions builds a debug APK on pushes to main and on manual workflow dispatch. Download the `ClipForgeAI-debug-apk` artifact from the Actions run.

## Current capabilities
- Black/red Android interface
- Android video file picker
- YouTube URL reference field (does not download videos)
- Generate button explains that processing is not connected

A cloud video-processing service still needs to be implemented and deployed before the app can generate Shorts.