package com.agrometry.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import com.agrometry.auth.entity.Role;
import com.agrometry.auth.entity.User;
import com.agrometry.auth.repository.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class UserIntegrationTest extends IntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Consultar o modificar un usuario de otra organización devuelve 404 y no cambia nada")
    void usersFromAnotherOrganizationAreNotReachable() throws Exception {
        // Arrange
        String ownerToken = registerAdminToken();
        String intruderToken = registerAdminToken();
        String userId = read(
                createUser(ownerToken, uniqueEmail(), "OPERATOR").andExpect(status().isCreated()), "$.id");

        // Act
        ResultActions read = mockMvc.perform(authorized(get("/api/users/{id}", userId), intruderToken));
        ResultActions update = mockMvc.perform(authorized(json(put("/api/users/{id}", userId), """
                {"fullName": "Intruso", "role": "ADMIN", "active": false}
                """), intruderToken));
        ResultActions list = mockMvc.perform(authorized(get("/api/users"), intruderToken));

        // Assert
        read.andExpect(status().isNotFound());
        update.andExpect(status().isNotFound());
        list.andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));

        User user = userRepository.findById(UUID.fromString(userId)).orElseThrow();
        assertThat(user.getFullName()).isEqualTo("Juan Operador");
        assertThat(user.getRole()).isEqualTo(Role.OPERATOR);
        assertThat(user.isActive()).isTrue();
    }

    @Test
    @DisplayName("Un operador que intenta crear usuarios recibe 403")
    void operatorCannotCreateUsers() throws Exception {
        // Arrange
        String operatorEmail = uniqueEmail();
        String newUserEmail = uniqueEmail();
        createUser(registerAdminToken(), operatorEmail, "OPERATOR").andExpect(status().isCreated());
        String operatorToken = read(login(operatorEmail, PASSWORD).andExpect(status().isOk()), "$.accessToken");

        // Act
        ResultActions result = createUser(operatorToken, newUserEmail, "ADMIN");

        // Assert
        result.andExpect(status().isForbidden());
        assertThat(userRepository.existsByEmail(newUserEmail)).isFalse();
    }

    @Test
    @DisplayName("Un organizationId enviado en el body se ignora: vale el del token")
    void organizationIdInBodyIsIgnored() throws Exception {
        // Arrange
        String ownToken = registerAdminToken();
        String ownOrganizationId = organizationIdOf(ownToken);
        String otherOrganizationId = organizationIdOf(registerAdminToken());
        String email = uniqueEmail();

        // Act
        ResultActions result = mockMvc.perform(authorized(json(post("/api/users"), """
                {"fullName": "Juan", "email": "%s", "password": "%s", "role": "OPERATOR", "organizationId": "%s"}
                """.formatted(email, PASSWORD, otherOrganizationId)), ownToken));

        // Assert
        result.andExpect(status().isCreated());
        User created = userRepository.findByEmail(email).orElseThrow();
        assertThat(created.getOrganization().getId()).hasToString(ownOrganizationId);
    }

    private String organizationIdOf(String token) throws Exception {
        return read(mockMvc.perform(authorized(get("/api/auth/me"), token)), "$.organizationId");
    }
}
