package com.agrometry.auth.service;

import com.agrometry.common.error.TooManyRequestsException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** Cuenta por email, exista o no, para que el bloqueo no revele qué cuentas están registradas. */
@Component
public class LoginAttemptLimiter {

    private static final int MAX_FAILURES = 10;
    private static final Duration LOCKOUT = Duration.ofMinutes(15);
    private static final int MAX_TRACKED_EMAILS = 100_000;

    private final Cache<String, Integer> attempts;

    public LoginAttemptLimiter(Ticker ticker) {
        this.attempts = Caffeine.newBuilder()
                .maximumSize(MAX_TRACKED_EMAILS)
                .ticker(ticker)
                .expireAfter(new LockoutExpiry())
                .build();
    }

    /**
     * Suma el intento antes de verificar la clave. Si se contara recién al fallar, muchas solicitudes
     * simultáneas pasarían el control antes de que se registrara el primer fallo.
     */
    void registerAttempt(String email) {
        if (attempts.asMap().merge(email, 1, Integer::sum) > MAX_FAILURES) {
            throw locked(email);
        }
    }

    void reset(String email) {
        attempts.invalidate(email);
    }

    private TooManyRequestsException locked(String email) {
        Duration remaining = attempts.policy().expireVariably()
                .flatMap(policy -> policy.getExpiresAfter(email))
                .orElse(Duration.ZERO);
        Duration retryAfter = Duration.ofSeconds(remaining.plusNanos(999_999_999).toSeconds());
        return new TooManyRequestsException(
                "Demasiados intentos de ingreso. Volvé a probar en " + retryAfter.plusSeconds(59).toMinutes() + " min",
                retryAfter);
    }

    /** Insistir durante el bloqueo no lo extiende: si no, bastaría con seguir probando para no soltar la cuenta. */
    private static final class LockoutExpiry implements Expiry<String, Integer> {

        @Override
        public long expireAfterCreate(String email, Integer attempts, long currentTime) {
            return LOCKOUT.toNanos();
        }

        @Override
        public long expireAfterUpdate(String email, Integer attempts, long currentTime, long currentDuration) {
            return attempts > MAX_FAILURES ? currentDuration : LOCKOUT.toNanos();
        }

        @Override
        public long expireAfterRead(String email, Integer attempts, long currentTime, long currentDuration) {
            return currentDuration;
        }
    }
}
