package edu.skillcoach.client;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.service.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MlClient {
    private final HttpClient http=HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(Duration.ofSeconds(5)).build();
    private final String base;
    private final ObjectMapper mapper;
    public MlClient(@Value("${app.ml-url}") String base,ObjectMapper mapper) {
        URI uri=URI.create(base);
        if(!"http".equals(uri.getScheme()) || !java.util.Set.of("127.0.0.1","localhost","[::1]").contains(uri.getHost()))
            throw new IllegalArgumentException("ML_SERVICE_URL must use HTTP on loopback.");
        this.base=base.replaceAll("/+$",""); this.mapper=mapper;
    }
    public Score score(Question q,String answer,Double duration) {
        var body=new java.util.HashMap<String,Object>();
        body.put("question_id",q.id()); body.put("answer_text",answer);
        body.put("reference_answer",q.referenceAnswer()); body.put("keywords",q.keywords());
        if(duration!=null) body.put("duration_sec",duration);
        try {
            JsonNode n=send("/score",mapper.writeValueAsBytes(body),"application/json",30);
            double accuracy=n.path("accuracy").asDouble(-1), clarity=n.path("clarity").asDouble(-1);
            if(!Double.isFinite(accuracy)||!Double.isFinite(clarity)||accuracy<0||accuracy>10||clarity<0||clarity>10
                || !n.path("missing_keywords").isArray() || !n.path("feedback").isTextual())
                throw new ApiException(502,"Scoring service returned an invalid response.");
            return new Score(accuracy,clarity,mapper.convertValue(n.get("missing_keywords"),
                mapper.getTypeFactory().constructCollectionType(java.util.List.class,String.class)),n.get("feedback").asText());
        } catch(com.fasterxml.jackson.core.JsonProcessingException e) { throw new ApiException(502,"Could not prepare score request."); }
    }
    public record Transcript(String text,double durationSec) { }
    public Transcript transcribe(byte[] bytes,String type) {
        var n=send("/transcribe",bytes,type,180);
        double duration=n.path("duration_sec").asDouble(0);
        if(!n.path("text").isTextual()||n.path("text").asText().isBlank()) throw new ApiException(422,"No speech detected. Try a clearer recording.");
        if(!Double.isFinite(duration)||duration<=0||duration>7200) throw new ApiException(422,"Recording duration must be between 0 and 7200 seconds.");
        return new Transcript(n.get("text").asText(),duration);
    }
    private JsonNode send(String path,byte[] body,String type,int seconds) {
        try {
            var request=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(seconds))
                .header("Content-Type",type).POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
            var response=http.send(request,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()==422) throw new ApiException(422,"The ML service could not process this answer or recording.");
            if(response.statusCode()!=200) throw new ApiException(503,"ML service failed. Check its console and retry.");
            return mapper.readTree(response.body());
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt(); throw new ApiException(503,"ML request interrupted. Please retry.");
        } catch(java.io.IOException e) { throw new ApiException(503,"ML service is unavailable or timed out. Start it on 127.0.0.1:8000."); }
    }
}
