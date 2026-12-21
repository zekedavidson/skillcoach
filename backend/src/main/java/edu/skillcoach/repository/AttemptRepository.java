package edu.skillcoach.repository;

import java.sql.Statement;
import java.util.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.service.ApiException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class AttemptRepository {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    public AttemptRepository(JdbcTemplate db,ObjectMapper mapper) { this.db=db; this.mapper=mapper; }
    public Map<Long,Double> mastery(long user) {
        Map<Long,Double> values=new HashMap<>();
        db.query("SELECT topic_id,mastery FROM user_topic_mastery WHERE user_id=?",r->{values.put(r.getLong(1),r.getDouble(2));},user);
        return values;
    }
    public List<Long> recentQuestions(long user) {
        return db.queryForList("SELECT question_id FROM attempts WHERE user_id=? ORDER BY created_at DESC,id DESC LIMIT 10",Long.class,user);
    }
    public long insert(long user,long question,Encrypted transcript,Encrypted audioPath,String source,Double duration) {
        var key=new GeneratedKeyHolder();
        db.update(c->{var p=c.prepareStatement("INSERT INTO attempts(user_id,question_id,transcript_cipher,transcript_iv,audio_path_cipher,audio_path_iv,source,duration_sec) VALUES (?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            p.setLong(1,user); p.setLong(2,question); p.setBytes(3,transcript.ciphertext()); p.setBytes(4,transcript.iv());
            p.setBytes(5,audioPath==null?null:audioPath.ciphertext()); p.setBytes(6,audioPath==null?null:audioPath.iv());
            p.setString(7,source); p.setObject(8,duration); return p;},key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
    public void scores(long id,Score score) {
        try {
            db.update("INSERT INTO attempt_scores(attempt_id,accuracy,clarity,missing_keywords,feedback) VALUES (?,?,?,?,?)",
                id,score.accuracy(),score.clarity(),mapper.writeValueAsString(score.missingKeywords()),score.feedback());
        } catch(JsonProcessingException e) { throw new IllegalStateException("Could not encode score metadata.",e); }
    }
    public List<Double> lastThree(long user,long topic) {
        return db.queryForList("SELECT ROUND(0.7*s.accuracy+0.3*s.clarity,2) FROM attempts a JOIN questions q ON q.id=a.question_id JOIN attempt_scores s ON s.attempt_id=a.id WHERE a.user_id=? AND q.topic_id=? ORDER BY a.created_at DESC,a.id DESC LIMIT 3",Double.class,user,topic);
    }
    public void updateMastery(long user,long topic,double value) {
        db.update("INSERT INTO user_topic_mastery(user_id,topic_id,mastery) VALUES (?,?,?) ON DUPLICATE KEY UPDATE mastery=?,updated_at=CURRENT_TIMESTAMP(6)",user,topic,value,value);
    }
    public StoredAttempt get(long user,long id) {
        var rows=db.query("SELECT a.*,s.accuracy,s.clarity,s.missing_keywords,s.feedback FROM attempts a JOIN attempt_scores s ON s.attempt_id=a.id WHERE a.id=? AND a.user_id=?",(r,n)->{
            try {
                List<String> words=mapper.readValue(r.getString("missing_keywords"),mapper.getTypeFactory().constructCollectionType(List.class,String.class));
                return new StoredAttempt(r.getLong("id"),r.getLong("question_id"),r.getBytes("transcript_cipher"),r.getBytes("transcript_iv"),r.getString("source"),(Double)r.getObject("duration_sec"),r.getTimestamp("created_at").toInstant(),new Score(r.getDouble("accuracy"),r.getDouble("clarity"),words,r.getString("feedback")));
            } catch(JsonProcessingException e) { throw new IllegalStateException("Invalid stored score metadata.",e); }
        },id,user);
        if(rows.isEmpty()) throw new ApiException(404,"Attempt not found.");
        return rows.getFirst();
    }
}
