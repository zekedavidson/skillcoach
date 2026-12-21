# Human grading protocol

Grade independently without seeing the automatic score. Use question IDs from
`database/seed.sql`. Replace the ten `sample_author` demonstration rows with about
60 real answers; these sample grades are illustrative, not collected research data.
Use anonymous grader IDs. Two graders should independently score a shared subset;
report agreement and resolve disagreements separately rather than silently averaging.

| Score | Technical accuracy | Clarity |
|---|---|---|
| 0 | Empty or entirely unrelated | No intelligible explanation |
| 1–2 | Core mechanism wrong; few relevant facts | Fragmented or extremely hard to follow |
| 3–4 | Some correct facts; major omissions/errors | Meaning is partly understandable; poor structure |
| 5–6 | Main idea correct; important details missing | Understandable but incomplete or wordy |
| 7–8 | Correct mechanism with minor omissions | Organized, complete sentences and a useful example |
| 9–10 | Accurate, complete, handles relevant distinctions | Precise, fluent, concise and easy to follow |

Grade substance, not the exact reference wording. Do not penalize a correct alternative
algorithm or example. Avoid rating accent or disability; judge intelligibility only.
Use half-point increments if needed, with the same convention for every answer.
Pass/fail for evaluation means technical accuracy ≥ 5. The dashboard's overall uses
0.7 × accuracy + 0.3 × clarity; topic mastery averages its most recent three overall scores.

For speech, save each consenting recording in `evaluation/audio` with an accurate
same-stem `.txt` transcript. Remove personal details from research datasets. WER
evaluation normalizes case and punctuation consistently across both texts.
