package edu.skillcoach.security;

import java.io.IOException;
import java.util.Set;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    public JwtFilter(JwtService jwt) { this.jwt=jwt; }
    @Override
    protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
        throws ServletException,IOException {
        response.setHeader("X-Content-Type-Options","nosniff");
        response.setHeader("X-Frame-Options","DENY");
        response.setHeader("Referrer-Policy","same-origin");
        response.setHeader("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; media-src 'self' blob:; connect-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'");
        String path=request.getServletPath();
        if(path.equals("/api") || path.startsWith("/api/")) {
            response.setHeader("Cache-Control","no-store");
            if(!Set.of("/api/auth/register","/api/auth/login").contains(path)) {
                try {
                    String header=request.getHeader("Authorization");
                    if(header==null||!header.startsWith("Bearer ")) throw new IllegalArgumentException();
                    request.setAttribute("userId",jwt.verify(header.substring(7)));
                } catch(io.jsonwebtoken.JwtException|IllegalArgumentException e) {
                    response.setStatus(401); response.setContentType("application/json");
                    response.getWriter().write("{\"status\":401,\"message\":\"Please log in again. Your session is missing, invalid or expired.\"}");
                    return;
                }
            }
        }
        chain.doFilter(request,response);
    }
}
