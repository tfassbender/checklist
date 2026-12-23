package net.tfassbender.checklist.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import net.tfassbender.checklist.dto.AuthResponse;
import net.tfassbender.checklist.error.ApiException;
import net.tfassbender.checklist.error.ErrorCode;
import net.tfassbender.checklist.model.User;
import net.tfassbender.checklist.security.JwtService;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class AuthService {

    private static final int MIN_PASSWORD_LENGTH = 4;

    @Inject
    FileStorageService storageService;

    @Inject
    JwtService jwtService;

    @Inject
    UserLocks userLocks;

    @Inject
    RateLimiter rateLimiter;

    @ConfigProperty(name = "checklist.registration.enabled", defaultValue = "true")
    boolean registrationEnabled;

    @ConfigProperty(name = "checklist.rate-limit.login-failures-per-user", defaultValue = "10")
    int maxLoginFailuresPerUser;

    @ConfigProperty(name = "checklist.rate-limit.login-failures-per-ip", defaultValue = "50")
    int maxLoginFailuresPerIp;

    @ConfigProperty(name = "checklist.rate-limit.login-window", defaultValue = "15M")
    Duration loginWindow;

    @ConfigProperty(name = "checklist.rate-limit.registrations-per-ip", defaultValue = "10")
    int maxRegistrationsPerIp;

    @ConfigProperty(name = "checklist.rate-limit.registration-window", defaultValue = "1H")
    Duration registrationWindow;

    public AuthResponse register(String username, String password, boolean longLived, String clientIp) {
        if (!registrationEnabled) {
            throw new ApiException(ErrorCode.REGISTRATION_CLOSED, "Registration is closed");
        }
        String trimmedUsername = username == null ? "" : username.trim();
        validateNewAccount(trimmedUsername, password);

        String rateLimitKey = "register:" + clientIp;
        if (rateLimiter.isBlocked(rateLimitKey, maxRegistrationsPerIp)) {
            throw tooManyAttempts();
        }

        User user = new User(trimmedUsername, BCrypt.hashpw(password, BCrypt.gensalt()));
        userLocks.withLock(trimmedUsername, () -> {
            if (storageService.userExists(trimmedUsername)) {
                throw new ApiException(ErrorCode.USERNAME_EXISTS, "Username already exists");
            }
            return saveUser(user);
        });
        rateLimiter.record(rateLimitKey, registrationWindow);
        return createSession(user, longLived);
    }

    private void validateNewAccount(String username, String password) {
        if (username.isEmpty()) {
            throw new ApiException(ErrorCode.USERNAME_REQUIRED, "Username is required");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ApiException(ErrorCode.PASSWORD_TOO_SHORT,
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (!FileStorageService.isValidUsername(username)) {
            throw new ApiException(ErrorCode.USERNAME_INVALID,
                    "Username can only contain letters, numbers, and underscores");
        }
    }

    public AuthResponse login(String username, String password, boolean longLived, String clientIp) {
        String trimmedUsername = username == null ? "" : username.trim();
        String userKey = "login-user:" + trimmedUsername.toLowerCase(Locale.ROOT);
        String ipKey = "login-ip:" + clientIp;
        if (rateLimiter.isBlocked(userKey, maxLoginFailuresPerUser) || rateLimiter.isBlocked(ipKey, maxLoginFailuresPerIp)) {
            throw tooManyAttempts();
        }

        Optional<User> user = findUser(trimmedUsername)
                .filter(u -> password != null && BCrypt.checkpw(password, u.getPasswordHash()));
        if (user.isEmpty()) {
            rateLimiter.record(userKey, loginWindow);
            rateLimiter.record(ipKey, loginWindow);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Invalid username or password");
        }
        return createSession(user.get(), longLived);
    }

    private Optional<User> findUser(String username) {
        return FileStorageService.isValidUsername(username) ? storageService.loadUser(username) : Optional.empty();
    }

    /**
     * Replaces a valid token by a fresh one of the same kind.
     *
     * @param tokenVersion the version in the old token - not the user's current one, so a renewal that runs at the
     *                     same time as a "log out on all devices" can't escape it
     */
    public AuthResponse renew(String username, int tokenVersion, boolean longLived) {
        return new AuthResponse(jwtService.generateToken(username, tokenVersion, longLived), username);
    }

    /** Makes all tokens of the user invalid, including the one of this request. */
    public void logoutAll(String username) {
        userLocks.withLock(username, () -> {
            User user = storageService.loadUser(username)
                    .orElseThrow(() -> new ApiException(ErrorCode.STORAGE_FAILED, "Failed to load user"));
            user.setTokenVersion(user.getTokenVersion() + 1);
            return saveUser(user);
        });
    }

    private User saveUser(User user) {
        try {
            storageService.saveUser(user);
            return user;
        } catch (IOException e) {
            throw new ApiException(ErrorCode.STORAGE_FAILED, "Failed to save user", e);
        }
    }

    private AuthResponse createSession(User user, boolean longLived) {
        String token = jwtService.generateToken(user.getUsername(), user.getTokenVersion(), longLived);
        return new AuthResponse(token, user.getUsername());
    }

    private static ApiException tooManyAttempts() {
        return new ApiException(ErrorCode.TOO_MANY_ATTEMPTS, "Too many attempts, please try again later");
    }
}
