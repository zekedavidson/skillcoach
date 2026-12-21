package edu.skillcoach.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import edu.skillcoach.client.MlClient;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.repository.*;
import edu.skillcoach.security.CryptoService;
import org.springframework.stereotype.Service;

@Service
public class InterviewService {
    private final CatalogRepository catalog;
    private final AttemptRepository attempts;
    private final MlClient ml;
    private final CryptoService crypto;
    private final AttemptWriter writer;
    private final GraphService graph;
    public InterviewService(CatalogRepository catalog,AttemptRepository attempts,MlClient ml,
                             CryptoService crypto,AttemptWriter writer,GraphService graph) {
        this.catalog=catalog; this.attempts=attempts; this.ml=ml; this.crypto=crypto; this.writer=writer; this.graph=graph;
    }
    public AttemptResult typed(long user,TypedAnswer answer) {
        return submit(user,answer.questionId(),answer.answerText(),null,"typed",answer.durationSec());
    }
    public AttemptResult submit(long user,long questionId,String text,Encrypted audioPath,String source,Double duration) {
        return get(user,persist(user,questionId,text,audioPath,source,duration));
    }
    public long persist(long user,long questionId,String text,Encrypted audioPath,String source,Double duration) {
        if(text==null||text.isBlank()||text.length()>12000) throw new ApiException(422,"Answer must contain 1–12000 characters.");
        Question q=catalog.question(questionId);
        Score score=ml.score(q,text,duration); // Network calls occur before opening the DB transaction.
        Encrypted transcript=crypto.encrypt(text.getBytes(StandardCharsets.UTF_8));
        return writer.save(user,q,transcript,audioPath,source,duration,score);
    }
    public AttemptResult get(long user,long id) {
        var a=attempts.get(user,id);
        var text=new String(crypto.decrypt(new Encrypted(a.transcriptCipher(),a.transcriptIv())),StandardCharsets.UTF_8);
        var q=catalog.view(a.questionId());
        var causes=a.scores().overall()<5?graph.path(user,q.topicId()).rootCauses():List.<Step>of();
        return new AttemptResult(a.id(),q,text,a.source(),a.durationSec(),a.createdAt(),a.scores(),a.scores().overall(),causes);
    }
}
