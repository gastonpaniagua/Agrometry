package com.agrometry.auth.service;

import com.agrometry.auth.entity.User;
import com.agrometry.auth.repository.UserRepository;
import com.agrometry.common.security.ActiveUserLookup;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ActiveUserService implements ActiveUserLookup {

    private final UserRepository userRepository;

    public ActiveUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Optional<String> findActiveRole(UUID userId, UUID organizationId) {
        return userRepository.findByIdAndOrganizationId(userId, organizationId)
                .filter(User::isActive)
                .map(user -> user.getRole().name());
    }
}
