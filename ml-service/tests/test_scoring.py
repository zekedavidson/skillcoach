import numpy as np
import pytest
from app.scoring import Scorer, clarity_score, keyword_coverage


class DeterministicEmbedder:
    """Unit-test double, never selected by the running service."""
    def encode(self, sentences, **kwargs):
        return np.array([[float("array" in s.lower()), float("index" in s.lower()),
                          float("fixed" in s.lower()), float("pizza" in s.lower())] for s in sentences])


REFERENCE = "An array stores a fixed number of elements of one type. An index accesses each element, starting at zero. Its length cannot change after creation."
KEYWORDS = ["array", "fixed", "elements", "index", "length"]


@pytest.fixture
def scorer():
    return Scorer(DeterministicEmbedder())


def test_perfect(scorer):
    result = scorer.score(REFERENCE, REFERENCE, KEYWORDS)
    assert result["accuracy"] == 10
    assert result["clarity"] >= 7
    assert result["missing_keywords"] == []


def test_partial(scorer):
    result = scorer.score("An array stores elements.", REFERENCE, KEYWORDS)
    assert 0 < result["accuracy"] < 8
    assert "index" in result["missing_keywords"]
    assert result["feedback"]


@pytest.mark.parametrize("answer", ["", "   ", "Pizza is delicious today."])
def test_empty_and_irrelevant(scorer, answer):
    result = scorer.score(answer, REFERENCE, KEYWORDS)
    assert result["accuracy"] < 2
    if not answer.strip():
        assert result["clarity"] == 0


def test_stemming_case_and_word_boundaries():
    assert keyword_coverage("ARRAYS and indexes", ["array", "index"])[0] == 1
    assert keyword_coverage("classical", ["class"])[0] == 0
    assert keyword_coverage("group by value", ["GROUP BY"])[0] == 1


def test_filler_and_pace_penalty():
    text = "This is a complete answer explaining a concept with a concrete example and useful details. " * 3
    good, _ = clarity_score(text, 22)
    bad, notes = clarity_score(text + " um uh basically you know " * 10, 4)
    assert good > bad
    assert notes


def test_duration_validation(scorer):
    with pytest.raises(ValueError):
        scorer.score(REFERENCE, REFERENCE, KEYWORDS, 0)
