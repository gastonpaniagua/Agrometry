package com.agrometry.auth.service;

import com.agrometry.auth.dto.LoginRequest;
import com.agrometry.auth.dto.MeResponse;
import com.agrometry.auth.dto.RegisterRequest;
import com.agrometry.auth.dto.TokenResponse;
import com.agrometry.auth.entity.Organization;
import com.agrometry.auth.entity.Role;
import com.agrometry.auth.entity.User;
import com.agrometry.auth.repository.OrganizationRepository;
import com.agrometry.auth.repository.UserRepository;
import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final CurrentUser currentUser;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final String unknownUserHash;

    public AuthService(
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            CurrentUser currentUser,
            LoginAttemptLimiter loginAttemptLimiter) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.currentUser = currentUser;
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        String email = EmailNormalizer.normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Ya existe un usuario con ese email");
        }

        Organization organization = organizationRepository.save(new Organization(request.organizationName().trim()));
        User admin = userRepository.saveAndFlush(new User(
                organization,
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                Role.ADMIN));
        return tokenService.issue(admin);
    }

    public TokenResponse login(LoginRequest request) {
        String email = EmailNormalizer.normalize(request.email());
        Optional<User> user = userRepository.findByEmail(email);
        loginAttemptLimiter.registerAttempt(email);

        // Se compara siempre contra un hash para que el tiempo de respuesta no revele si el email existe.
        String hash = user.map(User::getPasswordHash).orElse(unknownUserHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        User authenticated = user.filter(found -> passwordMatches && found.isActive())
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));
        loginAttemptLimiter.reset(email);
        return tokenService.issue(authenticated);
    }

    @Transactional(readOnly = true)
    public MeResponse me() {
        return userRepository.findByIdAndOrganizationId(currentUser.id(), currentUser.organizationId())
                .map(MeResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }
}
