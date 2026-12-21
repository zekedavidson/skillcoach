package edu.skillcoach.model;

import java.time.Instant;
import java.util.List;
import jakarta.validation.constraints.*;

public final class Models {
    private Models() { }
    public record Subject(long id, String name, String description) { }
    public record Topic(long id, long subjectId, String name, String description) { }
    public record Edge(long prereqTopicId, long topicId) { }
    public record Question(long id, long topicId, String prompt, String referenceAnswer,
                           String difficulty, List<String> keywords) { }
    public record QuestionView(long id, long topicId, String topicName, String subjectName,
                               String prompt, String difficulty) { }
    public record User(long id, String name, String email, String passwordHash) { }
    public record Register(@NotBlank @Size(max=80) String name,
                           @NotBlank @Email @Size(max=254) String email,
                           @NotBlank @Size(min=10,max=72) String password) { }
    public record Login(@NotBlank @Email String email, @NotBlank String password) { }
    public record Auth(String token, String name, long userId, int expiresIn) { }
    public record TypedAnswer(@Positive long questionId,
                              @NotBlank @Size(max=12000) String answerText,
                              @Positive @Max(7200) Double durationSec) { }
    public record Score(double accuracy, double clarity, List<String> missingKeywords, String feedback) {
        public double overall() { return Math.round((.7*accuracy+.3*clarity)*100.0)/100.0; }
    }
    public record Step(long id, String name, String subjectName, double mastery, String status) { }
    public record Path(long topicId, List<Step> steps, List<Step> rootCauses) { }
    public record AttemptResult(long id, QuestionView question, String transcript,
                                String source, Double durationSec, Instant createdAt,
                                Score scores, double overall, List<Step> rootCauses) { }
    public record StoredAttempt(long id, long questionId, byte[] transcriptCipher, byte[] transcriptIv,
                                 String source, Double durationSec, Instant createdAt, Score scores) { }
    public record Encrypted(byte[] ciphertext, byte[] iv) { }
    public record SubjectInput(@NotBlank @Size(max=80) String name,
                               @NotBlank @Size(max=300) String description) { }
    public record TopicInput(@Positive long subjectId, @NotBlank @Size(max=100) String name,
                             @NotBlank @Size(max=500) String description) { }
    public record QuestionInput(@Positive long topicId, @NotBlank @Size(max=4000) String prompt,
                                @NotBlank @Size(max=8000) String referenceAnswer,
                                @Pattern(regexp="beginner|intermediate|advanced") @NotNull String difficulty,
                                @NotNull @Size(min=4,max=6) List<@NotBlank @Size(max=100) String> keywords) { }
    public record EdgeInput(@Positive long prereqTopicId, @Positive long topicId) { }
}
