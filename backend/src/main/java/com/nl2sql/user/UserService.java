package com.nl2sql.user;

import com.nl2sql.config.AppProperties;
import com.nl2sql.exception.Exceptions.BadRequestException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    /** Upper limit so that a shared link cannot fill the database with accounts. */
    private static final int MAX_USERS = 100;

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final String adminName;

    public UserService(AppUserRepository users, PasswordEncoder encoder, AppProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.adminName = props.auth().username();
    }

    /** Creates an account and returns the stored (lower-case) username. */
    public String register(String username, String password) {
        String name = username.toLowerCase(Locale.ROOT);
        // BCrypt only reads the first 72 bytes of a password.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Password is too long");
        }
        if (name.equalsIgnoreCase(adminName) || users.existsByUsername(name)) {
            throw new BadRequestException("This username or email is already registered");
        }
        if (users.count() >= MAX_USERS) {
            throw new BadRequestException("Registration is closed: the account limit has been reached");
        }
        try {
            users.save(new AppUser(name, encoder.encode(password)));
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("This username or email is already registered");
        }
        return name;
    }
}
