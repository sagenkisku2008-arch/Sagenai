import logging
import re
import uuid
from contextlib import asynccontextmanager
from pathlib import Path
from typing import Optional

from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse

from app.config import settings
from app.engines.base import BaseVideoEngine, ModelNotConnectedError
from app.engines.registry import engine_registry
from app.models.schemas import (
    ALLOWED_DURATIONS,
    GenerateJobResponse,
    GenerateTextRequest,
    HealthResponse,
    JobStatusResponse,
    VideoResolution,
    VideoStyle,
)
from app.services.ffmpeg_service import FFmpegError, FFmpegService
from app.services.job_manager import JobManager

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("sagen.api")

JOB_ID_PATTERN = re.compile(r"^[a-fA-F0-9_-]{8,64}$")
ALLOWED_IMAGE_CONTENT_TYPES = {"image/jpeg", "image/png", "image/webp"}

engine: BaseVideoEngine
ffmpeg_service: FFmpegService
job_manager: JobManager


@asynccontextmanager
async def lifespan(_: FastAPI):
    global engine, ffmpeg_service, job_manager
    ffmpeg_service = FFmpegService(settings.ffmpeg_bin)
    engine = engine_registry.create(settings)
    job_manager = JobManager(settings=settings, engine=engine, ffmpeg=ffmpeg_service)
    logger.info(
        "SAGEN AI VIDEO backend started | model_connected=%s | active_model=%s | ffmpeg=%s",
        engine.is_loaded,
        engine.engine_name,
        ffmpeg_service.is_available(),
    )
    yield


app = FastAPI(
    title="SAGEN AI VIDEO Backend",
    description="Open-source AI video generation backend with modular Diffusers adapters and FFmpeg merging.",
    version="1.0.0",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)


def _validate_job_id(job_id: str) -> str:
    if not JOB_ID_PATTERN.match(job_id):
        raise HTTPException(status_code=400, detail="Invalid job_id format.")
    return job_id


@app.get("/health", response_model=HealthResponse)
async def get_health() -> HealthResponse:
    ffmpeg_ok = ffmpeg_service.is_available()
    model_ok = engine.is_loaded
    status_label = "ready" if (model_ok and ffmpeg_ok) else "degraded"
    message = engine.status_message()
    if not ffmpeg_ok:
        message = f"{message} | FFmpeg binary '{settings.ffmpeg_bin}' was not found on PATH."

    return HealthResponse(
        status=status_label,
        model_connected=model_ok,
        active_model=engine.engine_name if model_ok else None,
        supports_image_to_video=engine.supports_image_to_video,
        supported_resolutions=engine.supported_resolutions,
        ffmpeg_available=ffmpeg_ok,
        device=engine.device_name,
        max_duration_seconds=settings.max_duration_seconds,
        message=message,
    )


@app.post("/generate", response_model=GenerateJobResponse, status_code=202)
async def generate_text_to_video(request: GenerateTextRequest) -> GenerateJobResponse:
    try:
        job, created_at = job_manager.create_text_job(
            prompt=request.prompt,
            style=request.style,
            duration_seconds=request.duration_seconds,
            resolution=request.resolution,
            seed=request.seed,
        )
        return GenerateJobResponse(
            job_id=job.job_id,
            status=job.status,
            message=job.current_step,
            created_at=created_at,
        )
    except (ModelNotConnectedError, FFmpegError) as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc


@app.post("/generate-image", response_model=GenerateJobResponse, status_code=202)
async def generate_image_to_video(
    image: UploadFile = File(...),
    prompt: str = Form(default="Smooth cinematic camera motion bringing this scene to life"),
    style: VideoStyle = Form(default=VideoStyle.CINEMATIC),
    duration_seconds: int = Form(default=10),
    resolution: VideoResolution = Form(default=VideoResolution.P720),
    seed: Optional[int] = Form(default=None),
) -> GenerateJobResponse:
    if duration_seconds not in ALLOWED_DURATIONS:
        raise HTTPException(
            status_code=422,
            detail=f"duration_seconds must be one of {sorted(ALLOWED_DURATIONS)}",
        )

    content_type = (image.content_type or "").lower()
    if content_type not in ALLOWED_IMAGE_CONTENT_TYPES:
        raise HTTPException(
            status_code=415,
            detail="Unsupported image format. Please upload JPEG, PNG, or WebP.",
        )

    try:
        job_manager.ensure_ready_for_generation(require_i2v=True)
    except (ModelNotConnectedError, FFmpegError) as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc

    max_bytes = settings.max_upload_mb * 1024 * 1024
    raw_bytes = await image.read(max_bytes + 1)
    if len(raw_bytes) == 0:
        raise HTTPException(status_code=400, detail="Uploaded image file is empty.")
    if len(raw_bytes) > max_bytes:
        raise HTTPException(
            status_code=413,
            detail=f"Uploaded image exceeds {settings.max_upload_mb} MB limit.",
        )

    ext = ".png" if "png" in content_type else ".webp" if "webp" in content_type else ".jpg"
    saved_upload = settings.uploads_dir / f"upload_{uuid.uuid4().hex}{ext}"
    saved_upload.write_bytes(raw_bytes)

    try:
        job, created_at = job_manager.create_image_job(
            source_image_path=saved_upload,
            prompt=prompt,
            style=style,
            duration_seconds=duration_seconds,
            resolution=resolution,
            seed=seed,
        )
        return GenerateJobResponse(
            job_id=job.job_id,
            status=job.status,
            message=job.current_step,
            created_at=created_at,
        )
    except (ModelNotConnectedError, FFmpegError) as exc:
        saved_upload.unlink(missing_ok=True)
        raise HTTPException(status_code=503, detail=str(exc)) from exc


@app.get("/status/{job_id}", response_model=JobStatusResponse)
async def get_job_status(job_id: str) -> JobStatusResponse:
    safe_id = _validate_job_id(job_id)
    job = job_manager.get_job(safe_id)
    if job is None:
        raise HTTPException(status_code=404, detail=f"Job '{safe_id}' not found.")
    return job


@app.get("/video/{job_id}")
async def get_generated_video(job_id: str) -> FileResponse:
    safe_id = _validate_job_id(job_id)
    video_path: Path = job_manager.get_video_path(safe_id)
    if not video_path.exists():
        raise HTTPException(
            status_code=404,
            detail=f"Final video for job '{safe_id}' is not available yet.",
        )
    return FileResponse(
        path=video_path,
        media_type="video/mp4",
        filename=f"sagen_ai_{safe_id}.mp4",
    )
