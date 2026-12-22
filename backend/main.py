import json
import os
import re
import shutil
import subprocess
import tempfile
import time
import zipfile
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.responses import FileResponse
from starlette.background import BackgroundTask
from google import genai
from google.genai import types

app = FastAPI(title="ClipForge AI API", version="0.1.0")
MODEL = os.getenv("GEMINI_MODEL", "gemini-2.5-flash")
MAX_UPLOAD_MB = int(os.getenv("MAX_UPLOAD_MB", "500"))


@app.get("/health")
def health():
    return {"ok": True, "service": "ClipForge AI", "model": MODEL}


def run(cmd):
    result = subprocess.run(cmd, capture_output=True, text=True)
    if result.returncode != 0:
        raise RuntimeError(result.stderr[-2500:])
    return result.stdout


def seconds(value):
    if isinstance(value, (int, float)):
        return max(0.0, float(value))
    parts = str(value).strip().split(":")
    try:
        total = 0.0
        for part in parts:
            total = total * 60 + float(part)
        return max(0.0, total)
    except ValueError:
        return 0.0


def srt_time(value):
    ms = int(max(0, value) * 1000)
    h, ms = divmod(ms, 3600000)
    m, ms = divmod(ms, 60000)
    s, ms = divmod(ms, 1000)
    return f"{h:02}:{m:02}:{s:02},{ms:03}"


def safe_name(value):
    value = re.sub(r"[^a-zA-Z0-9_-]+", "_", str(value)).strip("_")
    return (value[:45] or "short")


def make_subtitles(captions, clip_start, clip_end, output_path):
    entries = []
    for item in captions or []:
        start = seconds(item.get("start", 0))
        end = seconds(item.get("end", start + 2))
        text = str(item.get("text", "")).strip()
        if not text:
            continue
        # Gemini timestamps are source-video timestamps.
        start = max(0, start - clip_start)
        end = min(clip_end - clip_start, end - clip_start)
        if end <= start:
            continue
        entries.append((start, end, text.replace("-->", "→")))
    entries.sort(key=lambda x: x[0])
    with open(output_path, "w", encoding="utf-8") as f:
        for i, (start, end, text) in enumerate(entries, 1):
            f.write(f"{i}\n{srt_time(start)} --> {srt_time(end)}\n{text}\n\n")


@app.post("/api/shorts")
async def create_shorts(video: UploadFile = File(...), count: int = 5, duration: int = 45):
    if not os.getenv("GEMINI_API_KEY"):
        raise HTTPException(503, "The server owner has not configured GEMINI_API_KEY.")
    if count < 1 or count > 10 or duration < 15 or duration > 60:
        raise HTTPException(400, "Choose 1–10 clips and a duration of 15–60 seconds.")
    suffix = Path(video.filename or "upload.mp4").suffix.lower()
    if suffix not in {".mp4", ".mov", ".mkv", ".webm", ".avi", ".m4v"}:
        suffix = ".mp4"

    temp = tempfile.mkdtemp(prefix="clipforge_")
    work = Path(temp)
    try:
        source = work / f"source{suffix}"
        size = 0
        with source.open("wb") as out:
            while chunk := await video.read(1024 * 1024):
                size += len(chunk)
                if size > MAX_UPLOAD_MB * 1024 * 1024:
                    raise HTTPException(413, f"Video is larger than {MAX_UPLOAD_MB} MB.")
                out.write(chunk)

        try:
            probe = json.loads(run([
                "ffprobe", "-v", "error", "-show_entries", "format=duration",
                "-of", "json", str(source)
            ]))
            video_length = float(probe["format"]["duration"])
            if video_length < 20:
                raise HTTPException(400, "Please upload a video at least 20 seconds long.")

            client = genai.Client(api_key=os.environ["GEMINI_API_KEY"])
            uploaded = client.files.upload(file=str(source))
            # Wait until Gemini has finished processing the uploaded video.
            remote = uploaded
            for _ in range(60):
                state = getattr(remote, "state", None)
                state_name = getattr(state, "name", str(state)).upper()
                if "ACTIVE" in state_name:
                    break
                if "FAILED" in state_name:
                    raise RuntimeError("Gemini could not process this video.")
                time.sleep(5)
                remote = client.files.get(name=uploaded.name)

            prompt = f"""
You are an expert YouTube Shorts editor. Analyse this complete video (duration {video_length:.1f} seconds).
Find up to {count} distinct, genuinely engaging moments suitable for standalone vertical Shorts.
Each clip should be between 15 and {duration} seconds, have a strong hook, and avoid dead air.
Prefer funny, surprising, useful, emotional or high-energy moments. Do not invent events or dialogue.
Return ONLY valid JSON, no markdown, in this exact shape:
{{
 "clips": [
  {{
   "start": 12.0,
   "end": 54.0,
   "title": "Short punchy title",
   "reason": "Why this moment works",
   "captions": [
    {{"start": 13.0, "end": 15.2, "text": "Exact spoken words or concise on-screen caption"}}
   ]
  }}
 ]
}}
All start/end and caption timestamps MUST be seconds from the beginning of the original video.
Captions must follow the actual audio/video, be readable short phrases, and be timed inside their clip.
Return fewer clips rather than weak or fabricated ones.
"""
            response = client.models.generate_content(
                model=MODEL,
                contents=[remote, prompt],
                config=types.GenerateContentConfig(response_mime_type="application/json", temperature=0.2),
            )
            raw = response.text or ""
            data = json.loads(raw)
            clips = data.get("clips", [])
            if not clips:
                raise RuntimeError("Gemini did not find suitable moments. Try another video.")

            output_dir = work / "shorts"
            output_dir.mkdir()
            made = []
            for index, clip in enumerate(clips[:count], 1):
                start = seconds(clip.get("start", 0))
                end = seconds(clip.get("end", 0))
                start = min(start, max(0, video_length - 1))
                end = min(end, video_length)
                if end - start < 10:
                    continue
                name = f"{index:02d}_{safe_name(clip.get('title', 'short'))}"
                srt = output_dir / f"{name}.srt"
                mp4 = output_dir / f"{name}.mp4"
                make_subtitles(clip.get("captions", []), start, end, srt)
                # Crop a landscape source to a centered 9:16 frame; scale to 1080x1920.
                vf = "scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920"
                if srt.exists() and srt.stat().st_size:
                    escaped = str(srt).replace("\\", "/").replace(":", "\\:")
                    vf += f",subtitles='{escaped}':force_style='FontName=Arial,FontSize=17,PrimaryColour=&H00FFFFFF,OutlineColour=&H00000000,BorderStyle=1,Outline=3,Shadow=1,Alignment=2,MarginV=150'"
                run([
                    "ffmpeg", "-y", "-ss", str(start), "-i", str(source),
                    "-t", str(end - start), "-vf", vf, "-c:v", "libx264",
                    "-preset", "veryfast", "-crf", "21", "-c:a", "aac",
                    "-b:a", "160k", "-movflags", "+faststart", str(mp4)
                ])
                made.append({"file": mp4, "title": clip.get("title", f"Short {index}"),
                             "reason": clip.get("reason", "")})

            if not made:
                raise RuntimeError("No usable clips were created. Try another video.")
            archive = work / "ClipForge_Shorts.zip"
            with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED) as z:
                for item in made:
                    z.write(item["file"], arcname=item["file"].name)
            return FileResponse(
                str(archive), media_type="application/zip",
                filename="ClipForge_Shorts.zip",
                background=BackgroundTask(shutil.rmtree, temp, ignore_errors=True)
            )
        except HTTPException:
            shutil.rmtree(temp, ignore_errors=True)
            raise
        except Exception as exc:
            shutil.rmtree(temp, ignore_errors=True)
            raise HTTPException(500, f"Shorts generation failed: {str(exc)[:500]}")
