package com.agrometry.common.spatial;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(example = """
        {"type": "Polygon", "coordinates": [[[-64.00, -32.01], [-63.99, -32.01], [-63.99, -32.00], \
        [-64.00, -32.00], [-64.00, -32.01]]]}""")
public record GeoJsonPolygon(
        String type,
        @Schema(description = "Anillos de posiciones [longitud, latitud]; el primero es el borde exterior")
        List<List<List<Double>>> coordinates) {
}
