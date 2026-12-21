package edu.skillcoach.service;

import java.util.List;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.repository.CatalogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {
    private final CatalogRepository repo;
    public CatalogService(CatalogRepository repo) { this.repo=repo; }
    public List<Subject> subjects() { return repo.subjects(); }
    public List<Topic> topics(Long subjectId) { return repo.topics().stream().filter(t->subjectId==null||t.subjectId()==subjectId).toList(); }
    public List<QuestionView> questions(Long topicId) { return repo.questions(topicId); }
    public QuestionView question(long id) { return repo.view(id); }
    private void exists(int count) { if(count==0) throw new ApiException(404,"Record not found."); }
    @Transactional public long addSubject(SubjectInput x) { return repo.addSubject(x); }
    @Transactional public void updateSubject(long id,SubjectInput x) { exists(repo.updateSubject(id,x)); }
    @Transactional public void deleteSubject(long id) { exists(repo.deleteSubject(id)); }
    @Transactional public long addTopic(TopicInput x) { return repo.addTopic(x); }
    @Transactional public void updateTopic(long id,TopicInput x) { exists(repo.updateTopic(id,x)); }
    @Transactional public void deleteTopic(long id) { exists(repo.deleteTopic(id)); }
    @Transactional public long addQuestion(QuestionInput x) { long id=repo.addQuestion(x); repo.keywords(id,x.keywords()); return id; }
    @Transactional public void updateQuestion(long id,QuestionInput x) { exists(repo.updateQuestion(id,x)); repo.keywords(id,x.keywords()); }
    @Transactional public void deleteQuestion(long id) { exists(repo.deleteQuestion(id)); }
}
