package com.agrometry.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class SessionIntegrationTest extends IntegrationTest {

    @Test
    @DisplayName("Un usuario activo sigue operando con su token")
    void activeUserKeepsWorking() throws Exception {
        // Arrange
        Member operator = createMember(registerAdminToken(), "OPERATOR");

        // Act
        ResultActions result = mockMvc.perform(authorized(get("/api/machines"), operator.token()));

        // Assert
        result.andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un usuario desactivado recibe 401 con el token que ya tenía")
    void deactivatedUserIsRejected() throws Exception {
        // Arrange
        String adminToken = registerAdminToken();
        Member operator = createMember(adminToken, "OPERATOR");
        mockMvc.perform(authorized(get("/api/machines"), operator.token())).andExpect(status().isOk());

        // Act
        updateUser(adminToken, operator.id(), "OPERATOR", false);
        ResultActions result = mockMvc.perform(authorized(get("/api/machines"), operator.token()));

        // Assert
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Se requiere un token válido"));
    }

    @Test
    @DisplayName("Un administrador degradado recibe 403 en la gestión de usuarios sin volver a ingresar")
    void demotedAdminLosesPermissions() throws Exception {
        // Arrange
        String adminToken = registerAdminToken();
        Member secondAdmin = createMember(adminToken, "ADMIN");
        mockMvc.perform(authorized(get("/api/users"), secondAdmin.token())).andExpect(status().isOk());

        // Act
        updateUser(adminToken, secondAdmin.id(), "OPERATOR", true);
        ResultActions users = mockMvc.perform(authorized(get("/api/users"), secondAdmin.token()));
        ResultActions machines = mockMvc.perform(authorized(get("/api/machines"), secondAdmin.token()));

        // Assert
        users.andExpect(status().isForbidden());
        machines.andExpect(status().isOk());
    }

    @Test
    @DisplayName("Desactivar a un usuario no afecta a los de otra organización")
    void deactivationDoesNotAffectOtherOrganizations() throws Exception {
        // Arrange
        String adminToken = registerAdminToken();
        Member operator = createMember(adminToken, "OPERATOR");
        Member otherOperator = createMember(registerAdminToken(), "OPERATOR");

        // Act
        updateUser(adminToken, operator.id(), "OPERATOR", false);
        ResultActions result = mockMvc.perform(authorized(get("/api/machines"), otherOperator.token()));

        // Assert
        result.andExpect(status().isOk());
    }

    private Member createMember(String adminToken, String role) throws Exception {
        String email = uniqueEmail();
        String id = read(createUser(adminToken, email, role).andExpect(status().isCreated()), "$.id");
        String token = read(login(email, PASSWORD).andExpect(status().isOk()), "$.accessToken");
        return new Member(id, token);
    }

    private void updateUser(String adminToken, String id, String role, boolean active) throws Exception {
        mockMvc.perform(authorized(json(put("/api/users/{id}", id), """
                {"fullName": "Juan Operador", "role": "%s", "active": %s}
                """.formatted(role, active)), adminToken)).andExpect(status().isOk());
    }

    private record Member(String id, String token) {
    }
}
