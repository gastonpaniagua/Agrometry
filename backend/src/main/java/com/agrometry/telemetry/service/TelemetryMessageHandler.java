package com.agrometry.telemetry.service;

import com.agrometry.telemetry.dto.TelemetryPayload;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TelemetryMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(TelemetryMessageHandler.class);
    private static final Pattern TOPIC =
            Pattern.compile("org/([0-9a-fA-F-]{36})/devices/([A-Za-z0-9_-]{1,60})/telemetry");

    private final TelemetryIngestionService ingestionService;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    public TelemetryMessageHandler(
            TelemetryIngestionService ingestionService, JsonMapper jsonMapper, Validator validator) {
        this.ingestionService = ingestionService;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Los mensajes inválidos se registran y descartan; solo se propagan los errores de infraestructura. */
    public void handle(String topic, byte[] body) {
        Instant receivedAt = Instant.now();
        try {
            Matcher matcher = TOPIC.matcher(topic);
            if (!matcher.matches()) {
                throw new TelemetryRejectedException("el tópico no tiene el formato esperado");
            }
            UUID organizationId = parseOrganizationId(matcher.group(1));
            TelemetryPayload payload = parse(body);
            boolean stored = ingestionService.ingest(organizationId, matcher.group(2), payload, receivedAt);
            if (!stored) {
                log.debug("Mensaje duplicado ignorado en {}", topic);
            }
        } catch (TelemetryRejectedException exception) {
            log.warn("Telemetría descartada en {}: {}", topic.replaceAll("\\p{Cntrl}", "?"), exception.getMessage());
        }
    }

    private static UUID parseOrganizationId(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new TelemetryRejectedException("el identificador de organización no es válido");
        }
    }

    private TelemetryPayload parse(byte[] body) {
        TelemetryPayload payload;
        try {
            payload = jsonMapper.readValue(body, TelemetryPayload.class);
        } catch (JacksonException exception) {
            throw new TelemetryRejectedException("el contenido no es un JSON válido");
        }
        if (payload == null) {
            throw new TelemetryRejectedException("el mensaje está vacío");
        }

        Set<ConstraintViolation<TelemetryPayload>> violations = validator.validate(payload);
        if (!violations.isEmpty()) {
            throw new TelemetryRejectedException(violations.stream()
                    .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; ")));
        }
        return payload;
    }
}
