import logging
from typing import Callable, Dict

from app.config import Settings
from app.engines.base import BaseVideoEngine
from app.engines.diffusers_engine import DiffusersVideoEngine, UnconfiguredVideoEngine

logger = logging.getLogger("sagen.registry")

EngineFactory = Callable[[Settings], BaseVideoEngine]


class EngineRegistry:
    """
    Modular registry allowing additional open-source video generation engines
    to be plugged in cleanly without modifying FastAPI routes or job pipelines.
    """

    def __init__(self) -> None:
        self._factories: Dict[str, EngineFactory] = {}

    def register(self, name: str, factory: EngineFactory) -> None:
        self._factories[name.lower()] = factory

    def create(self, settings: Settings) -> BaseVideoEngine:
        key = settings.model_backend.strip().lower()
        if key in ("", "none", "disabled"):
            return UnconfiguredVideoEngine(
                "No open-source AI video model is connected. Set MODEL_BACKEND in backend/.env "
                "(options: wan21, cogvideox, ltx, zeroscope) and restart the FastAPI server."
            )

        factory = self._factories.get(key)
        if factory is None:
            available = ", ".join(sorted(self._factories.keys()))
            return UnconfiguredVideoEngine(
                f"Unknown MODEL_BACKEND='{key}'. Supported open-source adapters: {available}."
            )

        engine = factory(settings)
        engine.load()
        return engine


engine_registry = EngineRegistry()
engine_registry.register("wan21", lambda cfg: DiffusersVideoEngine("wan21", cfg))
engine_registry.register("cogvideox", lambda cfg: DiffusersVideoEngine("cogvideox", cfg))
engine_registry.register("ltx", lambda cfg: DiffusersVideoEngine("ltx", cfg))
engine_registry.register("zeroscope", lambda cfg: DiffusersVideoEngine("zeroscope", cfg))
