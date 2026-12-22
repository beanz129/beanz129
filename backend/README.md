# ClipForge AI processing API

This service analyses an uploaded video with Gemini, selects highlight moments, cuts them with FFmpeg, converts them to 9:16, burns in captions, and returns a ZIP of MP4 Shorts.

## Deploy

1. Create a Gemini API key in Google AI Studio: https://aistudio.google.com/app/apikey
2. Deploy this repository on Render using the Blueprint option and select `backend/render.yaml`.
3. In Render, set the secret environment variable `GEMINI_API_KEY`. Never put this key in the Android app or commit it to GitHub.
4. Wait for the service to deploy. Test `https://YOUR-SERVICE.onrender.com/health`.

Render's free service may sleep when unused and has limited CPU/RAM. Large or long videos may exceed free-tier limits; use smaller MP4 files first. Gemini API usage may be billed or rate-limited depending on your Google account and model.

## API

`POST /api/shorts` as multipart form data:
- `video`: MP4/MOV/MKV/WEBM/AVI/M4V file
- `count`: 1–10 (default 5)
- `duration`: 15–60 seconds (default 45)

Returns `ClipForge_Shorts.zip`.

`GET /health` returns service status.

Only upload videos you own or have permission to edit. A YouTube URL is not downloaded by this service; upload the original video file.
