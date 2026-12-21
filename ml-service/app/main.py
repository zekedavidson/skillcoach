from contextlib import asynccontextmanager
from io import BytesIO
from threading import Lock

from fastapi import FastAPI, HTTPException, Request
from pydantic import BaseModel, Field, ConfigDict
from starlette.concurrency import run_in_threadpool

from .config import EMBEDDING_MODEL, WHISPER_MODEL, MAX_AUDIO_BYTES, MAX_DURATION_SEC
from .scoring import Scorer


class ScoreRequest(BaseModel):
    model_config = ConfigDict(allow_inf_nan=False)
    question_id: int = Field(gt=0)
    answer_text: str = Field(max_length=12000)
    reference_answer: str = Field(min_length=1, max_length=8000)
    keywords: list[str] = Field(min_length=1, max_length=20)
    duration_sec: float | None = Field(default=None, gt=0, le=MAX_DURATION_SEC)


class Runtime:
    def __init__(self):
        # Model imports/downloads occur once, during real service startup.
        from sentence_transformers import SentenceTransformer
        from faster_whisper import WhisperModel
        self.scorer = Scorer(SentenceTransformer(EMBEDDING_MODEL, device="cpu"))
        self.whisper = WhisperModel(WHISPER_MODEL, device="cpu", compute_type="int8")
        self.score_lock = Lock()
        self.speech_lock = Lock()

    def score(self, data: ScoreRequest):
        with self.score_lock:
            return self.scorer.score(data.answer_text, data.reference_answer, data.keywords, data.duration_sec)

    def transcribe(self, audio: bytes):
        with self.speech_lock:
            try:
                segments, info = self.whisper.transcribe(BytesIO(audio), language="en", beam_size=5,
                                                        vad_filter=True, condition_on_previous_text=False)
                if not 0 < info.duration <= MAX_DURATION_SEC:
                    raise HTTPException(422, "Audio duration must be between 0 and 7200 seconds.")
                text = " ".join(segment.text.strip() for segment in segments).strip()
                if not text:
                    raise HTTPException(422, "No speech detected.")
                return {"text": text, "duration_sec": round(info.duration, 3)}
            except HTTPException:
                raise
            except Exception as exc:
                raise HTTPException(422, "Unsupported or invalid audio recording.") from exc


def create_app(runtime_factory=Runtime):
    @asynccontextmanager
    async def lifespan(app):
        app.state.runtime = await run_in_threadpool(runtime_factory)
        yield
        app.state.runtime = None

    application = FastAPI(title="SkillCoach ML", version="1.0.0", lifespan=lifespan)

    @application.get("/health")
    def health():
        return {"status": "ok", "service": "ml", "models_ready": True}

    @application.post("/score")
    def score(data: ScoreRequest, request: Request):
        return request.app.state.runtime.score(data)

    @application.post("/transcribe")
    async def transcribe(request: Request):
        media_type = request.headers.get("content-type", "").split(";")[0].lower()
        if media_type not in {"audio/webm", "video/webm", "audio/ogg", "audio/wav", "audio/x-wav"}:
            raise HTTPException(415, "Use WebM, Ogg or WAV audio.")
        body = bytearray()
        async for chunk in request.stream():
            if len(body) + len(chunk) > MAX_AUDIO_BYTES:
                raise HTTPException(413, "Audio must be at most 10 MB.")
            body.extend(chunk)
        if not body:
            raise HTTPException(422, "Empty audio recording.")
        return await run_in_threadpool(request.app.state.runtime.transcribe, bytes(body))

    return application


app = create_app()
