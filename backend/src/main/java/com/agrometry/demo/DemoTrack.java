package com.agrometry.demo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.util.AffineTransformation;
import org.locationtech.jts.geom.util.NoninvertibleTransformationException;

/**
 * Recorrido ficticio de un lote en pasadas paralelas a su lado más largo, como el simulador. Empieza por el lado
 * opuesto: así, lo que trabaja el simulador suma superficie nueva a una orden ya avanzada.
 */
final class DemoTrack {

    private static final double METERS_PER_DEGREE = 111_320;

    /** @param working false en el giro con el que empieza cada pasada */
    record Point(double longitude, double latitude, boolean working) {
    }

    private DemoTrack() {
    }

    /**
     * @param share parte del lote que se recorre, de 0 a 1
     * @param stepM metros entre dos puntos
     */
    static List<Point> through(Polygon boundary, double widthM, double share, double stepM) {
        AffineTransformation toPlane = planeAlongLongestSide(boundary);
        AffineTransformation toGeographic = inverseOf(toPlane);
        Geometry plane = toPlane.transform(boundary);
        double pendingM2 = plane.getArea() * share;

        List<Point> points = new ArrayList<>();
        boolean forward = true;
        double lowest = plane.getEnvelopeInternal().getMinY();
        for (double y = plane.getEnvelopeInternal().getMaxY() - widthM / 2; y > lowest && pendingM2 > 0; y -= widthM) {
            for (LineString pass : passesAt(plane, y, widthM, forward)) {
                addPass(points, pass, forward, stepM, toGeographic);
                pendingM2 -= pass.getLength() * widthM;
            }
            forward = !forward;
        }
        return points;
    }

    private static List<LineString> passesAt(Geometry plane, double y, double widthM, boolean forward) {
        double left = plane.getEnvelopeInternal().getMinX() - 1;
        double right = plane.getEnvelopeInternal().getMaxX() + 1;
        Geometry row = plane.intersection(plane.getFactory().createLineString(
                new Coordinate[] {new Coordinate(left, y), new Coordinate(right, y)}));
        Comparator<LineString> leftToRight = Comparator.comparingDouble(pass -> pass.getEnvelopeInternal().getMinX());
        return IntStream.range(0, row.getNumGeometries())
                .mapToObj(row::getGeometryN)
                .filter(LineString.class::isInstance)
                .map(LineString.class::cast)
                .filter(pass -> pass.getLength() > 2 * widthM)
                .sorted(forward ? leftToRight : leftToRight.reversed())
                .toList();
    }

    private static void addPass(
            List<Point> points, LineString pass, boolean forward, double stepM, AffineTransformation toGeographic) {
        double left = pass.getEnvelopeInternal().getMinX();
        double right = pass.getEnvelopeInternal().getMaxX();
        double y = pass.getCoordinateN(0).y;
        points.add(point(forward ? left : right, y, false, toGeographic));
        for (double traveled = 0; traveled < right - left; traveled += stepM) {
            points.add(point(forward ? left + traveled : right - traveled, y, true, toGeographic));
        }
        points.add(point(forward ? right : left, y, true, toGeographic));
    }

    private static Point point(double x, double y, boolean working, AffineTransformation toGeographic) {
        Coordinate position = toGeographic.transform(new Coordinate(x, y), new Coordinate());
        return new Point(position.x, position.y, working);
    }

    /** Plano local en metros, con el lado más largo en horizontal. */
    private static AffineTransformation planeAlongLongestSide(Polygon boundary) {
        Coordinate origin = boundary.getExteriorRing().getCoordinateN(0);
        AffineTransformation plane = AffineTransformation.translationInstance(-origin.x, -origin.y)
                .scale(METERS_PER_DEGREE * Math.cos(Math.toRadians(origin.y)), METERS_PER_DEGREE);

        Coordinate[] corners = plane.transform(boundary.getExteriorRing()).getCoordinates();
        int longest = IntStream.range(1, corners.length)
                .boxed()
                .max(Comparator.comparingDouble(corner -> corners[corner - 1].distance(corners[corner])))
                .orElseThrow();
        Coordinate start = corners[longest - 1];
        Coordinate end = corners[longest];
        return plane.rotate(-Math.atan2(end.y - start.y, end.x - start.x));
    }

    private static AffineTransformation inverseOf(AffineTransformation transformation) {
        try {
            return transformation.getInverse();
        } catch (NoninvertibleTransformationException exception) {
            throw new IllegalStateException("El lote no tiene superficie", exception);
        }
    }
}
