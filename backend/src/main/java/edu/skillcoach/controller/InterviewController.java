package edu.skillcoach.controller;

import edu.skillcoach.model.Models.*;
import edu.skillcoach.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/attempts")
public class InterviewController {
    private final InterviewService interviews;
    private final AudioService audio;
    public InterviewController(InterviewService interviews,AudioService audio) { this.interviews=interviews; this.audio=audio; }
    @PostMapping public AttemptResult typed(@RequestAttribute long userId,@Valid @RequestBody TypedAnswer x) { return interviews.typed(userId,x); }
    @PostMapping(value="/audio",consumes="multipart/form-data")
    public AttemptResult audio(@RequestAttribute long userId,@RequestParam @Positive long questionId,@RequestPart MultipartFile audio) {
        return this.audio.submit(userId,questionId,audio);
    }
    @GetMapping("/{id}") public AttemptResult get(@RequestAttribute long userId,@PathVariable long id) { return interviews.get(userId,id); }
}
