package com.agrometry.fleet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import com.agrometry.fleet.entity.Machine;
import com.agrometry.fleet.repository.MachineRepository;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class MachineIntegrationTest extends IntegrationTest {

    @Autowired
    private MachineRepository machineRepository;

    @Test
    @DisplayName("Consultar o modificar una máquina de otra organización devuelve 404 y no cambia nada")
    void machinesFromAnotherOrganizationAreNotReachable() throws Exception {
        // Arrange
        String ownerToken = registerAdminToken();
        String intruderToken = registerAdminToken();
        String machineId = read(createMachine(ownerToken, "TRACTOR-001").andExpect(status().isCreated()), "$.id");
        String intruderDeviceId = createDevice(intruderToken, "AGM-9001");

        // Act
        ResultActions read = mockMvc.perform(authorized(get("/api/machines/{id}", machineId), intruderToken));
        ResultActions update = mockMvc.perform(authorized(json(put("/api/machines/{id}", machineId), """
                {"code": "ROBADA", "type": "OTHER", "brand": "X", "model": "X", "engineHours": 0, "active": false}
                """), intruderToken));
        ResultActions install = installDevice(intruderToken, machineId, intruderDeviceId);
        ResultActions list = mockMvc.perform(authorized(get("/api/machines"), intruderToken));

        // Assert
        read.andExpect(status().isNotFound());
        update.andExpect(status().isNotFound());
        install.andExpect(status().isNotFound());
        list.andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        Machine machine = machineRepository.findById(UUID.fromString(machineId)).orElseThrow();
        assertThat(machine.getCode()).isEqualTo("TRACTOR-001");
        assertThat(machine.isActive()).isTrue();
    }

    @Test
    @DisplayName("Reemplazar un dispositivo cierra la instalación anterior y conserva el historial")
    void replacingDeviceKeepsHistory() throws Exception {
        // Arrange
        String token = registerAdminToken();
        String machineId = read(createMachine(token, "TRACTOR-001").andExpect(status().isCreated()), "$.id");
        String oldDeviceId = createDevice(token, "AGM-0001");
        String newDeviceId = createDevice(token, "AGM-0002");
        installDevice(token, machineId, oldDeviceId).andExpect(status().isOk());

        // Act
        ResultActions result = installDevice(token, machineId, newDeviceId);

        // Assert
        result.andExpect(status().isOk()).andExpect(jsonPath("$.currentDevice.deviceId").value(newDeviceId));
        mockMvc.perform(authorized(get("/api/machines/{id}/device-installations", machineId), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].deviceId").value(newDeviceId))
                .andExpect(jsonPath("$.content[0].removedAt").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.content[1].deviceId").value(oldDeviceId))
                .andExpect(jsonPath("$.content[1].removedAt").value(Matchers.notNullValue()));
    }

    @Test
    @DisplayName("Un operador puede consultar máquinas, pero recibe 403 si intenta crearlas")
    void operatorCanReadButNotCreateMachines() throws Exception {
        // Arrange
        String adminToken = registerAdminToken();
        createMachine(adminToken, "TRACTOR-001").andExpect(status().isCreated());
        String operatorEmail = uniqueEmail();
        createUser(adminToken, operatorEmail, "OPERATOR").andExpect(status().isCreated());
        String operatorToken = read(login(operatorEmail, PASSWORD).andExpect(status().isOk()), "$.accessToken");

        // Act
        ResultActions create = createMachine(operatorToken, "TRACTOR-002");
        ResultActions list = mockMvc.perform(authorized(get("/api/machines"), operatorToken));

        // Assert
        create.andExpect(status().isForbidden());
        list.andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].code").value("TRACTOR-001"));
    }

    private ResultActions createMachine(String token, String code) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/machines"), """
                {"code": "%s", "type": "TRACTOR", "brand": "John Deere", "model": "6155M", "engineHours": 2450.5}
                """.formatted(code)), token));
    }

    private String createDevice(String token, String serialNumber) throws Exception {
        return read(mockMvc.perform(authorized(json(post("/api/devices"), """
                {"serialNumber": "%s"}
                """.formatted(serialNumber)), token)).andExpect(status().isCreated()), "$.id");
    }

    private ResultActions installDevice(String token, String machineId, String deviceId) throws Exception {
        return mockMvc.perform(authorized(json(put("/api/machines/{id}/device", machineId), """
                {"deviceId": "%s"}
                """.formatted(deviceId)), token));
    }
}
