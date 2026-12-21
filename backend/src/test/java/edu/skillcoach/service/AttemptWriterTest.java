package edu.skillcoach.service;

import java.util.List;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.repository.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AttemptWriterTest {
    @Test void rollingMasteryUsesLastThreeAndLocksUserFirst() {
        var repo=mock(AttemptRepository.class); var users=mock(UserRepository.class);
        var q=new Question(1,2,"q","ref","beginner",List.of());
        var e=new Encrypted(new byte[20],new byte[12]); var score=new Score(8,6,List.of(),"Good");
        when(repo.insert(1,1,e,null,"typed",null)).thenReturn(9L);
        when(repo.lastThree(1,2)).thenReturn(List.of(7.4,6.0,4.6));
        assertEquals(9,new AttemptWriter(repo,users).save(1,q,e,null,"typed",null,score));
        var order=inOrder(users,repo); order.verify(users).lock(1);
        order.verify(repo).insert(1,1,e,null,"typed",null); order.verify(repo).scores(9,score);
        order.verify(repo).lastThree(1,2); order.verify(repo).updateMastery(1,2,6.0);
    }
    @Test void overallWeightsAreCorrect() { assertEquals(7.4,new Score(8,6,List.of(),"").overall()); }
}
