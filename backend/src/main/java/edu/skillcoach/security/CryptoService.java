package edu.skillcoach.security;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import edu.skillcoach.model.Models.Encrypted;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CryptoService {
    private final SecretKeySpec key;
    private final SecureRandom random=new SecureRandom();
    public CryptoService(@Value("${app.aes-key}") String encoded) {
        try {
            byte[] bytes=Base64.getDecoder().decode(encoded);
            if(bytes.length!=32) throw new IllegalArgumentException();
            key=new SecretKeySpec(bytes,"AES");
        } catch(IllegalArgumentException e) { throw new IllegalArgumentException("AES_KEY must be base64 of exactly 32 random bytes."); }
    }
    public Encrypted encrypt(byte[] plaintext) {
        byte[] iv=new byte[12]; random.nextBytes(iv);
        try {
            var cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,iv));
            return new Encrypted(cipher.doFinal(plaintext),iv);
        } catch(GeneralSecurityException e) { throw new IllegalStateException("Encryption failed.",e); }
    }
    public byte[] decrypt(Encrypted encrypted) {
        if(encrypted.iv().length!=12) throw new IllegalArgumentException("Invalid IV length.");
        try {
            var cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,encrypted.iv()));
            return cipher.doFinal(encrypted.ciphertext());
        } catch(GeneralSecurityException e) { throw new IllegalStateException("Encrypted data failed authentication.",e); }
    }
}
