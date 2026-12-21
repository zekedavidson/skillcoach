import re
from dataclasses import dataclass
from typing import Protocol

import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

from .config import ACCURACY_WEIGHTS


class Embedder(Protocol):
    def encode(self, sentences, **kwargs): ...


def tokens(text: str) -> list[str]:
    words = re.findall(r"[a-z0-9]+", text.lower())
    # Deliberately small suffix stemmer; preserve short words and word order.
    def stem(word):
        for suffix in ("ingly", "ation", "ments", "ment", "ing", "ies", "ed", "es", "s"):
            if word.endswith(suffix) and len(word) - len(suffix) >= 3:
                return word[:-len(suffix)] + ("y" if suffix == "ies" else "")
        return word
    return [stem(word) for word in words]


def keyword_coverage(answer: str, keywords: list[str]) -> tuple[float, list[str]]:
    normalized = " " + " ".join(tokens(answer)) + " "
    missing = [k for k in keywords if " " + " ".join(tokens(k)) + " " not in normalized]
    return ((len(keywords) - len(missing)) / len(keywords) if keywords else 0.0, missing)


def tfidf_similarity(answer: str, reference: str) -> float:
    try:
        vectors = TfidfVectorizer(stop_words="english", ngram_range=(1, 2)).fit_transform([answer, reference])
        return float(cosine_similarity(vectors[0], vectors[1])[0, 0])
    except ValueError:  # empty vocabulary
        return 0.0


@dataclass
class Scorer:
    embedder: Embedder

    def features(self, answer: str, reference: str, keywords: list[str]):
        coverage, missing = keyword_coverage(answer, keywords)
        if not tokens(answer):
            return [0.0, 0.0, 0.0], missing
        vectors = np.asarray(self.embedder.encode([answer, reference], normalize_embeddings=True))
        embedding = float(np.clip(cosine_similarity(vectors[:1], vectors[1:2])[0, 0], 0, 1))
        return [coverage, tfidf_similarity(answer, reference), embedding], missing

    def score(self, answer: str, reference: str, keywords: list[str], duration_sec: float | None = None):
        if duration_sec is not None and (not np.isfinite(duration_sec) or duration_sec <= 0):
            raise ValueError("duration_sec must be positive and finite")
        features, missing = self.features(answer, reference, keywords)
        accuracy = round(10 * float(np.dot(ACCURACY_WEIGHTS, features)), 2)
        clarity, clarity_notes = clarity_score(answer, duration_sec)
        notes = []
        if missing:
            notes.append("Explain these ideas: " + ", ".join(missing) + ".")
        if features[0] < 0.6:
            notes.append("Define the main technical terms explicitly.")
        if features[1] < 0.35:
            notes.append("Connect your explanation to the mechanism asked about.")
        if features[2] < 0.5:
            notes.append("State how the concept works, then add a relevant example.")
        notes.extend(clarity_notes)
        if not notes:
            notes.append("Clear explanation. Test your understanding with a small example.")
        return {"accuracy": accuracy, "clarity": clarity, "missing_keywords": missing,
                "feedback": " ".join(notes),
                "sub_scores": dict(zip(("keyword", "tfidf", "embedding"), features))}


def clarity_score(answer: str, duration_sec: float | None = None) -> tuple[float, list[str]]:
    words = re.findall(r"\b[\w'-]+\b", answer)
    if not words:
        return 0.0, ["Give an answer in complete sentences."]
    sentences = [s for s in re.split(r"[.!?]+", answer) if s.strip()]
    average = len(words) / max(1, len(sentences))
    length = min(1.0, len(words) / 35)
    sentence = 1.0 if 8 <= average <= 28 else max(0.0, 1 - min(abs(average - 8), abs(average - 28)) / 28)
    fillers = len(re.findall(r"\b(?:um|uh|like|basically|you know)\b", answer.lower()))
    filler = max(0.0, 1 - 8 * fillers / len(words))
    components = [(length, 0.4), (sentence, 0.35), (filler, 0.25)]
    notes = []
    if length < 0.6:
        notes.append("Add a little detail and one concrete example.")
    if sentence < 0.7:
        notes.append("Use complete, shorter sentences to separate your ideas.")
    if filler < 0.7:
        notes.append("Pause instead of repeating filler words.")
    if duration_sec is not None:
        wpm = 60 * len(words) / duration_sec
        pace = 1.0 if 110 <= wpm <= 160 else max(0.0, 1 - min(abs(wpm - 110), abs(wpm - 160)) / 110)
        components = [(value, weight * 0.8) for value, weight in components] + [(pace, 0.2)]
        if pace < 0.7:
            notes.append("Aim for a steady speaking pace of 110–160 words per minute.")
    return round(10 * sum(value * weight for value, weight in components), 2), notes
