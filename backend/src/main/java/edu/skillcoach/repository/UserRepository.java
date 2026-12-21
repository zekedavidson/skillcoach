package edu.skillcoach.repository;

import java.sql.Statement;
import java.util.*;
import edu.skillcoach.model.Models.User;
import edu.skillcoach.service.ApiException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    private final JdbcTemplate db;
    public UserRepository(JdbcTemplate db) { this.db=db; }
    public Optional<User> byEmail(String email) {
        return db.query("SELECT id,name,email,password_hash FROM users WHERE email=?",
            (r,n)->new User(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)),email).stream().findFirst();
    }
    public long insert(String name,String email,String hash) {
        var key=new GeneratedKeyHolder();
        db.update(c->{var p=c.prepareStatement("INSERT INTO users(name,email,password_hash) VALUES (?,?,?)",Statement.RETURN_GENERATED_KEYS);
            p.setString(1,name); p.setString(2,email); p.setString(3,hash); return p;},key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
    // Serializes a user's concurrent attempts across topics and application instances.
    public void lock(long userId) {
        if(db.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE",Long.class,userId).isEmpty())
            throw new ApiException(401,"Account no longer exists. Please register again.");
    }
}
