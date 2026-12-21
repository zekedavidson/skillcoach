package edu.skillcoach.repository;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardRepository {
    private final JdbcTemplate db;
    public DashboardRepository(JdbcTemplate db) { this.db=db; }
    public Map<String,Object> summary(long user) {
        return db.queryForMap("SELECT COUNT(*) AS attempts,COALESCE(ROUND(AVG(0.7*s.accuracy+0.3*s.clarity),2),0) AS average_score,COUNT(DISTINCT q.topic_id) AS practiced_topics FROM attempts a JOIN attempt_scores s ON s.attempt_id=a.id JOIN questions q ON q.id=a.question_id WHERE a.user_id=?",user);
    }
    public List<Map<String,Object>> trend(long user) {
        return db.queryForList("SELECT DATE(a.created_at) AS day,ROUND(AVG(0.7*s.accuracy+0.3*s.clarity),2) AS score FROM attempts a JOIN attempt_scores s ON s.attempt_id=a.id WHERE a.user_id=? AND a.created_at>=UTC_TIMESTAMP()-INTERVAL 30 DAY GROUP BY DATE(a.created_at) ORDER BY day",user);
    }
    public List<Map<String,Object>> weakest(long user) {
        return db.queryForList("SELECT t.id,t.name,s.name AS subject,m.mastery FROM user_topic_mastery m JOIN topics t ON t.id=m.topic_id JOIN subjects s ON s.id=t.subject_id WHERE m.user_id=? ORDER BY m.mastery,t.id LIMIT 5",user);
    }
    public List<Map<String,Object>> subjects(long user) {
        return db.queryForList("SELECT s.id,s.name,COUNT(v.id) AS attempts FROM subjects s LEFT JOIN v_scored_attempts v ON v.subject_id=s.id AND v.user_id=? GROUP BY s.id,s.name ORDER BY s.id",user);
    }
    public List<Map<String,Object>> topics(long user) {
        return db.queryForList("SELECT t.id,t.subject_id,t.name,ROUND(AVG(v.overall),2) AS average_score,COUNT(v.id) AS attempts,COALESCE(MAX(m.mastery),0) AS mastery FROM topics t LEFT JOIN v_scored_attempts v ON v.topic_id=t.id AND v.user_id=? LEFT JOIN user_topic_mastery m ON m.topic_id=t.id AND m.user_id=? GROUP BY t.id,t.subject_id,t.name ORDER BY t.id",user,user);
    }
    public List<Map<String,Object>> latest(long user) {
        return db.queryForList("SELECT v.id,v.topic_id,t.name AS topic,s.name AS subject,v.overall,v.accuracy,v.clarity,v.created_at FROM v_latest_topic_attempt v JOIN topics t ON t.id=v.topic_id JOIN subjects s ON s.id=t.subject_id WHERE v.user_id=? ORDER BY v.created_at DESC,v.id DESC LIMIT 10",user);
    }
}
