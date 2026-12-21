# From interview log to 3NF

UNF: `InterviewLog(user_name, email, password, subject, topic, prerequisites[],
questions[{prompt, reference, keywords[]}], attempts[{answer, audio, scores[]}])`.
Repeated groups prevent atomic updates and cause duplication of identity and reference data.

1NF: separate each repeating question, prerequisite, keyword and attempt into atomic rows.
A wide log with `(user_id, question_id, attempt_time, keyword)` as a candidate key is now
atomic, but repeats user, question and subject facts on every attempt/keyword combination.

2NF: remove attributes dependent on only part of the composite key. Users own their
email and password hash; questions own prompts/references; attempts have a surrogate
`id`; question_keywords has key `(question_id, keyword)`; prerequisite edges use
`(prereq_topic_id, topic_id)`. Scores depend on one attempt and occupy a 1:1 table.

3NF: remove transitive dependencies: `question → topic → subject`. Subject names
belong to subjects, topic names/descriptions to topics, question facts to questions.
The final nine tables are users, subjects, topics, topic_prerequisites, questions,
question_keywords, attempts, attempt_scores and user_topic_mastery. Each non-key
attribute depends on a key, the whole key, and no non-key attribute within its relation.
`user_topic_mastery` is a deliberate materialized aggregate of the last three overall
scores, updated in the same transaction as an attempt; status is derived, not stored.
Overall is derived as `0.7*accuracy + 0.3*clarity`, not duplicated in attempt_scores.
Encrypted path bytes/IV pairs and transcript bytes/IV pairs are atomic storage values.

## Index experiment

`attempts(user_id, created_at)` supports per-user recent range scans and time ordering.
`database/explain.sql` contains a no-index access path, an indexed path and the unhinted
optimizer choice. `scripts/database.ps1 -Explain` captures genuine EXPLAIN output to
`evaluation/results/explain.txt`. Run after collecting representative attempts; on an empty
or tiny table MySQL can reasonably choose a scan. Refresh with `ANALYZE TABLE attempts`.

## Measured EXPLAIN — MySQL 8.0.41, 21 December 2026

The exact score-trend aggregation was run against four real smoke/browser attempts.
`IGNORE INDEX` models the pre-index path without removing the FK-supporting index;
`FORCE INDEX` shows the indexed path. The third plan uses no hints and also chose the index.
These are actual measured optimizer rows from `evaluation/results/explain.txt`:

| Access path | table | type | key | key_len | rows | filtered | Extra |
|---|---|---|---|---|---:|---:|---|
| Before (IGNORE INDEX) | a | ALL | NULL | NULL | 4 | 25.00 | Using where; Using temporary; Using filesort |
| After (FORCE INDEX) | a | range | idx_attempt_user_created | 15 | 3 | 100.00 | Using where; Using index; Using temporary; Using filesort |
| After (no hints) | a | range | idx_attempt_user_created | 15 | 3 | 100.00 | Using where; Using index; Using temporary; Using filesort |
| All three, scores join | s | eq_ref | PRIMARY | 8 | 1 | 100.00 | NULL |

The grouping by `DATE(created_at)` still requires temporary grouping/sorting; the
index improves the user/date-range access path. Four rows are insufficient for a
performance conclusion. Re-run the script on a representative dataset and compare
execution time as well as plans. Spring initializes every connection to UTC so
stored TIMESTAMPs, JDBC Instants and 30-day trend boundaries agree.
