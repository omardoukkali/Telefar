package com.chatdesktop.server.service;

import com.chatdesktop.server.db.UserDao;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthServiceTest {

    private final AuthService auth = new AuthService(new UserDao());

    @Test
    void registerRejectsTooShortUsername() {
        assertThrows(ValidationException.class, () -> auth.register("ab", "motdepasse1"));
    }

    @Test
    void registerRejectsUsernameWithSpecialCharacters() {
        assertThrows(ValidationException.class, () -> auth.register("bob'; DROP TABLE users;--", "motdepasse1"));
    }

    @Test
    void registerRejectsShortPassword() {
        assertThrows(ValidationException.class, () -> auth.register("alice", "court"));
    }

    @Test
    void registerRejectsVeryLongPassword() {
        assertThrows(ValidationException.class, () -> auth.register("alice", "x".repeat(129)));
    }

    @Test
    void loginRejectsNullCredentials() {
        assertThrows(ValidationException.class, () -> auth.login(null, null));
    }
}