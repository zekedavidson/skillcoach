package edu.skillcoach.graph;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkillGraphTest {
    private SkillGraph graph() {
        var g=new SkillGraph(); for(long id=1;id<=6;id++) g.addTopic(id);
        g.addEdge(1,2); g.addEdge(2,3); g.addEdge(3,4); g.addEdge(2,5); g.addEdge(5,6); g.addEdge(4,6); return g;
    }
    @Test void rejectsCycleAndRollsBackEdge() {
        var g=graph(); assertThrows(IllegalArgumentException.class,()->g.addEdge(6,1)); assertTrue(g.isAcyclic());
    }
    @Test void rootCausesAtDepthOneAndTwo() {
        var g=graph(); var m=Map.of(1L,9.0,2L,9.0,3L,9.0,4L,3.0,5L,3.0);
        assertEquals(Set.of(4L,5L),new HashSet<>(g.findRootCauses(6,m)));
        assertEquals(List.of(2L),g.findRootCauses(4,Map.of(1L,9.0)));
    }
    @Test void pathIsTopologicalAndExcludesMasteredAncestors() {
        var g=graph(); var path=g.studyPath(6,Map.of(1L,9.0,2L,9.0));
        assertEquals(Set.of(3L,4L,5L,6L),new HashSet<>(path));
        assertTrue(path.indexOf(3L)<path.indexOf(4L)); assertTrue(path.indexOf(4L)<path.indexOf(6L));
        assertTrue(path.indexOf(5L)<path.indexOf(6L));
    }
    @Test void allMasteredStillOffersPractice() {
        var g=graph(); var m=new HashMap<Long,Double>(); for(long i=1;i<=6;i++)m.put(i,9.0);
        assertTrue(g.findRootCauses(6,m).isEmpty()); assertEquals(List.of(6L),g.studyPath(6,m));
        assertEquals(1,g.weakestEligible(m,Set.of(1L,2L,3L,4L,5L,6L)).orElseThrow());
    }
    @Test void boundariesAndNoEligibleQuestions() {
        assertEquals("weak",SkillGraph.status(4.99)); assertEquals("learning",SkillGraph.status(5));
        assertEquals("learning",SkillGraph.status(7.5)); assertEquals("mastered",SkillGraph.status(7.51));
        assertTrue(graph().weakestEligible(Map.of(),Set.of(6L)).isEmpty());
    }
}
