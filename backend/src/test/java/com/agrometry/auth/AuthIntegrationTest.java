package com.agrometry.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import com.agrometry.auth.entity.Role;
import com.agrometry.auth.entity.User;
import com.agrometry.auth.repository.OrganizationRepository;
import com.agrometry.auth.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.ResultActions;

class AuthIntegrationTest extends IntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Test
    @DisplayName("El registro crea la organización y su administrador con la contraseña hasheada")
    void registerCreatesOrganizationAndAdmin() throws Exception {
        // Arrange
        String email = uniqueEmail();

        // Act
        ResultActions result = register("Contratista Pampeano", email);

        // Assert
        String token = read(result.andExpect(status().isCreated()), "$.accessToken");
        mockMvc.perform(authorized(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.organizationName").value("Contratista Pampeano"));

        User admin = userRepository.findByEmail(email).orElseThrow();
        assertThat(admin.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, admin.getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("El login válido devuelve un token con la organización y el rol")
    void loginReturnsTokenWithOrganizationAndRole() throws Exception {
        // Arrange
        String email = uniqueEmail();
        register("Contratista Test", email).andExpect(status().isCreated());
        User admin = userRepository.findByEmail(email).orElseThrow();

        // Act
        ResultActions result = login(email, PASSWORD);

        // Assert
        Jwt jwt = jwtDecoder.decode(read(result.andExpect(status().isOk()), "$.accessToken"));
        assertThat(jwt.getSubject()).isEqualTo(admin.getId().toString());
        assertThat(jwt.getClaimAsString("organizationId")).isEqualTo(admin.getOrganization().getId().toString());
        assertThat(jwt.getClaimAsString("role")).isEqualTo(Role.ADMIN.name());
    }

    @Test
    @DisplayName("Una contraseña incorrecta y un email inexistente devuelven el mismo 401")
    void invalidCredentialsAreIndistinguishable() throws Exception {
        // Arrange
        String email = uniqueEmail();
        register("Contratista Test", email).andExpect(status().isCreated());

        // Act
        ResultActions wrongPassword = login(email, "otra-clave-123");
        ResultActions unknownEmail = login(uniqueEmail(), PASSWORD);

        // Assert
        wrongPassword.andExpect(status().isUnauthorized());
        unknownEmail.andExpect(status().isUnauthorized());
        assertThat(wrongPassword.andReturn().getResponse().getContentAsString())
                .isNotBlank()
                .isEqualTo(unknownEmail.andReturn().getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Registrar un email repetido devuelve 409 y no crea otra organización")
    void duplicatedEmailReturnsConflict() throws Exception {
        // Arrange
        String email = uniqueEmail();
        register("Contratista Test", email).andExpect(status().isCreated());
        long organizationsBefore = organizationRepository.count();

        // Act
        ResultActions result = register("Otra Organización", email.toUpperCase());

        // Assert
        result.andExpect(status().isConflict());
        assertThat(organizationRepository.count()).isEqualTo(organizationsBefore);
    }
}
