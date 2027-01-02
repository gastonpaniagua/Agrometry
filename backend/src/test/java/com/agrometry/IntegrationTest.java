package com.agrometry;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.TimeZone;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = "agrometry.jwt.secret=clave-solo-para-tests-de-al-menos-32-caracteres")
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ManualTicker.class})
public abstract class IntegrationTest {

    protected static final String PASSWORD = "Cosecha-2026";
    protected static final String MQTT_BACKEND_PASSWORD = "backend-test";
    protected static final String MQTT_SIMULATOR_PASSWORD = "simulator-test";

    static {
        // Los tests no pasan por main(), que es donde la aplicación fija UTC.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    @Autowired
    protected MockMvc mockMvc;

    protected static String uniqueEmail() {
        return UUID.randomUUID() + "@agrometry.test";
    }

    protected ResultActions register(String organizationName, String email) throws Exception {
        return mockMvc.perform(json(post("/api/auth/register"), """
                {"organizationName": "%s", "fullName": "Ana Admin", "email": "%s", "password": "%s"}
                """.formatted(organizationName, email, PASSWORD)));
    }

    protected ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(json(post("/api/auth/login"), """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password)));
    }

    protected String registerAdminToken() throws Exception {
        return read(register("Contratista Test", uniqueEmail()).andExpect(status().isCreated()), "$.accessToken");
    }

    protected ResultActions createUser(String token, String email, String role) throws Exception {
        return mockMvc.perform(authorized(json(post("/api/users"), """
                {"fullName": "Juan Operador", "email": "%s", "password": "%s", "role": "%s"}
                """.formatted(email, PASSWORD, role)), token));
    }

    protected String organizationIdOf(String token) throws Exception {
        return read(mockMvc.perform(authorized(get("/api/auth/me"), token)), "$.organizationId");
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    protected static String read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }
}
