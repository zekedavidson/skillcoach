-- Set @user_id to an existing user. All five queries are scoped to that user.
SET @user_id = 1;
-- 1. Score trend (the same indexed range used by DashboardRepository).
SELECT DATE(a.created_at) AS day, ROUND(AVG(0.7*s.accuracy+0.3*s.clarity),2) AS score
FROM attempts a JOIN attempt_scores s ON s.attempt_id=a.id
WHERE a.user_id=@user_id AND a.created_at >= UTC_TIMESTAMP() - INTERVAL 30 DAY
GROUP BY DATE(a.created_at) ORDER BY day;
-- 2. Weakest practiced topics, based on the last three scores.
SELECT t.id,t.name,m.mastery FROM user_topic_mastery m JOIN topics t ON t.id=m.topic_id
WHERE m.user_id=@user_id ORDER BY m.mastery,t.id LIMIT 5;
-- 3. Attempts per subject, including zero counts.
SELECT s.id,s.name,COUNT(v.id) AS attempts FROM subjects s
LEFT JOIN v_scored_attempts v ON v.subject_id=s.id AND v.user_id=@user_id
GROUP BY s.id,s.name ORDER BY s.id;
-- 4. Historical average per topic (distinct from rolling mastery).
SELECT t.id,t.name,ROUND(AVG(v.overall),2) AS average_score,COUNT(v.id) AS attempts
FROM topics t LEFT JOIN v_scored_attempts v ON v.topic_id=t.id AND v.user_id=@user_id
GROUP BY t.id,t.name ORDER BY t.id;
-- 5. Latest attempt per topic (ROW_NUMBER inside the view).
SELECT * FROM v_latest_topic_attempt WHERE user_id=@user_id ORDER BY created_at DESC;
