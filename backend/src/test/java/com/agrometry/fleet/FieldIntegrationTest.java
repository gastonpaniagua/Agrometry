package com.agrometry.fleet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import com.agrometry.fleet.entity.Field;
import com.agrometry.fleet.repository.FieldRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class FieldIntegrationTest extends IntegrationTest {

    /** Rectángulo de 0,01° x 0,01° al sur de Córdoba. */
    private static final String VALID_RING =
            "[-64.00, -32.01], [-63.99, -32.01], [-63.99, -32.00], [-64.00, -32.00], [-64.00, -32.01]";

    /** Superficie del rectángulo sobre el elipsoide WGS84, calculada aparte con los radios de curvatura. */
    private static final BigDecimal EXPECTED_HECTARES = new BigDecimal("104.78");

    @Autowired
    private FieldRepository fieldRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Crear un lote con un polígono válido devuelve la superficie correcta en hectáreas")
    void validPolygonReturnsAreaInHectares() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String establishmentId = createEstablishment(token);

        // Act
        ResultActions result = createField(token, establishmentId, VALID_RING);

        // Assert
        String fieldId = read(result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.boundary.type").value("Polygon"))
                .andExpect(jsonPath("$.boundary.coordinates[0].length()").value(5)), "$.id");
        Field field = fieldRepository.findById(UUID.fromString(fieldId)).orElseThrow();
        assertThat(field.getAreaHectares()).isCloseTo(EXPECTED_HECTARES, within(new BigDecimal("0.05")));
        result.andExpect(jsonPath("$.areaHectares").value(field.getAreaHectares().doubleValue()));
    }

    @Test
    @DisplayName("Un polígono abierto, que se cruza a sí mismo o desmedido devuelve 400 y no se guarda")
    void invalidPolygonsAreRejected() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String establishmentId = createEstablishment(token);
        String open = "[-64.00, -32.01], [-63.99, -32.01], [-63.99, -32.00], [-64.00, -32.00]";
        String selfCrossing =
                "[-64.00, -32.01], [-63.99, -32.00], [-63.99, -32.01], [-64.00, -32.00], [-64.00, -32.01]";
        String oversized = "[-180, -90], [180, -90], [180, 90], [-180, 90], [-180, -90]";

        // Act
        ResultActions openResult = createField(token, establishmentId, open);
        ResultActions selfCrossingResult = createField(token, establishmentId, selfCrossing);
        ResultActions oversizedResult = createField(token, establishmentId, oversized);

        // Assert
        openResult.andExpect(status().isBadRequest());
        selfCrossingResult.andExpect(status().isBadRequest());
        oversizedResult.andExpect(status().isBadRequest());
        mockMvc.perform(authorized(get("/api/fields"), token)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Consultar o modificar un lote de otra organización devuelve 404 y no cambia nada")
    void fieldsFromAnotherOrganizationAreNotReachable() throws Exception {
        // Arrange
        String ownerToken = registerAdminToken();
        String intruderToken = registerAdminToken();
        String establishmentId = createEstablishment(ownerToken);
        String fieldId = read(
                createField(ownerToken, establishmentId, VALID_RING).andExpect(status().isCreated()), "$.id");

        // Act
        ResultActions read = mockMvc.perform(authorized(get("/api/fields/{id}", fieldId), intruderToken));
        ResultActions update = mockMvc.perform(authorized(json(put("/api/fields/{id}", fieldId), """
                {"name": "Intruso", "active": false, "boundary": {"type": "Polygon", "coordinates": [[%s]]}}
                """.formatted(VALID_RING)), intruderToken));
        ResultActions list = mockMvc.perform(
                authorized(get("/api/fields").param("establishmentId", establishmentId), intruderToken));

        // Assert
        read.andExpect(status().isNotFound());
        update.andExpect(status().isNotFound());
        list.andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        Field field = fieldRepository.findById(UUID.fromString(fieldId)).orElseThrow();
        assertThat(field.getName()).isEqualTo("Lote 4");
        assertThat(field.isActive()).isTrue();
    }

    @Test
    @DisplayName("Corregir el límite de un lote recalcula la superficie y conserva el establecimiento")
    void updatingBoundaryRecalculatesArea() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String establishmentId = createEstablishment(token);
        String fieldId = read(createField(token, establishmentId, VALID_RING).andExpect(status().isCreated()), "$.id");
        String halfRing = "[-64.00, -32.01], [-63.995, -32.01], [-63.995, -32.00], [-64.00, -32.00], [-64.00, -32.01]";

        // Act
        ResultActions result = updateField(token, fieldId, halfRing);

        // Assert
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lote corregido"))
                .andExpect(jsonPath("$.notes").value("Alambrado nuevo"))
                .andExpect(jsonPath("$.establishmentId").value(establishmentId));
        Field field = fieldRepository.findById(UUID.fromString(fieldId)).orElseThrow();
        assertThat(field.getAreaHectares())
                .isCloseTo(EXPECTED_HECTARES.divide(BigDecimal.TWO), within(new BigDecimal("0.05")));
        result.andExpect(jsonPath("$.areaHectares").value(field.getAreaHectares().doubleValue()));
    }

    @Test
    @DisplayName("Un operador puede ver los lotes, pero crear o corregir uno devuelve 403 y no cambia nada")
    void operatorCannotModifyFields() throws Exception {
        // Arrange
        String adminToken = registerAdminToken();
        String establishmentId = createEstablishment(adminToken);
        String fieldId = read(
                createField(adminToken, establishmentId, VALID_RING).andExpect(status().isCreated()), "$.id");
        String operatorEmail = uniqueEmail();
        createUser(adminToken, operatorEmail, "OPERATOR").andExpect(status().isCreated());
        String operatorToken = read(login(operatorEmail, PASSWORD).andExpect(status().isOk()), "$.accessToken");

        // Act
        ResultActions create = createField(operatorToken, establishmentId, VALID_RING);
        ResultActions update = updateField(operatorToken, fieldId, VALID_RING);
        ResultActions list = mockMvc.perform(authorized(get("/api/fields"), operatorToken));

        // Assert
        create.andExpect(status().isForbidden());
        update.andExpect(status().isForbidden());
        list.andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Lote 4"));
    }

    @Test
    @DisplayName("Crear un establecimiento con un cliente de otra organización devuelve 404 y no guarda nada")
    void establishmentCannotUseClientFromAnotherOrganization() throws Exception {
        // Arrange
        String foreignClientId = createClient(registerAdminToken());
        String token = registerAdminToken();

        // Act
        ResultActions result = postEstablishment(token, foreignClientId);

        // Assert
        result.andExpect(status().isNotFound());
        mockMvc.perform(authorized(get("/api/establishments"), token))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("La base rechaza por sí sola un establecimiento ligado a un cliente de otra organización")
    void databaseRejectsCrossOrganizationRelation() throws Exception {
        // Arrange
        UUID foreignClientId = UUID.fromString(createClient(registerAdminToken()));
        UUID organizationId = UUID.fromString(organizationIdOf(registerAdminToken()));

        // Act + Assert
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO establishments (id, organization_id, client_id, name, active, created_at, updated_at)
                VALUES (?, ?, ?, 'Campo cruzado', true, now(), now())
                """, UUID.randomUUID(), organizationId, foreignClientId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_establishments_client");
    }

    private String createClient(String token) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/clients"), """
                {"name": "Estancia La Norteña"}
                """), token)).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions postEstablishment(String token, String clientId) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/establishments"), """
                {"clientId": "%s", "name": "Campo Norte", "locality": "Río Cuarto"}
                """.formatted(clientId)), token));
    }

    private String createEstablishment(String token) throws Exception {
        return read(postEstablishment(token, createClient(token)).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions createField(String token, String establishmentId, String ring) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/fields"), """
                {"establishmentId": "%s", "name": "Lote 4", "currentCrop": "Maíz",
                 "boundary": {"type": "Polygon", "coordinates": [[%s]]}}
                """.formatted(establishmentId, ring)), token));
    }

    private ResultActions updateField(String token, String fieldId, String ring) throws Exception {
        return mockMvc.perform(authorized(json(put("/api/fields/{id}", fieldId), """
                {"name": "Lote corregido", "notes": "Alambrado nuevo", "active": true,
                 "boundary": {"type": "Polygon", "coordinates": [[%s]]}}
                """.formatted(ring)), token));
    }
}
