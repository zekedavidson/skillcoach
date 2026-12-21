package edu.skillcoach.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtFilterTest {
    @Test void protectsTopicsAndAllowsHealthAndLogin() throws Exception {
        var f=new JwtFilter(mock(JwtService.class));
        for(String path:new String[]{"/api/topics","/health","/api/auth/login"}) {
            var req=new MockHttpServletRequest(); req.setServletPath(path);
            var res=new MockHttpServletResponse(); var chain=new MockFilterChain();
            f.doFilter(req,res,chain);
            assertEquals(path.equals("/api/topics")?401:200,res.getStatus());
        }
    }
}
