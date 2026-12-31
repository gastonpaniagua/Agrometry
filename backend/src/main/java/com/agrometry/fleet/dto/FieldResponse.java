package com.agrometry.fleet.dto;

import com.agrometry.common.spatial.GeoJsonPolygon;
import com.agrometry.common.spatial.PolygonMapper;
import com.agrometry.fleet.entity.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FieldResponse(
        UUID id,
        UUID establishmentId,
        String establishmentName,
        String name,
        String currentCrop,
        String notes,
        BigDecimal areaHectares,
        GeoJsonPolygon boundary,
        boolean active,
        Instant createdAt) {

    public static FieldResponse from(Field field) {
        return new FieldResponse(
                field.getId(),
                field.getEstablishment().getId(),
                field.getEstablishment().getName(),
                field.getName(),
                field.getCurrentCrop(),
                field.getNotes(),
                field.getAreaHectares(),
                PolygonMapper.toGeoJson(field.getBoundary()),
                field.isActive(),
                field.getCreatedAt());
    }
}
