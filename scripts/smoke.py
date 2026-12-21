"""Live end-to-end check. Requires real Spring, MySQL, MiniLM and Whisper services."""
import argparse
import sys
import uuid
from pathlib import Path

import httpx

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "evaluation"))
from question_bank import load_questions


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    parser.add_argument("--audio", type=Path, default=ROOT / "storage" / "smoke" / "smoke.wav")
    args = parser.parse_args()
    if not args.audio.is_file():
        raise SystemExit("Audio fixture required. Run powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/make-smoke-audio.ps1 or pass --audio your-answer.wav.")
    bank = load_questions()
    with httpx.Client(base_url=args.base_url, timeout=240, trust_env=False) as client:
        assert client.get("/health").status_code == 200
        assert client.get("/api/topics").status_code == 401
        suffix = uuid.uuid4().hex[:12]
        email = f"smoke-{suffix}@example.test"
        password = "Practice-" + uuid.uuid4().hex
        register = client.post("/api/auth/register", json={"name":"Smoke Student", "email":email, "password":password})
        register.raise_for_status()
        login = client.post("/api/auth/login", json={"email":email,"password":password})
        login.raise_for_status()
        client.headers["Authorization"] = "Bearer " + login.json()["token"]
        topics = client.get("/api/topics"); topics.raise_for_status(); assert len(topics.json()) >= 20
        question = client.get("/api/questions/next"); question.raise_for_status()
        q = question.json()
        typed = client.post("/api/attempts", json={"questionId":q["id"], "answerText":bank[q["id"]]["reference_answer"]})
        typed.raise_for_status(); result = typed.json()
        assert result["scores"]["accuracy"] >= 9
        assert 0 <= result["scores"]["clarity"] <= 10
        stored = client.get(f'/api/attempts/{result["id"]}'); stored.raise_for_status()
        assert stored.json()["transcript"] == bank[q["id"]]["reference_answer"]
        with args.audio.open("rb") as file:
            audio = client.post("/api/attempts/audio", data={"questionId":1}, files={"audio":(args.audio.name,file,"audio/wav")})
        audio.raise_for_status(); spoken = audio.json()
        assert spoken["source"] == "audio" and spoken["transcript"].strip() and spoken["durationSec"] > 0
        # Failing Trees should lead to foundational topics, not just repeat Trees.
        failed = client.post("/api/attempts", json={"questionId":19,"answerText":"I am unsure how to explain this concept."})
        failed.raise_for_status(); assert failed.json()["overall"] < 5
        path = client.get("/api/study-path", params={"topicId":10}); path.raise_for_status()
        steps = path.json()["steps"]; assert steps[-1]["id"] == 10 and len(steps) > 1
        dashboard = client.get("/api/dashboard"); dashboard.raise_for_status()
        assert dashboard.json()["summary"]["attempts"] == 3
        assert dashboard.json()["trend"]
        # A second user cannot read the first user's answer.
        other = client.post("/api/auth/register", json={"name":"Other Student","email":f"other-{suffix}@example.test","password":password})
        other.raise_for_status()
        client.headers["Authorization"] = "Bearer " + other.json()["token"]
        assert client.get(f'/api/attempts/{result["id"]}').status_code == 404
        print(f'PASS: register -> login -> typed ({result["scores"]["accuracy"]}/10) -> audio -> Trees foundations -> dashboard -> ownership')
        print("Speech transcript:", spoken["transcript"])
        print("Trees path:", " -> ".join(step["name"] for step in steps))


if __name__ == "__main__":
    main()
