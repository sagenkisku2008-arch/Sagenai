import logging
import shutil
import subprocess
from pathlib import Path
from typing import List

from app.engines.base import RESOLUTION_DIMENSIONS
from app.models.schemas import VideoResolution

logger = logging.getLogger("sagen.ffmpeg")


class FFmpegError(RuntimeError):
    """Raised when an FFmpeg normalization, frame extraction, or merge operation fails."""


class FFmpegService:
    """
    Handles clip normalization, last-frame extraction (for multi-clip continuity),
    and seamless concatenation of short AI clips up to 60 seconds using FFmpeg.
    """

    def __init__(self, ffmpeg_bin: str = "ffmpeg") -> None:
        self._ffmpeg_bin = ffmpeg_bin

    def is_available(self) -> bool:
        return shutil.which(self._ffmpeg_bin) is not None

    def _run(self, args: List[str]) -> None:
        if not self.is_available():
            raise FFmpegError(
                f"FFmpeg binary '{self._ffmpeg_bin}' was not found on PATH. "
                "Install FFmpeg before generating videos."
            )
        cmd = [self._ffmpeg_bin, "-y", *args]
        logger.debug("Running FFmpeg: %s", " ".join(cmd))
        proc = subprocess.run(
            cmd,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            check=False,
        )
        if proc.returncode != 0:
            stderr_tail = (proc.stderr or "").strip()[-800:]
            raise FFmpegError(f"FFmpeg exited with code {proc.returncode}: {stderr_tail}")

    def normalize_clip(
        self,
        input_path: Path,
        output_path: Path,
        resolution: VideoResolution,
        fps: int,
        clip_duration_seconds: int,
    ) -> Path:
        width, height = RESOLUTION_DIMENSIONS[resolution]
        # Ensure even dimensions required by yuv420p H.264 encoders
        width = width - (width % 2)
        height = height - (height % 2)
        vf = (
            f"scale={width}:{height}:force_original_aspect_ratio=decrease,"
            f"pad={width}:{height}:(ow-iw)/2:(oh-ih)/2:color=black,"
            f"fps={fps},format=yuv420p"
        )
        output_path.parent.mkdir(parents=True, exist_ok=True)
        self._run(
            [
                "-i",
                str(input_path),
                "-t",
                str(clip_duration_seconds),
                "-vf",
                vf,
                "-c:v",
                "libx264",
                "-preset",
                "medium",
                "-crf",
                "20",
                "-pix_fmt",
                "yuv420p",
                "-movflags",
                "+faststart",
                "-an",
                str(output_path),
            ]
        )
        return output_path

    def extract_last_frame(self, video_path: Path, output_image_path: Path) -> Path:
        output_image_path.parent.mkdir(parents=True, exist_ok=True)
        self._run(
            [
                "-sseof",
                "-0.2",
                "-i",
                str(video_path),
                "-update",
                "1",
                "-q:v",
                "2",
                str(output_image_path),
            ]
        )
        return output_image_path

    def merge_clips(
        self,
        clip_paths: List[Path],
        output_path: Path,
        max_duration_seconds: int = 60,
    ) -> Path:
        if not clip_paths:
            raise FFmpegError("No video clips provided for merging.")

        output_path.parent.mkdir(parents=True, exist_ok=True)

        if len(clip_paths) == 1:
            self._run(
                [
                    "-i",
                    str(clip_paths[0]),
                    "-t",
                    str(max_duration_seconds),
                    "-c",
                    "copy",
                    "-movflags",
                    "+faststart",
                    str(output_path),
                ]
            )
            return output_path

        concat_manifest = output_path.parent / f"{output_path.stem}_concat.txt"
        lines = []
        for clip in clip_paths:
            escaped = str(clip.resolve()).replace("'", "'\\''")
            lines.append(f"file '{escaped}'")
        concat_manifest.write_text("\n".join(lines) + "\n", encoding="utf-8")

        try:
            self._run(
                [
                    "-f",
                    "concat",
                    "-safe",
                    "0",
                    "-i",
                    str(concat_manifest),
                    "-t",
                    str(max_duration_seconds),
                    "-c:v",
                    "libx264",
                    "-preset",
                    "medium",
                    "-crf",
                    "20",
                    "-pix_fmt",
                    "yuv420p",
                    "-movflags",
                    "+faststart",
                    str(output_path),
                ]
            )
        finally:
            if concat_manifest.exists():
                concat_manifest.unlink(missing_ok=True)

        return output_path
