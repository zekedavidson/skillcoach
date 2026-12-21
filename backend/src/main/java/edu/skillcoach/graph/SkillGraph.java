package edu.skillcoach.graph;

import java.util.*;

/** Edge A -> B means A is a prerequisite of B. Deterministic insertion order. */
public class SkillGraph {
    private final Map<Long,List<Long>> outgoing=new LinkedHashMap<>();
    private final Map<Long,List<Long>> incoming=new LinkedHashMap<>();
    public void addTopic(long id) { outgoing.computeIfAbsent(id,k->new ArrayList<>()); incoming.computeIfAbsent(id,k->new ArrayList<>()); }
    public void addEdge(long from,long to) {
        if(!outgoing.containsKey(from)||!outgoing.containsKey(to)) throw new IllegalArgumentException("Unknown topic.");
        if(outgoing.get(from).contains(to)) return;
        outgoing.get(from).add(to); incoming.get(to).add(from);
        if(!isAcyclic()) {
            outgoing.get(from).remove(Long.valueOf(to)); incoming.get(to).remove(Long.valueOf(from));
            throw new IllegalArgumentException("This prerequisite would create a cycle.");
        }
    }
    public List<Long> topologicalOrder() {
        Map<Long,Integer> indegree=new HashMap<>(); var ready=new ArrayDeque<Long>();
        incoming.forEach((id,parents)->{indegree.put(id,parents.size()); if(parents.isEmpty()) ready.add(id);});
        var order=new ArrayList<Long>();
        while(!ready.isEmpty()) {
            long id=ready.remove(); order.add(id);
            for(long child:outgoing.get(id)) if(indegree.merge(child,-1,Integer::sum)==0) ready.add(child);
        }
        return order;
    }
    public boolean isAcyclic() { return topologicalOrder().size()==outgoing.size(); }
    public static boolean mastered(double score) { return score>7.5; }
    public static String status(double score) { return score<5?"weak":mastered(score)?"mastered":"learning"; }
    public boolean prerequisitesMastered(long topic,Map<Long,Double> mastery) {
        requireTopic(topic);
        return incoming.get(topic).stream().allMatch(id->mastered(mastery.getOrDefault(id,0.0)));
    }
    private void requireTopic(long topic) { if(!incoming.containsKey(topic)) throw new IllegalArgumentException("Unknown topic."); }
    private Set<Long> ancestors(long topic) {
        requireTopic(topic); var seen=new LinkedHashSet<Long>(); var queue=new ArrayDeque<Long>(incoming.get(topic));
        while(!queue.isEmpty()) {
            long id=queue.remove(); if(seen.add(id)) queue.addAll(incoming.get(id));
        }
        return seen;
    }
    public List<Long> findRootCauses(long topic,Map<Long,Double> mastery) {
        return ancestors(topic).stream().filter(id->!mastered(mastery.getOrDefault(id,0.0)))
            .filter(id->prerequisitesMastered(id,mastery)).toList();
    }
    public List<Long> studyPath(long topic,Map<Long,Double> mastery) {
        Set<Long> needed=ancestors(topic);
        needed.removeIf(id->mastered(mastery.getOrDefault(id,0.0))); needed.add(topic);
        return topologicalOrder().stream().filter(needed::contains).toList();
    }
    public OptionalLong weakestEligible(Map<Long,Double> mastery,Set<Long> topicsWithQuestions) {
        return outgoing.keySet().stream().filter(topicsWithQuestions::contains)
            .filter(id->prerequisitesMastered(id,mastery))
            .min(Comparator.<Long>comparingDouble(id->mastery.getOrDefault(id,0.0)).thenComparingLong(id->id))
            .map(OptionalLong::of).orElseGet(OptionalLong::empty);
    }
}
