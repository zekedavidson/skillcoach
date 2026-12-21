-- Non-destructive before/after comparison. IGNORE INDEX models the no-index access path.
SET @user_id = 1;
EXPLAIN SELECT DATE(a.created_at) AS day,ROUND(AVG(0.7*s.accuracy+0.3*s.clarity),2) AS score FROM attempts a IGNORE INDEX (idx_attempt_user_created)
JOIN attempt_scores s ON s.attempt_id=a.id
WHERE a.user_id=@user_id AND a.created_at >= UTC_TIMESTAMP()-INTERVAL 30 DAY GROUP BY DATE(a.created_at) ORDER BY day;
EXPLAIN SELECT DATE(a.created_at) AS day,ROUND(AVG(0.7*s.accuracy+0.3*s.clarity),2) AS score FROM attempts a FORCE INDEX (idx_attempt_user_created)
JOIN attempt_scores s ON s.attempt_id=a.id
WHERE a.user_id=@user_id AND a.created_at >= UTC_TIMESTAMP()-INTERVAL 30 DAY GROUP BY DATE(a.created_at) ORDER BY day;
-- Actual optimizer choice (may prefer a table scan on a tiny/empty data set).
EXPLAIN SELECT DATE(a.created_at) AS day,ROUND(AVG(0.7*s.accuracy+0.3*s.clarity),2) AS score FROM attempts a
JOIN attempt_scores s ON s.attempt_id=a.id
WHERE a.user_id=@user_id AND a.created_at >= UTC_TIMESTAMP()-INTERVAL 30 DAY GROUP BY DATE(a.created_at) ORDER BY day;
