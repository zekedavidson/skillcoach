package edu.skillcoach.service;

import edu.skillcoach.model.Models.*;
import edu.skillcoach.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttemptWriter {
    private final AttemptRepository attempts;
    private final UserRepository users;
    public AttemptWriter(AttemptRepository attempts,UserRepository users) { this.attempts=attempts; this.users=users; }
    @Transactional
    public long save(long user,Question q,Encrypted transcript,Encrypted audioPath,String source,Double duration,Score score) {
        users.lock(user);
        long id=attempts.insert(user,q.id(),transcript,audioPath,source,duration);
        attempts.scores(id,score);
        double average=attempts.lastThree(user,q.topicId()).stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        attempts.updateMastery(user,q.topicId(),average);
        return id;
    }
}
