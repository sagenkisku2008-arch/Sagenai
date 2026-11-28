# SAGEN AI VIDEO

**SAGEN AI VIDEO** is a complete Android AI Video Generator application built with **Kotlin, Jetpack Compose, Material 3, Room, DataStore, and Retrofit**, paired with a modular **FastAPI Python backend** powered by **open-source AI video diffusion models** and **FFmpeg** multi-clip stitching (up to 60 seconds).

> **Honest Generation Policy:** This project does **not** use paid AI APIs and does **not** fake video generation. If the FastAPI backend is offline or no open-source model is loaded, the Android app clearly displays the backend status and exact error diagnostics.

---

## Features

- **Text to Video** (`POST /generate`) — Generate videos directly from detailed text prompts.
- **Image to Video** (`POST /generate-image`) — Pick a photo using the zero-permission Android Photo Picker and animate it.
- **7 AI Video Styles:** Realistic, Cinematic, Anime, 3D Cartoon, Fantasy, Nature, Documentary.
- **5 Video Durations:** `5s`, `10s`, `15s`, `30s`, and `60s` (multi-clip generation merged seamlessly with FFmpeg).
- **3 Video Resolutions:** `480p`, `720p`, and `1080p` (dynamically reflects backend capabilities from `/health`).
- **My Creations & Cinema Player:** Play locally cached or streamed MP4s, download directly to your phone gallery (`Movies/SagenAIVideo`), and share via Android Share Sheet.
- **Generation History:** Full local Room log of queued, active, completed, and failed jobs with one-tap **Retry** and **Reuse Prompt**.
- **Prompt Suggestions & Studio Settings:** Curated prompts across all 7 styles, editable FastAPI backend URL, live `/health` engine diagnostics, and default render preferences.

---

## Project Structure

```text
.
├── app/                                       # Android Application (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/
│       │   ├── MainActivity.kt
│       │   ├── data/
│       │   │   ├── local/                     # Room DB, DAO, DataStore Settings, LocalVideoStorageManager
│       │   │   ├── model/                     # Domain enums, Moshi DTOs, Room Entity
│       │   │   ├── remote/                    # Retrofit SagenApiService, DynamicBackendClient
│       │   │   └── repository/                # VideoGenerationRepository
│       │   └── ui/
│       │       ├── components/                # StudioComponents (Header, Status Banner, Pipeline & Video Cards)
│       │       ├── navigation/                # SagenAppShell (NavigationBar / NavigationRail + NavHost)
│       │       ├── screens/                   # StudioScreen, CreationsScreen, HistoryScreen, VideoPlayerScreen, SettingsScreen
│       │       ├── theme/                     # Dark obsidian/navy + neon purple & electric blue M3 theme
│       │       └── viewmodel/                 # StudioViewModel
│       └── res/                               # Custom fonts, adaptive launcher icon, hero art, FileProvider & network XML
├── backend/                                   # FastAPI Python Backend
│   ├── .env.example
│   ├── requirements.txt
│   └── app/
│       ├── config.py
│       ├── main.py                            # /health, /generate, /generate-image, /status/{job_id}, /video/{job_id}
│       ├── engines/
│       │   ├── base.py                        # Modular BaseVideoEngine interface & style prompt builders
│       │   ├── diffusers_engine.py            # Wan2.1, CogVideoX, LTX-Video, ZeroScope/SVD adapters
│       │   └── registry.py                    # Extensible open-source engine registry
│       ├── models/schemas.py                  # Pydantic v2 request/response schemas
│       └── services/
│           ├── ffmpeg_service.py              # FFmpeg normalization, last-frame extraction & multi-clip merge
│           └── job_manager.py                 # Async job queue, GPU lock, progress tracking & JSON persistence
└── README.md
```

---

## Hardware Requirements (Backend AI Server)

Video diffusion models are compute-intensive and require a dedicated GPU on the machine running the FastAPI backend:

| Tier | Open-Source Model | License | GPU VRAM | System RAM | Disk Space |
| --- | --- | --- | --- | --- | --- |
| **Minimum** | `cerspense/zeroscope_v2_576w` (`zeroscope`) | Open weights | 8 GB NVIDIA CUDA (with CPU offload) | 16 GB | 25 GB free |
| **Recommended** | `Wan-AI/Wan2.1-T2V-1.3B-Diffusers` (`wan21`) | Apache 2.0 | 12–16 GB NVIDIA CUDA (RTX 3060/4070+) | 32 GB | 40 GB free |
| **High Quality / I2V** | `Lightricks/LTX-Video` (`ltx`) or `THUDM/CogVideoX-2b` (`cogvideox`) | OpenRAIL / Apache 2.0 | 16–24 GB NVIDIA CUDA (RTX 3090/4090/A10G) | 32–64 GB | 60 GB free |

- **FFmpeg** must be installed on the backend host machine (`ffmpeg` available on `PATH`).
- CPU-only inference is supported only for debugging and is extremely slow (several minutes per frame).

---

## 1. Install & Configure the Open-Source AI Model Backend

### Step 1: Install FFmpeg

- **Ubuntu / Debian:** `sudo apt update && sudo apt install -y ffmpeg`
- **macOS (Homebrew):** `brew install ffmpeg`
- **Windows:** `winget install Gyan.FFmpeg` (then restart your terminal)

Verify installation:
```bash
ffmpeg -version
```

### Step 2: Create Python Virtual Environment & Install Dependencies

Requires **Python 3.10 or 3.11**.

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate          # On Windows: .venv\Scripts\activate

# Install PyTorch with CUDA 12.4 support first (for NVIDIA GPUs):
pip install torch torchvision --index-url https://download.pytorch.org/whl/cu124

# Install FastAPI, Diffusers, Transformers, and video dependencies:
pip install -r requirements.txt
```

### Step 3: Configure Your Open-Source Model

Copy the environment template and choose a model adapter:

```bash
cp .env.example .env
```

Edit `backend/.env` and set `MODEL_BACKEND` to one of the supported open-source adapters:

- `MODEL_BACKEND=wan21` — Uses `Wan-AI/Wan2.1-T2V-1.3B-Diffusers` (Apache 2.0).
- `MODEL_BACKEND=cogvideox` — Uses `THUDM/CogVideoX-2b` (Apache 2.0). Optionally set `I2V_MODEL_ID=THUDM/CogVideoX-5b-I2V` for Image-to-Video.
- `MODEL_BACKEND=ltx` — Uses `Lightricks/LTX-Video` for both Text-to-Video and Image-to-Video.
- `MODEL_BACKEND=zeroscope` — Uses `cerspense/zeroscope_v2_576w` (and optionally `I2V_MODEL_ID=stabilityai/stable-video-diffusion-img2vid-xt`).
- `MODEL_BACKEND=none` — Starts FastAPI without loading weights so you can test the Android connection and health diagnostics (`model_connected: false`).

Weights are automatically downloaded from Hugging Face on first startup and cached locally.

### Step 4: Start the FastAPI Backend

```bash
cd backend
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

Verify health in your browser or terminal:
```bash
curl http://localhost:8000/health
```

Interactive OpenAPI documentation is available at `http://localhost:8000/docs`.

---

## 2. Run the Android App in Android Studio

1. Open the root project folder in **Android Studio** (Ladybug / Meerkat or newer with JDK 17+).
2. Allow Gradle to sync dependencies automatically.
3. Click **Run** to launch **Sagen AI Video** on an Android Emulator or physical Android device (API 24+).
4. Open the **Settings** tab in the app to configure your FastAPI **Backend Base URL**:
   - **Android Emulator:** `http://10.0.2.2:8000` (default pre-filled preset).
   - **Physical Phone over Wi-Fi:** `http://<YOUR_PC_LAN_IP>:8000` (ensure port 8000 is allowed through your firewall).
   - **Physical Phone over USB:** Run `adb reverse tcp:8000 tcp:8000` and select the `http://127.0.0.1:8000` preset.
5. Tap **Save & Check Health** — once the status badge turns green (**Ready**), return to the **Studio** tab to generate videos.

---

## Backend API Endpoints

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/health` | Returns backend status, `model_connected`, `active_model`, `supports_image_to_video`, `supported_resolutions`, `ffmpeg_available`, and `device`. |
| `POST` | `/generate` | Starts an async Text-to-Video job (`prompt`, `style`, `duration_seconds`, `resolution`, optional `seed`). Returns `job_id`. |
| `POST` | `/generate-image` | Starts an async Image-to-Video job (`multipart/form-data` image upload + prompt/style/duration/resolution). Returns `job_id`. |
| `GET` | `/status/{job_id}` | Returns real-time job `status`, `progress` (0–100), `current_step`, `clips_completed`, `total_clips`, `video_url`, and `error_message`. |
| `GET` | `/video/{job_id}` | Streams or downloads the final FFmpeg-merged `video/mp4` file. |
