package com.agrometry.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.agrometry.IntegrationTest;
import com.agrometry.ManualTicker;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class LoginAttemptIntegrationTest extends IntegrationTest {

    private static final String WRONG_PASSWORD = "otra-clave-123";

    @Autowired
    private ManualTicker ticker;

    @Test
    @DisplayName("Tras 10 fallos se bloquea incluso con la clave correcta, y se desbloquea a los 15 minutos")
    void locksAfterTenFailuresAndUnlocksWhenExpired() throws Exception {
        // Arrange
        String email = registeredEmail();
        failLogin(email, 10);

        // Act
        ResultActions locked = login(email, PASSWORD);
        ticker.advance(Duration.ofMinutes(14));
        ResultActions stillLocked = login(email.toUpperCase(), PASSWORD);
        ticker.advance(Duration.ofMinutes(1));
        ResultActions unlocked = login(email, PASSWORD);

        // Assert
        locked.andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "900"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.detail").value("Demasiados intentos de ingreso. Volvé a probar en 15 min"));
        stillLocked.andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "60"));
        unlocked.andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un email inexistente se bloquea igual que uno registrado")
    void unknownEmailIsLockedToo() throws Exception {
        // Arrange
        String registered = registeredEmail();
        String unknown = uniqueEmail();
        failLogin(registered, 10);
        failLogin(unknown, 10);

        // Act
        ResultActions registeredResult = login(registered, WRONG_PASSWORD);
        ResultActions unknownResult = login(unknown, WRONG_PASSWORD);

        // Assert
        registeredResult.andExpect(status().isTooManyRequests());
        unknownResult.andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER,
                        registeredResult.andReturn().getResponse().getHeader(HttpHeaders.RETRY_AFTER)));
        assertThat(unknownResult.andReturn().getResponse().getContentAsString())
                .isNotBlank()
                .isEqualTo(registeredResult.andReturn().getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Un ingreso correcto reinicia el contador, y los fallos de una cuenta no afectan a otras")
    void successfulLoginResetsOnlyItsOwnCounter() throws Exception {
        // Arrange
        String email = registeredEmail();
        String lockedEmail = registeredEmail();
        failLogin(lockedEmail, 10);
        failLogin(email, 9);

        // Act
        ResultActions tenthAttempt = login(email, PASSWORD);
        failLogin(email, 9);
        ResultActions afterReset = login(email, PASSWORD);
        ResultActions otherAccount = login(lockedEmail, PASSWORD);

        // Assert
        tenthAttempt.andExpect(status().isOk());
        afterReset.andExpect(status().isOk());
        otherAccount.andExpect(status().isTooManyRequests());
    }

    private String registeredEmail() throws Exception {
        String email = uniqueEmail();
        register("Contratista Test", email).andExpect(status().isCreated());
        return email;
    }

    private void failLogin(String email, int times) throws Exception {
        for (int i = 0; i < times; i++) {
            login(email, WRONG_PASSWORD).andExpect(status().isUnauthorized());
        }
    }
}
