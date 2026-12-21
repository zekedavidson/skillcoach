package edu.skillcoach.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import edu.skillcoach.model.Models.*;
import edu.skillcoach.repository.UserRepository;
import edu.skillcoach.security.JwtService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final JwtService jwt;
    private final BCryptPasswordEncoder passwords=new BCryptPasswordEncoder(10);
    private final String dummy=passwords.encode("unused-timing-comparison");
    public AuthService(UserRepository users,JwtService jwt) { this.users=users; this.jwt=jwt; }
    private void passwordLength(String password) {
        if(password.getBytes(StandardCharsets.UTF_8).length>72) throw new ApiException(400,"Password must fit within 72 UTF-8 bytes.");
    }
    @Transactional
    public Auth register(Register x) {
        passwordLength(x.password());
        String email=x.email().strip().toLowerCase(Locale.ROOT);
        if(users.byEmail(email).isPresent()) throw new ApiException(409,"An account already uses this email.");
        long id=users.insert(x.name().strip(),email,passwords.encode(x.password()));
        return new Auth(jwt.issue(id),x.name().strip(),id,1800);
    }
    public Auth login(Login x) {
        passwordLength(x.password());
        var user=users.byEmail(x.email().strip().toLowerCase(Locale.ROOT));
        boolean matches=passwords.matches(x.password(),user.map(User::passwordHash).orElse(dummy));
        if(user.isEmpty()||!matches) throw new ApiException(401,"Email or password is incorrect.");
        var u=user.get(); return new Auth(jwt.issue(u.id()),u.name(),u.id(),1800);
    }
}
