package edu.skillcoach.controller;

import java.util.*;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService service;
    public CatalogController(CatalogService service) { this.service=service; }
    @GetMapping("/subjects") public List<Subject> subjects() { return service.subjects(); }
    @GetMapping("/topics") public List<Topic> topics(@RequestParam(required=false) Long subjectId) { return service.topics(subjectId); }
    @GetMapping("/questions") public List<QuestionView> questions(@RequestParam(required=false) Long topicId) { return service.questions(topicId); }
    @GetMapping("/questions/{id}") public QuestionView question(@PathVariable long id) { return service.question(id); }
    @PostMapping("/subjects") public Map<String,Long> subject(@Valid @RequestBody SubjectInput x) { return Map.of("id",service.addSubject(x)); }
    @PutMapping("/subjects/{id}") public void subject(@PathVariable long id,@Valid @RequestBody SubjectInput x) { service.updateSubject(id,x); }
    @DeleteMapping("/subjects/{id}") public void subject(@PathVariable long id) { service.deleteSubject(id); }
    @PostMapping("/topics") public Map<String,Long> topic(@Valid @RequestBody TopicInput x) { return Map.of("id",service.addTopic(x)); }
    @PutMapping("/topics/{id}") public void topic(@PathVariable long id,@Valid @RequestBody TopicInput x) { service.updateTopic(id,x); }
    @DeleteMapping("/topics/{id}") public void topic(@PathVariable long id) { service.deleteTopic(id); }
    @PostMapping("/questions") public Map<String,Long> question(@Valid @RequestBody QuestionInput x) { return Map.of("id",service.addQuestion(x)); }
    @PutMapping("/questions/{id}") public void question(@PathVariable long id,@Valid @RequestBody QuestionInput x) { service.updateQuestion(id,x); }
    @DeleteMapping("/questions/{id}") public void deleteQuestion(@PathVariable long id) { service.deleteQuestion(id); }
}
