from abc import ABC, abstractmethod
from pathlib import Path
from typing import Dict, List, Optional, Tuple

from app.models.schemas import VideoResolution, VideoStyle


class ModelNotConnectedError(RuntimeError):
    """Raised when no open-source AI video generation model is loaded or connected."""


STYLE_PROMPT_SUFFIXES: Dict[VideoStyle, str] = {
    VideoStyle.REALISTIC: (
        "ultra-realistic 8k photography, natural lighting, authentic textures, "
        "shallow depth of field, shot on full-frame cinema camera"
    ),
    VideoStyle.CINEMATIC: (
        "cinematic anamorphic film still, dramatic moody lighting, rich color grading, "
        "smooth stabilized camera movement, volumetric atmosphere"
    ),
    VideoStyle.ANIME: (
        "high-budget Japanese anime feature film, crisp cel shading, expressive lighting, "
        "painterly backgrounds, fluid 2D animation"
    ),
    VideoStyle.CARTOON_3D: (
        "stylized 3D CGI animated film, soft global illumination, charming character textures, "
        "vibrant studio lighting, crisp render"
    ),
    VideoStyle.FANTASY: (
        "epic dark fantasy world, magical bioluminescent particles, majestic architecture, "
        "ethereal volumetric light rays, painterly realism"
    ),
    VideoStyle.NATURE: (
        "breathtaking natural landscape cinematography, golden hour atmosphere, crisp organic "
        "details, smooth aerial glide, 4K nature documentary lens"
    ),
    VideoStyle.DOCUMENTARY: (
        "authentic observational documentary footage, natural available daylight, realistic "
        "handheld framing, true-to-life color palette"
    ),
}

RESOLUTION_DIMENSIONS: Dict[VideoResolution, Tuple[int, int]] = {
    VideoResolution.P480: (854, 480),
    VideoResolution.P720: (1280, 720),
    VideoResolution.P1080: (1920, 1080),
}


def build_styled_prompt(prompt: str, style: VideoStyle) -> str:
    suffix = STYLE_PROMPT_SUFFIXES.get(style, "")
    clean = prompt.strip()
    if not suffix:
        return clean
    return f"{clean}, {suffix}"


class BaseVideoEngine(ABC):
    """
    Abstract base contract for plugging any open-source video diffusion model
    into SAGEN AI VIDEO without changing FastAPI routes or FFmpeg pipelines.
    """

    @property
    @abstractmethod
    def engine_name(self) -> str:
        """Human-readable model identifier exposed via GET /health."""

    @property
    @abstractmethod
    def is_loaded(self) -> bool:
        """True only when real model weights are initialized and ready for inference."""

    @property
    @abstractmethod
    def supports_image_to_video(self) -> bool:
        """True if an Image-to-Video pipeline is loaded."""

    @property
    @abstractmethod
    def supported_resolutions(self) -> List[str]:
        """Native resolutions supported by this model before optional FFmpeg scaling."""

    @property
    @abstractmethod
    def device_name(self) -> str:
        """Compute device currently hosting the model (cuda, mps, cpu, or none)."""

    @abstractmethod
    def status_message(self) -> str:
        """Honest diagnostic message displayed in Android Studio Settings & Health."""

    @abstractmethod
    def load(self) -> None:
        """Load open-source model weights from Hugging Face cache or local disk."""

    @abstractmethod
    def generate_text_clip(
        self,
        prompt: str,
        style: VideoStyle,
        output_path: Path,
        resolution: VideoResolution,
        clip_duration_seconds: int,
        fps: int,
        seed: Optional[int] = None,
    ) -> Path:
        """Generate a single short MP4 clip from a text prompt."""

    @abstractmethod
    def generate_image_clip(
        self,
        image_path: Path,
        prompt: str,
        style: VideoStyle,
        output_path: Path,
        resolution: VideoResolution,
        clip_duration_seconds: int,
        fps: int,
        seed: Optional[int] = None,
    ) -> Path:
        """Animate an input image into a single short MP4 clip."""
