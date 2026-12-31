package com.agrometry.common.spatial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.locationtech.jts.algorithm.Orientation;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;

public final class PolygonMapper {

    private static final int WGS84 = 4326;
    private static final int MAX_POSITIONS = 5_000;
    private static final double MAX_EXTENT_DEGREES = 1;
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), WGS84);

    private PolygonMapper() {
    }

    public static Polygon toPolygon(GeoJsonPolygon geoJson) {
        List<List<List<Double>>> rings = geoJson.coordinates();
        if (!"Polygon".equals(geoJson.type()) || rings == null || rings.isEmpty()) {
            throw new InvalidGeometryException("El límite debe ser un GeoJSON de tipo Polygon con coordenadas");
        }
        if (rings.stream().mapToInt(ring -> ring == null ? 0 : ring.size()).sum() > MAX_POSITIONS) {
            throw new InvalidGeometryException("El polígono no puede superar los " + MAX_POSITIONS + " puntos");
        }

        LinearRing shell = toRing(rings.getFirst(), true);
        LinearRing[] holes = rings.stream().skip(1).map(ring -> toRing(ring, false)).toArray(LinearRing[]::new);
        Polygon polygon = GEOMETRY_FACTORY.createPolygon(shell, holes);
        Envelope extent = polygon.getEnvelopeInternal();
        if (extent.getWidth() > MAX_EXTENT_DEGREES || extent.getHeight() > MAX_EXTENT_DEGREES) {
            throw new InvalidGeometryException("El polígono es demasiado grande para ser un lote: revisá las coordenadas");
        }
        if (!polygon.isValid()) {
            throw new InvalidGeometryException("El polígono no es válido: sus lados se cruzan o no encierran un área");
        }
        return polygon;
    }

    public static GeoJsonPolygon toGeoJson(Polygon polygon) {
        List<List<List<Double>>> rings = new ArrayList<>();
        rings.add(toPositions(polygon.getExteriorRing()));
        for (int i = 0; i < polygon.getNumInteriorRing(); i++) {
            rings.add(toPositions(polygon.getInteriorRingN(i)));
        }
        return new GeoJsonPolygon("Polygon", rings);
    }

    private static LinearRing toRing(List<List<Double>> positions, boolean counterClockwise) {
        if (positions == null || positions.size() < 4) {
            throw new InvalidGeometryException("Cada anillo del polígono necesita al menos cuatro puntos");
        }
        Coordinate[] coordinates = positions.stream().map(PolygonMapper::toCoordinate).toArray(Coordinate[]::new);
        if (!coordinates[0].equals2D(coordinates[coordinates.length - 1])) {
            throw new InvalidGeometryException("El polígono debe estar cerrado: el primer y el último punto deben coincidir");
        }

        // GeoJSON (RFC 7946) pide borde exterior antihorario y huecos en sentido horario.
        LinearRing ring = GEOMETRY_FACTORY.createLinearRing(coordinates);
        return Orientation.isCCW(coordinates) == counterClockwise ? ring : ring.reverse();
    }

    private static Coordinate toCoordinate(List<Double> position) {
        if (position == null || position.size() < 2 || position.get(0) == null || position.get(1) == null) {
            throw new InvalidGeometryException("Cada punto debe tener longitud y latitud");
        }
        double longitude = position.get(0);
        double latitude = position.get(1);
        if (!(Math.abs(longitude) <= 180 && Math.abs(latitude) <= 90)) {
            throw new InvalidGeometryException("Hay puntos fuera de rango: el orden es [longitud, latitud]");
        }
        return new Coordinate(longitude, latitude);
    }

    private static List<List<Double>> toPositions(LinearRing ring) {
        return Arrays.stream(ring.getCoordinates())
                .map(coordinate -> List.of(coordinate.getX(), coordinate.getY()))
                .toList();
    }
}
