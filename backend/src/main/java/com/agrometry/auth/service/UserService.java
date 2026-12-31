package com.agrometry.auth.service;

import com.agrometry.auth.dto.CreateUserRequest;
import com.agrometry.auth.dto.UpdateUserRequest;
import com.agrometry.auth.dto.UserResponse;
import com.agrometry.auth.entity.Organization;
import com.agrometry.auth.entity.User;
import com.agrometry.auth.repository.OrganizationRepository;
import com.agrometry.auth.repository.UserRepository;
import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Sort BY_NAME = Sort.by("fullName", "id");

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;

    public UserService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            PasswordEncoder passwordEncoder,
            CurrentUser currentUser) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(int page, int size) {
        return PageResponse.from(userRepository
                .findAllByOrganizationId(currentUser.organizationId(), PageRequest.of(page, size, BY_NAME))
                .map(UserResponse::from));
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID id) {
        return UserResponse.from(findInCurrentOrganization(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = EmailNormalizer.normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Ya existe un usuario con ese email");
        }

        Organization organization = organizationRepository.getReferenceById(currentUser.organizationId());
        User user = userRepository.saveAndFlush(new User(
                organization,
                request.fullName().trim(),
                email,
                passwordEncoder.encode(request.password()),
                request.role()));
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse update(UUID id, UpdateUserRequest request) {
        User user = findInCurrentOrganization(id);

        // Evita que la organización se quede sin administrador por un cambio propio.
        boolean isSelf = user.getId().equals(currentUser.id());
        if (isSelf && (request.role() != user.getRole() || !request.active())) {
            throw new ConflictException("No podés cambiar tu propio rol ni desactivar tu usuario");
        }

        user.update(request.fullName().trim(), request.role(), request.active());
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public void requireInCurrentOrganization(UUID id) {
        findInCurrentOrganization(id);
    }

    private User findInCurrentOrganization(UUID id) {
        return userRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }
}
