"""Reproducible academic evaluation; run with the project's Python 3.11 venv."""
import argparse
import json
import sys
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
import pandas as pd
from scipy.stats import pearsonr, spearmanr
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import confusion_matrix, mean_absolute_error
from sklearn.model_selection import train_test_split

from question_bank import load_questions, ROOT

sys.path.insert(0, str(ROOT / "ml-service"))
from app.scoring import Scorer
from app.config import EMBEDDING_MODEL

HERE = Path(__file__).resolve().parent


def metrics(human, predicted):
    human, predicted = np.asarray(human, dtype=float), np.asarray(predicted, dtype=float)
    variable = len(human) > 1 and np.ptp(human) > 0 and np.ptp(predicted) > 0
    return {"MAE": float(mean_absolute_error(human, predicted)),
            "Pearson r": float(pearsonr(human, predicted).statistic) if variable else np.nan,
            "Spearman ρ": float(spearmanr(human, predicted).statistic) if variable else np.nan}


def table(rows):
    columns = ["Method", "MAE", "Pearson r", "Spearman ρ"]
    lines = ["| " + " | ".join(columns) + " |", "|---|---:|---:|---:|"]
    for name, values in rows:
        formatted = [f"{values[col]:.3f}" if np.isfinite(values[col]) else "N/A" for col in columns[1:]]
        lines.append("| " + " | ".join([name, *formatted]) + " |")
    return "\n".join(lines)


def validate_dataset(frame, bank):
    required = {"question_id", "answer_text", "human_accuracy", "human_clarity", "grader"}
    if not required.issubset(frame.columns):
        raise ValueError("Dataset must have columns: " + ", ".join(sorted(required)))
    if len(frame) < 4:
        raise ValueError("At least four graded rows are required.")
    for column in ["human_accuracy", "human_clarity"]:
        frame[column] = pd.to_numeric(frame[column], errors="raise")
        if not frame[column].between(0, 10).all():
            raise ValueError(f"{column} must be in [0, 10].")
    if not frame.question_id.isin(bank).all():
        raise ValueError("A question_id does not exist in database/seed.sql.")
    if frame.grader.isna().any() or frame.grader.astype(str).str.strip().eq("").any():
        raise ValueError("Every row needs a grader identifier.")
    frame["answer_text"] = frame.answer_text.fillna("").astype(str)
    return frame


def evaluate_audio(audio_dir, output):
    from jiwer import wer, process_words
    paths = sorted(p for p in audio_dir.glob("*") if p.suffix.lower() in {".wav", ".webm", ".ogg", ".mp3", ".m4a"})
    if not paths:
        return "No recordings supplied. RQ3 was not run; no WER is claimed. Add audio and matching same-stem .txt transcripts under evaluation/audio."
    from faster_whisper import WhisperModel
    model = WhisperModel("base", device="cpu", compute_type="int8")
    references, hypotheses = [], []
    audio_rows = []
    import re
    normalize = lambda text: " ".join(re.findall(r"\b\w+\b", text.lower()))
    for path in paths:
        reference_file = path.with_suffix(".txt")
        if not reference_file.exists():
            raise ValueError(f"Missing reference transcript: {reference_file}")
        segments, info = model.transcribe(str(path), language="en", vad_filter=True, condition_on_previous_text=False)
        hypothesis = normalize(" ".join(segment.text.strip() for segment in segments))
        reference = normalize(reference_file.read_text(encoding="utf-8"))
        if not reference:
            raise ValueError(f"Empty reference transcript: {reference_file}")
        references.append(reference); hypotheses.append(hypothesis)
        audio_rows.append({"recording": path.name, "duration_sec": info.duration, "wer": wer(reference, hypothesis)})
    pd.DataFrame(audio_rows).to_csv(output / "audio_metrics.csv", index=False)
    result = process_words(references, hypotheses)
    return (f"Recordings: {len(paths)}. Corpus WER: **{result.wer:.3f}**. "
            f"Substitutions: {result.substitutions}; deletions: {result.deletions}; insertions: {result.insertions}. "
            "Text is lowercased and punctuation is removed; English CPU/int8 Whisper base is used.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--dataset", type=Path, default=HERE / "dataset_template.csv")
    parser.add_argument("--output", type=Path, default=HERE / "results")
    parser.add_argument("--audio-dir", type=Path, default=HERE / "audio")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    bank = load_questions()
    frame = validate_dataset(pd.read_csv(args.dataset), bank)
    from sentence_transformers import SentenceTransformer
    scorer = Scorer(SentenceTransformer(EMBEDDING_MODEL, device="cpu"))
    results = [scorer.score(row.answer_text, bank[int(row.question_id)]["reference_answer"], bank[int(row.question_id)]["keywords"])
               for row in frame.itertuples()]
    features = np.array([[result["sub_scores"][key] for key in ["keyword", "tfidf", "embedding"]] for result in results])
    frame["auto_accuracy"] = [r["accuracy"] for r in results]
    frame["auto_clarity"] = [r["clarity"] for r in results]
    frame["baseline_accuracy"] = 10 * features[:, 0]
    frame["human_overall"] = .7 * frame.human_accuracy + .3 * frame.human_clarity
    frame["auto_overall"] = .7 * frame.auto_accuracy + .3 * frame.auto_clarity

    rq1 = table([(label, metrics(frame[human], frame[auto])) for label, human, auto in
                 [("Accuracy", "human_accuracy", "auto_accuracy"), ("Clarity", "human_clarity", "auto_clarity"),
                  ("Overall", "human_overall", "auto_overall")]])
    labels = (frame.human_accuracy >= 5).astype(int).to_numpy()
    indices = np.arange(len(frame))
    counts = np.bincount(labels, minlength=2)
    can_stratify = counts.min() >= 2
    train, test = train_test_split(indices, test_size=.3, random_state=42, stratify=labels if can_stratify else None)
    comparison = [("Keywords baseline", metrics(frame.human_accuracy.iloc[test], frame.baseline_accuracy.iloc[test])),
                  ("Proposed 0.4 / 0.2 / 0.4", metrics(frame.human_accuracy.iloc[test], frame.auto_accuracy.iloc[test]))]
    confusion = []
    for label, column in [("Keywords baseline", "baseline_accuracy"), ("Proposed", "auto_accuracy")]:
        matrix = confusion_matrix(labels[test], (frame[column].iloc[test] >= 5).astype(int), labels=[0, 1])
        confusion.append(f"{label}: `[[TN={matrix[0,0]}, FP={matrix[0,1]}], [FN={matrix[1,0]}, TP={matrix[1,1]}]]`.")
    learned_note = "Learned model skipped: the training set has only one pass/fail class."
    if len(np.unique(labels[train])) == 2:
        model = LogisticRegression(random_state=42, max_iter=1000).fit(features[train], labels[train])
        probabilities = model.predict_proba(features[test])[:, 1]
        comparison.append(("Learned logistic probability × 10", metrics(frame.human_accuracy.iloc[test], probabilities * 10)))
        matrix = confusion_matrix(labels[test], probabilities >= .5, labels=[0, 1])
        confusion.append(f"Learned: `[[TN={matrix[0,0]}, FP={matrix[0,1]}], [FN={matrix[1,0]}, TP={matrix[1,1]}]]`.")
        coefficients = {"features": ["keyword", "tfidf", "embedding"], "coefficients": model.coef_[0].tolist(),
                        "intercept": float(model.intercept_[0]), "train_rows": train.tolist(), "test_rows": test.tolist(), "seed": 42}
        (args.output / "learned_weights.json").write_text(json.dumps(coefficients, indent=2), encoding="utf-8")
        learned_note = ("Logistic regression learns pass/fail from the three sub-scores using training rows only. "
                        f"Coefficients: {np.round(model.coef_[0], 4).tolist()}; intercept: {model.intercept_[0]:.4f}. "
                        "These are log-odds coefficients, not normalized mixture weights. Probability × 10 is shown for comparison; it is not an ordinal-score regressor.")
    frame["split"] = ["train" if i in train else "test" for i in indices]
    frame.to_csv(args.output / "predictions.csv", index=False)
    plt.rcParams.update({"font.family": "DejaVu Sans", "axes.spines.top": False, "axes.spines.right": False})
    fig, axes = plt.subplots(1, 2, figsize=(10, 4), layout="constrained")
    for ax, human, auto, title in [(axes[0], "human_accuracy", "auto_accuracy", "Technical accuracy"), (axes[1], "human_clarity", "auto_clarity", "Clarity")]:
        ax.scatter(frame[human], frame[auto], color="#386044", alpha=.75)
        ax.plot([0, 10], [0, 10], "--", color="#9ba98e", linewidth=1)
        ax.set(xlabel="Human score", ylabel="Automatic score", title=title, xlim=(-.3, 10.3), ylim=(-.3, 10.3))
    fig.savefig(args.output / "auto_vs_human.png", dpi=160); plt.close(fig)
    fig, ax = plt.subplots(figsize=(8, 4), layout="constrained")
    ax.bar([row[0].replace(" / ", "/") for row in comparison], [row[1]["MAE"] for row in comparison], color=["#b3bba1", "#386044", "#c4a06c"][:len(comparison)])
    ax.set(ylabel="Accuracy MAE (lower is better)", title="Same held-out 30%: baseline vs proposed vs learned")
    ax.tick_params(axis="x", labelsize=8)
    fig.savefig(args.output / "method_comparison.png", dpi=160); plt.close(fig)
    rq3 = evaluate_audio(args.audio_dir, args.output)
    sample = frame.grader.eq("sample_author").any()
    confusion_text = "\n\n".join(confusion)
    report = f"""# SkillCoach evaluation

Dataset: `{args.dataset.name}`; rows: {len(frame)}; graders: {frame.grader.nunique()}. Seed: 42.
{"**Illustrative sample data, with author-assigned demonstration grades; these are not research findings.**" if sample else "Human grades are supplied by the dataset's graders."}

## RQ1 — agreement with human grades (all supplied rows)

{rq1}

## RQ2 — baseline, proposed and learned model

70/30 train/test split: {len(train)} training, {len(test)} test rows. Stratified by human pass/fail: {can_stratify}.
All methods below are evaluated on the same held-out test rows. Pass means technical accuracy ≥ 5.

{table(comparison)}

{confusion_text}

{learned_note}

## RQ3 — speech recognition

{rq3}

## Limitations

- Ten synthetic demonstration rows are only a script check. Collect roughly 60 independently graded answers before drawing conclusions.
- The example includes exact reference answers and repeated question IDs. A row split can share questions across train/test; use a grouped or unseen-question holdout for stronger research claims.
- Human clarity is subjective. Report inter-rater agreement on multiply graded answers. Do not treat grader duplicates as independent students.
- Similarity and keyword presence can reward copied text or miss negation and factual errors. This scorer is a formative heuristic, not a correctness oracle.
- The clarity heuristic uses length, sentence size, fillers and speech pace; it does not measure reasoning quality or speaker ability.
- Logistic regression optimizes binary pass/fail, not ordinal accuracy; probability-derived MAE is descriptive only. The learned coefficients never change the app defaults.
- Pearson and Spearman are N/A for constant scores. Small held-out sets produce unstable correlations.
- WER requires real recordings and reference transcripts. Synthetic speech cannot establish robustness across accents, noise or microphones.
- All scores and plotted results use local MiniLM inference; no paid AI API or substituted embedding model is used.
"""
    (args.output / "results.md").write_text(report, encoding="utf-8")
    print(f"Wrote report, predictions and two charts to {args.output}")


if __name__ == "__main__":
    main()
