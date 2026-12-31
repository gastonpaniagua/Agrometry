package com.agrometry.fleet.dto;

import com.agrometry.common.spatial.GeoJsonPolygon;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateFieldRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 60) String currentCrop,
        @Size(max = 1000) String notes,
        @NotNull GeoJsonPolygon boundary,
        @NotNull Boolean active) {
}
