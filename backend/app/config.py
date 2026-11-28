from pathlib import Path
from typing import Optional
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    host: str = "0.0.0.0"
    port: int = 8000

    # Open-source model adapter selection: wan21 | cogvideox | ltx | zeroscope | none
    model_backend: str = "none"
    t2v_model_id: Optional[str] = None
    i2v_model_id: Optional[str] = None

    device: str = "auto"
    torch_dtype: str = "bf16"
    enable_cpu_offload: bool = True

    clip_duration_seconds: int = 5
    max_duration_seconds: int = 60
    default_fps: int = 16
    num_inference_steps: int = 30
    guidance_scale: float = 6.0

    ffmpeg_bin: str = "ffmpeg"
    storage_dir: Path = Path("./storage")
    max_concurrent_jobs: int = 1
    max_upload_mb: int = 15

    @property
    def jobs_dir(self) -> Path:
        path = self.storage_dir / "jobs"
        path.mkdir(parents=True, exist_ok=True)
        return path

    @property
    def videos_dir(self) -> Path:
        path = self.storage_dir / "videos"
        path.mkdir(parents=True, exist_ok=True)
        return path

    @property
    def uploads_dir(self) -> Path:
        path = self.storage_dir / "uploads"
        path.mkdir(parents=True, exist_ok=True)
        return path

    @property
    def clips_dir(self) -> Path:
        path = self.storage_dir / "clips"
        path.mkdir(parents=True, exist_ok=True)
        return path


settings = Settings()
