package app.service;

import app.repository.AccountRepository;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AccountService {
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final String initialPassword;

    public AccountService(AccountRepository accounts, PasswordEncoder encoder,
                          @Value("${ADMIN_PASSWORD:}") String initialPassword) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.initialPassword = initialPassword;
    }

    @PostConstruct
    void initializeAdmin() {
        if (accounts.findById("admin").orElseThrow().getPasswordHash() == null) {
            if (!validPassword(initialPassword)) {
                throw new IllegalStateException("Set ADMIN_PASSWORD to 12-128 characters on first startup");
            }
            accounts.initializeAdmin(encoder.encode(initialPassword));
        }
    }

    public enum Registration { CREATED, INVALID, TAKEN }

    public Registration register(String login, String password) {
        if (login == null || !login.matches("[A-Za-z0-9_]{3,32}") || !validPassword(password)) {
            return Registration.INVALID;
        }
        int inserted = accounts.register(login.toLowerCase(Locale.ROOT), encoder.encode(password));
        return inserted == 1 ? Registration.CREATED : Registration.TAKEN;
    }

    private boolean validPassword(String password) {
        return password != null && password.length() >= 12 && password.length() <= 128
                && !password.isBlank() && password.indexOf(0) < 0
                && StandardCharsets.UTF_8.newEncoder().canEncode(password);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public List<String> listLogins() {
        return accounts.listLogins();
    }
}
