CREATE OR REPLACE VIEW v_scored_attempts AS
SELECT a.id, a.user_id, a.question_id, q.topic_id, t.subject_id, a.created_at,
       s.accuracy, s.clarity, ROUND(0.7*s.accuracy + 0.3*s.clarity, 2) AS overall
FROM attempts a JOIN attempt_scores s ON s.attempt_id=a.id
JOIN questions q ON q.id=a.question_id JOIN topics t ON t.id=q.topic_id;

CREATE OR REPLACE VIEW v_latest_topic_attempt AS
SELECT ranked.* FROM (
  SELECT v.*, ROW_NUMBER() OVER (PARTITION BY user_id, topic_id ORDER BY created_at DESC,id DESC) AS rn
  FROM v_scored_attempts v
) ranked WHERE ranked.rn=1;
