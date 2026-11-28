import logging
from pathlib import Path
from typing import Any, List, Optional, Tuple

from PIL import Image

from app.config import Settings
from app.engines.base import (
    BaseVideoEngine,
    ModelNotConnectedError,
    build_styled_prompt,
)
from app.models.schemas import VideoResolution, VideoStyle

logger = logging.getLogger("sagen.engines")


class UnconfiguredVideoEngine(BaseVideoEngine):
    """
    Honest fallback engine used when MODEL_BACKEND=none or when loading model weights fails.
    Never creates fake or placeholder videos.
    """

    def __init__(self, reason: str) -> None:
        self._reason = reason

    @property
    def engine_name(self) -> str:
        return "none"

    @property
    def is_loaded(self) -> bool:
        return False

    @property
    def supports_image_to_video(self) -> bool:
        return False

    @property
    def supported_resolutions(self) -> List[str]:
        return []

    @property
    def device_name(self) -> str:
        return "none"

    def status_message(self) -> str:
        return self._reason

    def load(self) -> None:
        return None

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
        raise ModelNotConnectedError(self._reason)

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
        raise ModelNotConnectedError(self._reason)


class DiffusersVideoEngine(BaseVideoEngine):
    """
    Production adapter for open-source Hugging Face Diffusers video models:
      - wan21     : Wan-AI/Wan2.1-T2V-1.3B-Diffusers (Apache 2.0)
      - cogvideox : THUDM/CogVideoX-2b / THUDM/CogVideoX-5b-I2V (Apache 2.0)
      - ltx       : Lightricks/LTX-Video (OpenRAIL)
      - zeroscope : cerspense/zeroscope_v2_576w + stabilityai/stable-video-diffusion-img2vid-xt
    """

    DEFAULTS = {
        "wan21": {
            "t2v": "Wan-AI/Wan2.1-T2V-1.3B-Diffusers",
            "i2v": None,
            "resolutions": ["480p", "720p"],
            "native_dims": (832, 480),
            "default_fps": 16,
        },
        "cogvideox": {
            "t2v": "THUDM/CogVideoX-2b",
            "i2v": "THUDM/CogVideoX-5b-I2V",
            "resolutions": ["480p", "720p"],
            "native_dims": (720, 480),
            "default_fps": 8,
        },
        "ltx": {
            "t2v": "Lightricks/LTX-Video",
            "i2v": "Lightricks/LTX-Video",
            "resolutions": ["480p", "720p", "1080p"],
            "native_dims": (768, 512),
            "default_fps": 24,
        },
        "zeroscope": {
            "t2v": "cerspense/zeroscope_v2_576w",
            "i2v": "stabilityai/stable-video-diffusion-img2vid-xt",
            "resolutions": ["480p", "720p"],
            "native_dims": (576, 320),
            "default_fps": 8,
        },
    }

    def __init__(self, backend_key: str, settings: Settings) -> None:
        if backend_key not in self.DEFAULTS:
            raise ValueError(f"Unsupported Diffusers backend key: {backend_key}")
        self._backend_key = backend_key
        self._settings = settings
        self._preset = self.DEFAULTS[backend_key]
        self._t2v_model_id: str = settings.t2v_model_id or self._preset["t2v"]
        self._i2v_model_id: Optional[str] = settings.i2v_model_id or self._preset["i2v"]
        self._t2v_pipe: Any = None
        self._i2v_pipe: Any = None
        self._device: str = "cpu"
        self._load_error: Optional[str] = None

    @property
    def engine_name(self) -> str:
        return f"{self._backend_key} ({self._t2v_model_id})"

    @property
    def is_loaded(self) -> bool:
        return self._t2v_pipe is not None or self._i2v_pipe is not None

    @property
    def supports_image_to_video(self) -> bool:
        return self._i2v_pipe is not None

    @property
    def supported_resolutions(self) -> List[str]:
        return list(self._preset["resolutions"])

    @property
    def device_name(self) -> str:
        return self._device

    def status_message(self) -> str:
        if self.is_loaded:
            i2v_note = "Text-to-Video & Image-to-Video ready." if self.supports_image_to_video else "Text-to-Video ready."
            return f"Loaded {self._t2v_model_id} on {self._device}. {i2v_note}"
        if self._load_error:
            return f"Failed to load {self._t2v_model_id}: {self._load_error}"
        return f"Model {self._t2v_model_id} has not been initialized yet."

    def _resolve_device_and_dtype(self) -> Tuple[str, Any]:
        import torch

        requested = self._settings.device.lower()
        if requested == "auto":
            if torch.cuda.is_available():
                device = "cuda"
            elif hasattr(torch.backends, "mps") and torch.backends.mps.is_available():
                device = "mps"
            else:
                device = "cpu"
        else:
            device = requested

        dtype_map = {
            "bf16": torch.bfloat16,
            "fp16": torch.float16,
            "fp32": torch.float32,
        }
        dtype = dtype_map.get(self._settings.torch_dtype.lower(), torch.bfloat16)
        if device == "cpu":
            dtype = torch.float32
        return device, dtype

    def load(self) -> None:
        try:
            import torch
            import diffusers

            self._device, dtype = self._resolve_device_and_dtype()
            logger.info(
                "Loading open-source video model %s on %s (%s)...",
                self._t2v_model_id,
                self._device,
                dtype,
            )

            if self._backend_key == "wan21":
                from diffusers import AutoencoderKLWan, WanPipeline

                vae = AutoencoderKLWan.from_pretrained(
                    self._t2v_model_id, subfolder="vae", torch_dtype=torch.float32
                )
                pipe = WanPipeline.from_pretrained(
                    self._t2v_model_id, vae=vae, torch_dtype=dtype
                )
                self._t2v_pipe = self._finalize_pipeline(pipe)

                if self._i2v_model_id:
                    from diffusers import WanImageToVideoPipeline

                    i2v_vae = AutoencoderKLWan.from_pretrained(
                        self._i2v_model_id, subfolder="vae", torch_dtype=torch.float32
                    )
                    i2v_pipe = WanImageToVideoPipeline.from_pretrained(
                        self._i2v_model_id, vae=i2v_vae, torch_dtype=dtype
                    )
                    self._i2v_pipe = self._finalize_pipeline(i2v_pipe)

            elif self._backend_key == "cogvideox":
                from diffusers import CogVideoXPipeline

                pipe = CogVideoXPipeline.from_pretrained(
                    self._t2v_model_id, torch_dtype=dtype
                )
                pipe.vae.enable_slicing()
                pipe.vae.enable_tiling()
                self._t2v_pipe = self._finalize_pipeline(pipe)

                if self._i2v_model_id and self._settings.i2v_model_id:
                    from diffusers import CogVideoXImageToVideoPipeline

                    i2v_pipe = CogVideoXImageToVideoPipeline.from_pretrained(
                        self._i2v_model_id, torch_dtype=dtype
                    )
                    i2v_pipe.vae.enable_slicing()
                    i2v_pipe.vae.enable_tiling()
                    self._i2v_pipe = self._finalize_pipeline(i2v_pipe)

            elif self._backend_key == "ltx":
                from diffusers import LTXImageToVideoPipeline, LTXPipeline

                pipe = LTXPipeline.from_pretrained(self._t2v_model_id, torch_dtype=dtype)
                self._t2v_pipe = self._finalize_pipeline(pipe)

                if self._i2v_model_id:
                    i2v_pipe = LTXImageToVideoPipeline.from_pretrained(
                        self._i2v_model_id, torch_dtype=dtype
                    )
                    self._i2v_pipe = self._finalize_pipeline(i2v_pipe)

            elif self._backend_key == "zeroscope":
                pipe = diffusers.DiffusionPipeline.from_pretrained(
                    self._t2v_model_id, torch_dtype=dtype
                )
                self._t2v_pipe = self._finalize_pipeline(pipe)

                if self._i2v_model_id and self._settings.i2v_model_id:
                    from diffusers import StableVideoDiffusionPipeline

                    i2v_pipe = StableVideoDiffusionPipeline.from_pretrained(
                        self._i2v_model_id, torch_dtype=dtype
                    )
                    self._i2v_pipe = self._finalize_pipeline(i2v_pipe)

            self._load_error = None
            logger.info("Successfully loaded %s", self.engine_name)
        except Exception as exc:
            self._load_error = str(exc)
            self._t2v_pipe = None
            self._i2v_pipe = None
            logger.exception("Could not load model %s: %s", self._t2v_model_id, exc)

    def _finalize_pipeline(self, pipe: Any) -> Any:
        if self._device == "cuda" and self._settings.enable_cpu_offload:
            pipe.enable_model_cpu_offload()
        else:
            pipe.to(self._device)
        return pipe

    def _compute_frame_count(self, clip_duration_seconds: int, fps: int) -> int:
        # Most diffusion video models expect 4k+1 or 8k+1 frames
        target = max(16, min(81, clip_duration_seconds * fps))
        if self._backend_key in ("wan21", "cogvideox"):
            return ((target - 1) // 4) * 4 + 1
        if self._backend_key == "ltx":
            return ((target - 1) // 8) * 8 + 1
        return min(36, target)

    def _target_native_dims(self, resolution: VideoResolution) -> Tuple[int, int]:
        if self._backend_key == "ltx" and resolution == VideoResolution.P720:
            return (1024, 576)
        return self._preset["native_dims"]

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
        if self._t2v_pipe is None:
            raise ModelNotConnectedError(self.status_message())

        import torch
        from diffusers.utils import export_to_video

        styled_prompt = build_styled_prompt(prompt, style)
        width, height = self._target_native_dims(resolution)
        num_frames = self._compute_frame_count(clip_duration_seconds, fps)

        generator = None
        if seed is not None:
            gen_device = "cuda" if self._device == "cuda" else "cpu"
            generator = torch.Generator(device=gen_device).manual_seed(seed)

        kwargs: dict[str, Any] = {
            "prompt": styled_prompt,
            "num_frames": num_frames,
            "num_inference_steps": self._settings.num_inference_steps,
            "guidance_scale": self._settings.guidance_scale,
            "generator": generator,
        }
        if self._backend_key in ("wan21", "ltx", "zeroscope"):
            kwargs["width"] = width
            kwargs["height"] = height

        result = self._t2v_pipe(**kwargs)
        frames = result.frames[0]
        output_path.parent.mkdir(parents=True, exist_ok=True)
        export_to_video(frames, str(output_path), fps=fps)
        return output_path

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
        if self._i2v_pipe is None:
            raise ModelNotConnectedError(
                "No Image-to-Video open-source model is loaded on the backend. "
                "Set I2V_MODEL_ID in backend/.env (e.g., Lightricks/LTX-Video, "
                "THUDM/CogVideoX-5b-I2V, or stabilityai/stable-video-diffusion-img2vid-xt)."
            )

        import torch
        from diffusers.utils import export_to_video

        width, height = self._target_native_dims(resolution)
        image = Image.open(image_path).convert("RGB").resize((width, height))
        styled_prompt = build_styled_prompt(prompt, style)
        num_frames = self._compute_frame_count(clip_duration_seconds, fps)

        generator = None
        if seed is not None:
            gen_device = "cuda" if self._device == "cuda" else "cpu"
            generator = torch.Generator(device=gen_device).manual_seed(seed)

        if self._backend_key == "zeroscope":
            result = self._i2v_pipe(
                image=image,
                num_frames=min(25, num_frames),
                decode_chunk_size=8,
                generator=generator,
            )
        else:
            result = self._i2v_pipe(
                image=image,
                prompt=styled_prompt,
                num_frames=num_frames,
                num_inference_steps=self._settings.num_inference_steps,
                guidance_scale=self._settings.guidance_scale,
                generator=generator,
            )

        frames = result.frames[0]
        output_path.parent.mkdir(parents=True, exist_ok=True)
        export_to_video(frames, str(output_path), fps=fps)
        return output_path
