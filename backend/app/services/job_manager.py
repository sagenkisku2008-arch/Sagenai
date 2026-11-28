import asyncio
import json
import logging
import math
import uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional

from app.config import Settings
from app.engines.base import BaseVideoEngine, ModelNotConnectedError
from app.models.schemas import (
    JobStatus,
    JobStatusResponse,
    VideoResolution,
    VideoStyle,
)
from app.services.ffmpeg_service import FFmpegError, FFmpegService

logger = logging.getLogger("sagen.jobs")


class JobManager:
    """
    Manages asynchronous AI video generation jobs, GPU concurrency locking,
    progress tracking, multi-clip FFmpeg stitching, and disk metadata persistence.
    """

    def __init__(
        self,
        settings: Settings,
        engine: BaseVideoEngine,
        ffmpeg: FFmpegService,
    ) -> None:
        self._settings = settings
        self._engine = engine
        self._ffmpeg = ffmpeg
        self._jobs: Dict[str, JobStatusResponse] = {}
        self._tasks: Dict[str, asyncio.Task] = {}
        self._semaphore = asyncio.Semaphore(max(1, settings.max_concurrent_jobs))
        self._restore_jobs_from_disk()

    def _restore_jobs_from_disk(self) -> None:
        for file_path in self._settings.jobs_dir.glob("*.json"):
            try:
                data = json.loads(file_path.read_text(encoding="utf-8"))
                job = JobStatusResponse(**data)
                if job.status not in (JobStatus.COMPLETED, JobStatus.FAILED):
                    job.status = JobStatus.FAILED
                    job.error_message = "Server restarted while this job was in progress. Please retry."
                self._jobs[job.job_id] = job
            except Exception as exc:
                logger.warning("Skipping corrupt job record %s: %s", file_path, exc)

    def _persist_job(self, job: JobStatusResponse) -> None:
        self._jobs[job.job_id] = job
        record_path = self._settings.jobs_dir / f"{job.job_id}.json"
        record_path.write_text(job.model_dump_json(indent=2), encoding="utf-8")

    def get_job(self, job_id: str) -> Optional[JobStatusResponse]:
        return self._jobs.get(job_id)

    def get_video_path(self, job_id: str) -> Path:
        return self._settings.videos_dir / f"{job_id}.mp4"

    def ensure_ready_for_generation(self, require_i2v: bool = False) -> None:
        if not self._engine.is_loaded:
            raise ModelNotConnectedError(self._engine.status_message())
        if require_i2v and not self._engine.supports_image_to_video:
            raise ModelNotConnectedError(
                "Connected open-source model supports Text-to-Video only. "
                "Configure I2V_MODEL_ID in backend/.env to enable Image-to-Video."
            )
        if not self._ffmpeg.is_available():
            raise FFmpegError(
                f"FFmpeg ('{self._settings.ffmpeg_bin}') is not installed on the server. "
                "Install FFmpeg to encode and merge video clips."
            )

    def create_text_job(
        self,
        prompt: str,
        style: VideoStyle,
        duration_seconds: int,
        resolution: VideoResolution,
        seed: Optional[int] = None,
    ) -> tuple[JobStatusResponse, str]:
        self.ensure_ready_for_generation(require_i2v=False)
        return self._enqueue_job(
            prompt=prompt,
            style=style,
            duration_seconds=duration_seconds,
            resolution=resolution,
            seed=seed,
            source_image_path=None,
        )

    def create_image_job(
        self,
        source_image_path: Path,
        prompt: str,
        style: VideoStyle,
        duration_seconds: int,
        resolution: VideoResolution,
        seed: Optional[int] = None,
    ) -> tuple[JobStatusResponse, str]:
        self.ensure_ready_for_generation(require_i2v=True)
        return self._enqueue_job(
            prompt=prompt,
            style=style,
            duration_seconds=duration_seconds,
            resolution=resolution,
            seed=seed,
            source_image_path=source_image_path,
        )

    def _enqueue_job(
        self,
        prompt: str,
        style: VideoStyle,
        duration_seconds: int,
        resolution: VideoResolution,
        seed: Optional[int],
        source_image_path: Optional[Path],
    ) -> tuple[JobStatusResponse, str]:
        capped_duration = min(duration_seconds, self._settings.max_duration_seconds)
        clip_duration = max(1, self._settings.clip_duration_seconds)
        total_clips = max(1, math.ceil(capped_duration / clip_duration))

        job_id = uuid.uuid4().hex
        created_at = datetime.now(timezone.utc).isoformat()
        job = JobStatusResponse(
            job_id=job_id,
            status=JobStatus.QUEUED,
            progress=2,
            current_step=f"Queued ({total_clips} clip{'s' if total_clips > 1 else ''} • {capped_duration}s {resolution.value})",
            clips_completed=0,
            total_clips=total_clips,
            model_name=self._engine.engine_name,
            duration_seconds=capped_duration,
            resolution=resolution.value,
            style=style.value,
        )
        self._persist_job(job)

        task = asyncio.create_task(
            self._run_job(
                job_id=job_id,
                prompt=prompt,
                style=style,
                duration_seconds=capped_duration,
                resolution=resolution,
                seed=seed,
                source_image_path=source_image_path,
                total_clips=total_clips,
                clip_duration=clip_duration,
            )
        )
        self._tasks[job_id] = task
        task.add_done_callback(lambda _: self._tasks.pop(job_id, None))
        return job, created_at

    async def _run_job(
        self,
        job_id: str,
        prompt: str,
        style: VideoStyle,
        duration_seconds: int,
        resolution: VideoResolution,
        seed: Optional[int],
        source_image_path: Optional[Path],
        total_clips: int,
        clip_duration: int,
    ) -> None:
        job_clips_dir = self._settings.clips_dir / job_id
        job_clips_dir.mkdir(parents=True, exist_ok=True)
        normalized_clips: List[Path] = []
        continuation_frame: Optional[Path] = source_image_path

        try:
            async with self._semaphore:
                self._update(
                    job_id,
                    status=JobStatus.GENERATING_CLIPS,
                    progress=8,
                    current_step=f"Starting open-source model ({self._engine.engine_name})…",
                )

                for clip_index in range(total_clips):
                    clip_num = clip_index + 1
                    raw_clip_path = job_clips_dir / f"raw_clip_{clip_num:02d}.mp4"
                    norm_clip_path = job_clips_dir / f"norm_clip_{clip_num:02d}.mp4"
                    clip_seed = (seed + clip_index) if seed is not None else None

                    step_progress = 10 + int((clip_index / total_clips) * 75)
                    self._update(
                        job_id,
                        status=JobStatus.GENERATING_CLIPS,
                        progress=step_progress,
                        clips_completed=clip_index,
                        current_step=f"Generating clip {clip_num}/{total_clips}…",
                    )

                    # Clip 1 uses Image-to-Video if user uploaded an image; subsequent clips
                    # optionally condition on the last frame when I2V is supported.
                    use_i2v = continuation_frame is not None and self._engine.supports_image_to_video

                    if use_i2v:
                        await asyncio.to_thread(
                            self._engine.generate_image_clip,
                            continuation_frame,
                            prompt,
                            style,
                            raw_clip_path,
                            resolution,
                            clip_duration,
                            self._settings.default_fps,
                            clip_seed,
                        )
                    else:
                        await asyncio.to_thread(
                            self._engine.generate_text_clip,
                            prompt,
                            style,
                            raw_clip_path,
                            resolution,
                            clip_duration,
                            self._settings.default_fps,
                            clip_seed,
                        )

                    await asyncio.to_thread(
                        self._ffmpeg.normalize_clip,
                        raw_clip_path,
                        norm_clip_path,
                        resolution,
                        self._settings.default_fps,
                        clip_duration,
                    )
                    normalized_clips.append(norm_clip_path)

                    # Extract tail frame for smoother multi-clip chaining if more clips remain
                    if clip_num < total_clips and self._engine.supports_image_to_video:
                        next_frame_path = job_clips_dir / f"tail_frame_{clip_num:02d}.png"
                        await asyncio.to_thread(
                            self._ffmpeg.extract_last_frame,
                            norm_clip_path,
                            next_frame_path,
                        )
                        continuation_frame = next_frame_path

                    done_progress = 10 + int((clip_num / total_clips) * 75)
                    self._update(
                        job_id,
                        status=JobStatus.GENERATING_CLIPS,
                        progress=done_progress,
                        clips_completed=clip_num,
                        current_step=f"Rendered clip {clip_num}/{total_clips}",
                    )

                self._update(
                    job_id,
                    status=JobStatus.MERGING_VIDEO,
                    progress=90,
                    clips_completed=total_clips,
                    current_step=f"Merging {total_clips} clip(s) into {duration_seconds}s MP4 with FFmpeg…",
                )

                final_video_path = self.get_video_path(job_id)
                await asyncio.to_thread(
                    self._ffmpeg.merge_clips,
                    normalized_clips,
                    final_video_path,
                    min(duration_seconds, self._settings.max_duration_seconds),
                )

                self._update(
                    job_id,
                    status=JobStatus.COMPLETED,
                    progress=100,
                    clips_completed=total_clips,
                    current_step="Video ready for playback and download",
                    video_url=f"/video/{job_id}",
                )
        except Exception as exc:
            logger.exception("Job %s failed: %s", job_id, exc)
            self._update(
                job_id,
                status=JobStatus.FAILED,
                current_step="Generation failed",
                error_message=str(exc),
            )
        finally:
            # Clean up intermediate clip fragments while preserving final video
            for tmp_file in job_clips_dir.glob("*"):
                tmp_file.unlink(missing_ok=True)
            if job_clips_dir.exists():
                try:
                    job_clips_dir.rmdir()
                except OSError:
                    pass

    def _update(
        self,
        job_id: str,
        status: Optional[JobStatus] = None,
        progress: Optional[int] = None,
        current_step: Optional[str] = None,
        clips_completed: Optional[int] = None,
        video_url: Optional[str] = None,
        error_message: Optional[str] = None,
    ) -> None:
        current = self._jobs.get(job_id)
        if current is None:
            return
        updated = current.model_copy(
            update={
                k: v
                for k, v in {
                    "status": status,
                    "progress": progress,
                    "current_step": current_step,
                    "clips_completed": clips_completed,
                    "video_url": video_url,
                    "error_message": error_message,
                }.items()
                if v is not None
            }
        )
        self._persist_job(updated)
