package edu.skillcoach.service;

import java.util.Map;
import edu.skillcoach.repository.DashboardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final DashboardRepository repo;
    public DashboardService(DashboardRepository repo) { this.repo=repo; }
    @Transactional(readOnly=true)
    public Map<String,Object> get(long user) {
        var summary=new java.util.HashMap<>(repo.summary(user));
        var topics=repo.topics(user);
        summary.put("mastered_topics",topics.stream().filter(t->((Number)t.get("mastery")).doubleValue()>7.5).count());
        summary.put("total_topics",topics.size());
        return Map.of("summary",summary,"trend",repo.trend(user),"weakestTopics",repo.weakest(user),
            "subjects",repo.subjects(user),"topics",topics,"latestAttempts",repo.latest(user));
    }
}
