package edu.skillcoach.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AudioServiceTest {
    @Test void checksSizeTypeAndSignature() {
        assertEquals("audio/webm",AudioService.validate(new byte[]{0x1a,0x45,(byte)0xdf,(byte)0xa3},"audio/webm;codecs=opus"));
        assertThrows(ApiException.class,()->AudioService.validate(new byte[]{1,2,3,4},"audio/webm"));
        assertThrows(ApiException.class,()->AudioService.validate(new byte[0],"audio/wav"));
        assertThrows(ApiException.class,()->AudioService.validate(new byte[10*1024*1024+1],"audio/wav"));
    }
}
