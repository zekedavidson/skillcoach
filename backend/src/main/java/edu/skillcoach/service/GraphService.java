package edu.skillcoach.service;

import java.util.*;
import java.util.stream.Collectors;
import edu.skillcoach.graph.SkillGraph;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GraphService {
    private final CatalogRepository catalog;
    private final AttemptRepository attempts;
    public GraphService(CatalogRepository catalog,AttemptRepository attempts) { this.catalog=catalog; this.attempts=attempts; }
    public SkillGraph graph() {
        var graph=new SkillGraph(); catalog.topics().forEach(t->graph.addTopic(t.id()));
        catalog.edges().forEach(e->graph.addEdge(e.prereqTopicId(),e.topicId())); return graph;
    }
    public List<Step> steps(List<Long> ids,Map<Long,Double> mastery) {
        var topics=catalog.topics().stream().collect(Collectors.toMap(Topic::id,t->t));
        var subjects=catalog.subjects().stream().collect(Collectors.toMap(Subject::id,Subject::name));
        return ids.stream().map(id->{var t=topics.get(id); double m=mastery.getOrDefault(id,0.0);
            return new Step(id,t.name(),subjects.get(t.subjectId()),m,SkillGraph.status(m));}).toList();
    }
    public Path path(long user,long topic) {
        if(catalog.topics().stream().noneMatch(t->t.id()==topic)) throw new ApiException(404,"Topic not found.");
        var mastery=attempts.mastery(user); var graph=graph();
        return new Path(topic,steps(graph.studyPath(topic,mastery),mastery),steps(graph.findRootCauses(topic,mastery),mastery));
    }
    public QuestionView next(long user,Long subjectId) {
        var graph=graph(); var mastery=attempts.mastery(user);
        var questions=catalog.questions(null);
        Set<Long> allowed=catalog.topics().stream().filter(t->subjectId==null||t.subjectId()==subjectId).map(Topic::id).collect(Collectors.toSet());
        Set<Long> withQuestions=questions.stream().map(QuestionView::topicId).filter(allowed::contains).collect(Collectors.toSet());
        var topic=graph.weakestEligible(mastery,withQuestions);
        if(topic.isEmpty()) throw new ApiException(409,"No eligible questions in this subject. Practice its prerequisites in your study path first.");
        var recent=attempts.recentQuestions(user);
        // Unseen in the last ten first; otherwise choose the least recently seen.
        return questions.stream().filter(q->q.topicId()==topic.getAsLong())
            .max(Comparator.<QuestionView>comparingInt(q->{int i=recent.indexOf(q.id());return i<0?Integer.MAX_VALUE:i;})
                .thenComparing(Comparator.comparingLong(QuestionView::id).reversed()))
            .orElseThrow(()->new ApiException(404,"No question available."));
    }
    @Transactional
    public void addEdge(EdgeInput x) {
        catalog.lockCatalog();
        try { graph().addEdge(x.prereqTopicId(),x.topicId()); }
        catch(IllegalArgumentException e) { throw new ApiException(400,e.getMessage()); }
        catalog.addEdge(x);
    }
}
