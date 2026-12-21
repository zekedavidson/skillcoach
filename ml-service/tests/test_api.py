from fastapi.testclient import TestClient
from app.main import create_app


class FakeRuntime:
    def score(self, data):
        return {"accuracy": 8, "clarity": 7, "missing_keywords": [], "feedback": "A test response."}

    def transcribe(self, audio):
        return {"text": "A recorded answer.", "duration_sec": 2.0}


def test_health_score_and_validation():
    with TestClient(create_app(FakeRuntime)) as client:
        assert client.get("/health").json()["models_ready"]
        payload = {"question_id": 1, "answer_text": "answer", "reference_answer": "ref", "keywords": ["key"]}
        assert client.post("/score", json=payload).json()["accuracy"] == 8
        payload["duration_sec"] = -1
        assert client.post("/score", json=payload).status_code == 422


def test_raw_audio_contract_and_limits():
    with TestClient(create_app(FakeRuntime)) as client:
        assert client.post("/transcribe", content=b"bytes", headers={"Content-Type": "audio/webm;codecs=opus"}).json()["text"]
        assert client.post("/transcribe", content=b"", headers={"Content-Type": "audio/webm"}).status_code == 422
        assert client.post("/transcribe", content=b"bad", headers={"Content-Type": "text/plain"}).status_code == 415
        assert client.post("/transcribe", content=b"0" * (10 * 1024 * 1024 + 1), headers={"Content-Type": "audio/webm"}).status_code == 413
