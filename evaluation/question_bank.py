"""Read our committed SQL seed, keeping evaluation and the application references identical."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SQL_STRING = r"'((?:[^']|'')*)'"


def load_questions():
    seed = (ROOT / "database" / "seed.sql").read_text(encoding="utf-8")
    question_section = seed.split("INSERT INTO questions", 1)[1].split("INSERT INTO question_keywords", 1)[0]
    pattern = r"\((\d+),(\d+)," + SQL_STRING + "," + SQL_STRING + r"\)"
    bank = {int(q): {"topic_id": int(topic), "prompt": prompt.replace("''", "'"),
                     "reference_answer": reference.replace("''", "'"), "keywords": []}
            for q, topic, prompt, reference in re.findall(pattern, question_section)}
    keyword_section = seed.split("INSERT INTO question_keywords", 1)[1]
    for q, keyword in re.findall(r"\((\d+)," + SQL_STRING + r"\)", keyword_section):
        bank[int(q)]["keywords"].append(keyword.replace("''", "'"))
    if not bank or any(not 4 <= len(q["keywords"]) <= 6 for q in bank.values()):
        raise ValueError("Seed format changed or keywords are missing. Update question_bank.py's seed reader.")
    return bank
