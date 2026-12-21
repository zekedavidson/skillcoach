package edu.skillcoach.controller;

import edu.skillcoach.model.Models.*;
import edu.skillcoach.service.GraphService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class GraphController {
    private final GraphService graph;
    public GraphController(GraphService graph) { this.graph=graph; }
    @GetMapping("/study-path") public Path path(@RequestAttribute long userId,@RequestParam long topicId) { return graph.path(userId,topicId); }
    @GetMapping("/questions/next") public QuestionView next(@RequestAttribute long userId,@RequestParam(required=false) Long subjectId) { return graph.next(userId,subjectId); }
    @PostMapping("/topic-prerequisites") public void add(@Valid @RequestBody EdgeInput x) { graph.addEdge(x); }
}
