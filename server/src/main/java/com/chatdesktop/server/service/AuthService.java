package com.chatdesktop.server.service;

import com.chatdesktop.common.model.User;
import com.chatdesktop.server.db.UserDao;
import com.chatdesktop.server.security.PasswordHasher;

import java.util.Optional;
import java.util.regex.Pattern;

public class AuthService {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,20}$");
    private static final int MIN_PASSWORD = 8;
    private static final int MAX_PASSWORD = 128;
    private static final String DUMMY_HASH = PasswordHasher.hash("mot-de-passe-factice");
    private static final String INVALID_CREDENTIALS = "Identifiants invalides";

    private final UserDao userDao;

    public AuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    public User register(String username, String password) {
        if (username == null || !USERNAME.matcher(username).matches()) {
            throw new ValidationException(
                    "Nom d'utilisateur invalide (3 à 20 caractères : lettres, chiffres, _)");
        }
        if (password == null || password.length() < MIN_PASSWORD || password.length() > MAX_PASSWORD) {
            throw new ValidationException(
                    "Le mot de passe doit contenir entre " + MIN_PASSWORD + " et " + MAX_PASSWORD + " caractères");
        }
        return userDao.create(username, PasswordHasher.hash(password));
    }

    public User login(String username, String password) {
        if (username == null || password == null || password.length() > MAX_PASSWORD) {
            throw new ValidationException(INVALID_CREDENTIALS);
        }
        Optional<String> storedHash = userDao.findPasswordHash(username);
        boolean passwordOk = PasswordHasher.verify(password, storedHash.orElse(DUMMY_HASH));
        if (!passwordOk || storedHash.isEmpty()) {
            throw new ValidationException(INVALID_CREDENTIALS);
        }
        return userDao.findByUsername(username)
                .orElseThrow(() -> new ValidationException(INVALID_CREDENTIALS));
    }
}