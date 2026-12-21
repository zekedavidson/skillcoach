package edu.skillcoach.service;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import edu.skillcoach.client.MlClient;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.security.CryptoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AudioService {
    private final java.nio.file.Path storage;
    private final CryptoService crypto;
    private final MlClient ml;
    private final InterviewService interviews;
    public AudioService(@Value("${app.audio-storage}") String storage,CryptoService crypto,MlClient ml,InterviewService interviews) {
        this.storage=Paths.get(storage).toAbsolutePath().normalize(); this.crypto=crypto; this.ml=ml; this.interviews=interviews;
    }
    public static String validate(byte[] bytes,String contentType) {
        if(bytes.length==0||bytes.length>10*1024*1024) throw new ApiException(413,"Audio must contain 1 byte to 10 MB.");
        String type=Objects.toString(contentType,"").split(";",2)[0].strip().toLowerCase(Locale.ROOT);
        boolean webm=bytes.length>=4 && bytes[0]==0x1a && bytes[1]==0x45 && bytes[2]==(byte)0xdf && bytes[3]==(byte)0xa3;
        boolean ogg=bytes.length>=4 && new String(bytes,0,4,StandardCharsets.US_ASCII).equals("OggS");
        boolean wav=bytes.length>=12 && new String(bytes,0,4,StandardCharsets.US_ASCII).equals("RIFF") && new String(bytes,8,4,StandardCharsets.US_ASCII).equals("WAVE");
        boolean valid=switch(type) {
            case "audio/webm","video/webm" -> webm;
            case "audio/ogg" -> ogg;
            case "audio/wav","audio/x-wav" -> wav;
            default -> false;
        };
        if(!valid) throw new ApiException(415,"Use a valid WebM, Ogg or WAV recording.");
        return type;
    }
    public AttemptResult submit(long user,long question,MultipartFile audio) {
        java.nio.file.Path file=null; boolean committed=false;
        try {
            if(audio.getSize()>10*1024*1024) throw new ApiException(413,"Audio must be at most 10 MB.");
            byte[] bytes=audio.getBytes(); String type=validate(bytes,audio.getContentType());
            Files.createDirectories(storage); file=storage.resolve(UUID.randomUUID()+".enc");
            var encrypted=crypto.encrypt(bytes);
            Files.write(file,ByteBuffer.allocate(12+encrypted.ciphertext().length).put(encrypted.iv()).put(encrypted.ciphertext()).array(),StandardOpenOption.CREATE_NEW);
            var path=crypto.encrypt(file.toString().getBytes(StandardCharsets.UTF_8));
            var transcript=ml.transcribe(bytes,type);
            long id=interviews.persist(user,question,transcript.text(),path,"audio",transcript.durationSec());
            committed=true; return interviews.get(user,id);
        } catch(IOException e) { throw new ApiException(500,"Audio storage is unavailable. Check the storage directory."); }
        finally {
            if(file!=null&&!committed) try { Files.deleteIfExists(file); } catch(IOException ignored) { /* Retains ciphertext only. */ }
        }
    }
}
