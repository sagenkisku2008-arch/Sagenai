from enum import Enum
from typing import List, Optional
from pydantic import BaseModel, Field, field_validator


ALLOWED_DURATIONS = {5, 10, 15, 30, 60}


class VideoStyle(str, Enum):
    REALISTIC = "realistic"
    CINEMATIC = "cinematic"
    ANIME = "anime"
    CARTOON_3D = "3d_cartoon"
    FANTASY = "fantasy"
    NATURE = "nature"
    DOCUMENTARY = "documentary"


class VideoResolution(str, Enum):
    P480 = "480p"
    P720 = "720p"
    P1080 = "1080p"


class JobStatus(str, Enum):
    QUEUED = "queued"
    LOADING_MODEL = "loading_model"
    GENERATING_CLIPS = "generating_clips"
    MERGING_VIDEO = "merging_video"
    COMPLETED = "completed"
    FAILED = "failed"


class GenerateTextRequest(BaseModel):
    prompt: str = Field(..., min_length=3, max_length=1000)
    style: VideoStyle = VideoStyle.CINEMATIC
    duration_seconds: int = Field(default=10, ge=5, le=60)
    resolution: VideoResolution = VideoResolution.P720
    seed: Optional[int] = Field(default=None, ge=0, le=2_147_483_647)

    @field_validator("duration_seconds")
    @classmethod
    def validate_duration(cls, value: int) -> int:
        if value not in ALLOWED_DURATIONS:
            raise ValueError(f"duration_seconds must be one of {sorted(ALLOWED_DURATIONS)}")
        return value


class GenerateJobResponse(BaseModel):
    job_id: str
    status: JobStatus
    message: str
    created_at: str


class JobStatusResponse(BaseModel):
    job_id: str
    status: JobStatus
    progress: int = Field(default=0, ge=0, le=100)
    current_step: str = ""
    clips_completed: int = 0
    total_clips: int = 1
    video_url: Optional[str] = None
    error_message: Optional[str] = None
    model_name: Optional[str] = None
    duration_seconds: int = 5
    resolution: str = "720p"
    style: str = "cinematic"


class HealthResponse(BaseModel):
    status: str
    model_connected: bool
    active_model: Optional[str] = None
    supports_image_to_video: bool = False
    supported_resolutions: List[str] = Field(default_factory=list)
    ffmpeg_available: bool = False
    device: str = "cpu"
    max_duration_seconds: int = 60
    message: str = ""
