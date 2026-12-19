package app.service;

import app.repository.AccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static app.service.AccountService.Registration.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AccountServiceTest {
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AccountService service = new AccountService(accounts, encoder, "");

    @Test
    void rejectsInvalidInputBeforeWriting() {
        assertEquals(INVALID, service.register("ab", "123456789012"));
        assertEquals(INVALID, service.register("a:b", "123456789012"));
        assertEquals(INVALID, service.register("x".repeat(33), "123456789012"));
        assertEquals(INVALID, service.register("name", "a".repeat(11)));
        assertEquals(INVALID, service.register("name", "a".repeat(129)));
        assertEquals(INVALID, service.register("name", " ".repeat(12)));
        verifyNoInteractions(accounts, encoder);
    }

    @Test
    void storesNormalizedLoginAndEncodedPasswordAndReportsConflicts() {
        when(encoder.encode("123456789012")).thenReturn("encoded");
        when(accounts.register("abc", "encoded")).thenReturn(1, 0);
        assertEquals(CREATED, service.register("AbC", "123456789012"));
        assertEquals(TAKEN, service.register("abc", "123456789012"));
        verify(accounts, times(2)).register("abc", "encoded");
    }
}
