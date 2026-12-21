package edu.skillcoach.repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.*;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.service.ApiException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class CatalogRepository {
    private final JdbcTemplate db;
    public CatalogRepository(JdbcTemplate db) { this.db=db; }
    public List<Subject> subjects() {
        return db.query("SELECT id,name,description FROM subjects ORDER BY id",
            (r,n)->new Subject(r.getLong(1),r.getString(2),r.getString(3)));
    }
    public List<Topic> topics() {
        return db.query("SELECT id,subject_id,name,description FROM topics ORDER BY id",
            (r,n)->new Topic(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4)));
    }
    public List<Edge> edges() {
        return db.query("SELECT prereq_topic_id,topic_id FROM topic_prerequisites ORDER BY prereq_topic_id,topic_id",
            (r,n)->new Edge(r.getLong(1),r.getLong(2)));
    }
    public Question question(long id) {
        var rows = db.query("SELECT id,topic_id,prompt,reference_answer,difficulty FROM questions WHERE id=?",
            (r,n)->new Question(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),r.getString(5),List.of()),id);
        if(rows.isEmpty()) throw new ApiException(404,"Question not found.");
        var q=rows.getFirst();
        return new Question(q.id(),q.topicId(),q.prompt(),q.referenceAnswer(),q.difficulty(),
            db.queryForList("SELECT keyword FROM question_keywords WHERE question_id=? ORDER BY keyword",String.class,id));
    }
    public List<QuestionView> questions(Long topicId) {
        String sql="SELECT q.id,q.topic_id,t.name,s.name,q.prompt,q.difficulty FROM questions q JOIN topics t ON t.id=q.topic_id JOIN subjects s ON s.id=t.subject_id";
        return db.query(sql+(topicId==null?"":" WHERE q.topic_id=?")+" ORDER BY q.id",
            (r,n)->new QuestionView(r.getLong(1),r.getLong(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6)),
            topicId==null?new Object[]{}:new Object[]{topicId});
    }
    public QuestionView view(long id) {
        return questions(null).stream().filter(q->q.id()==id).findFirst().orElseThrow(()->new ApiException(404,"Question not found."));
    }
    private long insert(String sql, Object... args) {
        var key=new GeneratedKeyHolder();
        db.update(c->{ PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
            for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]); return p; },key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
    public long addSubject(SubjectInput x) { return insert("INSERT INTO subjects(name,description) VALUES (?,?)",x.name(),x.description()); }
    public int updateSubject(long id,SubjectInput x) { return db.update("UPDATE subjects SET name=?,description=? WHERE id=?",x.name(),x.description(),id); }
    public int deleteSubject(long id) { return db.update("DELETE FROM subjects WHERE id=?",id); }
    public long addTopic(TopicInput x) { return insert("INSERT INTO topics(subject_id,name,description) VALUES (?,?,?)",x.subjectId(),x.name(),x.description()); }
    public int updateTopic(long id,TopicInput x) { return db.update("UPDATE topics SET subject_id=?,name=?,description=? WHERE id=?",x.subjectId(),x.name(),x.description(),id); }
    public int deleteTopic(long id) { return db.update("DELETE FROM topics WHERE id=?",id); }
    public long addQuestion(QuestionInput x) { return insert("INSERT INTO questions(topic_id,prompt,reference_answer,difficulty) VALUES (?,?,?,?)",x.topicId(),x.prompt(),x.referenceAnswer(),x.difficulty()); }
    public int updateQuestion(long id,QuestionInput x) { return db.update("UPDATE questions SET topic_id=?,prompt=?,reference_answer=?,difficulty=? WHERE id=?",x.topicId(),x.prompt(),x.referenceAnswer(),x.difficulty(),id); }
    public void keywords(long id,List<String> words) {
        db.update("DELETE FROM question_keywords WHERE question_id=?",id);
        for(String word:words) db.update("INSERT INTO question_keywords(question_id,keyword) VALUES (?,?)",id,word);
    }
    public int deleteQuestion(long id) { return db.update("DELETE FROM questions WHERE id=?",id); }
    public void addEdge(EdgeInput x) { db.update("INSERT INTO topic_prerequisites(prereq_topic_id,topic_id) VALUES (?,?)",x.prereqTopicId(),x.topicId()); }
    public void lockCatalog() { db.queryForList("SELECT id FROM subjects ORDER BY id FOR UPDATE",Long.class); }
}
