package at.tugraz.oop2;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.geotools.geometry.jts.JTS;
import org.geotools.referencing.CRS;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.geojson.GeoJsonReader;
import org.opengis.referencing.FactoryException;
import org.opengis.referencing.crs.CoordinateReferenceSystem;
import org.opengis.referencing.operation.MathTransform;
import org.opengis.referencing.operation.TransformException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.*;

public class GrpcServer extends RequestServiceGrpc.RequestServiceImplBase {
    public io.grpc.Server server;
    public List<Road> roads;
    public List<Amenity> amenities;

    public GrpcServer(int port) throws IOException {
        server = ServerBuilder.forPort(port)
                .addService(this)
                .build()
                .start();
        MapServiceServer.gServer = this;
    }

    private GRPCAmenity createGRPCAmenity(Amenity amenity){

        GRPCGeometry grpcGeometry = GRPCGeometry.newBuilder()
                .setData(String.valueOf(amenity.getGeom()))
                .build();

        return GRPCAmenity.newBuilder()
                .setId(amenity.getId())
                .setName(amenity.getName())
                .setGeom(grpcGeometry)
                .putAllTags(amenity.getTags())
                .setType(amenity.getType())
                .build();
    }

    private GRPCRoad createCRPCRoad(Road road){

        GRPCGeometry grpcGeometry = GRPCGeometry.newBuilder()
                .setData(String.valueOf(road.getGeom()))
                .build();

        GRPCRoad.Builder builder = GRPCRoad.newBuilder()
                .setName(road.getName())
                .setId(road.getId())
                .setGeom(grpcGeometry)
                .putAllTags(road.getTags())
                .setType(road.getType());


        if (road.getChild_ids() != null) {
            builder.addAllChildIds(road.getChild_ids());
        }
        else {
            builder.addAllChildIds(new ArrayList<>());
        }

        return builder.build();
    }

    @Override
    public void getAmenityById(AmenityByIdRequest request, StreamObserver<AmenityByIdResponse> responseObserver) {

        Long id = request.getId();

        Optional<Amenity> amenity = amenities.stream()
                .filter(a -> a.getId().equals(id))
                .findFirst();

        AmenityByIdResponse response = null;

        if (amenity.isEmpty()) { // Error
            response = AmenityByIdResponse.newBuilder()
                    .setStatusCode(404)
                    .setErrorMessage("Amenity with requested id: " + id  + " not found")
                    .build();
        }
        else { // Success
            response = AmenityByIdResponse.newBuilder()
                    .setAmenity(createGRPCAmenity(amenity.get()))
                    .setStatusCode(0)
                    .build();

            MapLogger.backendLogAmenityRequest(id.intValue());
        }

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void getAmenities(AmenitiesRequest request, StreamObserver<AmenitiesResponse> responseObserver) {
        List<Amenity> foundAmenities;
        if (request.hasPointD() && request.hasPointX() && request.hasPointY()) {
            foundAmenities = amenityByPoints(request);
        }

        else if (request.hasBboxBrX() && request.hasBboxBrY() && request.hasBboxTlX() && request.hasBboxTlY()) {
            foundAmenities = amenityByBbox(request);
        } else {
            throw new IllegalArgumentException("No filter provided");
        }

        int start = request.getPaging().getSkip();
        int end = Math.min(start + request.getPaging().getTake(), amenities.size());
        List<GRPCAmenity> am_page;

        if (end > foundAmenities.size()) {
            end = foundAmenities.size();
        }
        if (start < foundAmenities.size()) {
            am_page = foundAmenities.subList(start, end).stream().map(this::createGRPCAmenity).toList();
        } else {
            am_page = new ArrayList<>();
        }


        GRPCPaging paging = GRPCPaging.newBuilder()
                .setTake(request.getPaging().getTake())
                .setSkip(request.getPaging().getSkip())
                .setTotal(foundAmenities.size())
                .build();

        AmenitiesResponse response = AmenitiesResponse.newBuilder()
                .addAllAmenities(am_page)
                .setPaging(paging)
                .build();

        MapLogger.backendLogAmenitiesRequest();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    public List<Amenity> amenityByPoints(AmenitiesRequest request) {
        List<Amenity> found_amenities = amenities;
        String amenity = request.getAmenity();
        Point point = createTransformedPoint(request.getPointX(), request.getPointY());

        if (!amenity.equals("null") && !amenity.isEmpty()) {
            found_amenities = amenities.stream().filter(a -> a.getTags().containsValue(amenity)).toList();
        }

        found_amenities = found_amenities.stream()
            .filter(a -> Objects.requireNonNull(createTransformedGeometry(a.getGeom())).distance(point) <= request.getPointD())
            .toList();

        found_amenities = new ArrayList<>(found_amenities);
        found_amenities.sort(Comparator.comparing(Amenity::getId));

        return found_amenities;
    }

    private List<Amenity> amenityByBbox(AmenitiesRequest request) {
        List<Amenity> found_amenities = amenities;
        Polygon bbox = createTransformedBboxPolygon(request.getBboxTlX(), request.getBboxTlY(), request.getBboxBrX(), request.getBboxBrY());

        found_amenities = found_amenities.stream()
            .filter(a -> Objects.requireNonNull(createTransformedGeometry(a.getGeom())).intersects(bbox))
            .toList();

        found_amenities = new ArrayList<>(found_amenities);
        found_amenities.sort(Comparator.comparing(Amenity::getId));

        return found_amenities;
    }

    @Override
    public void getRoadById(RoadByIdRequest request, StreamObserver<RoadByIdResponse> responseObserver) {
        Long id = request.getId();


        Optional<Road> road = roads.stream()
                .filter(r -> r.getId().equals(id))
                .findFirst();

        RoadByIdResponse response = null;

        if (road.isEmpty()) { // Error
            response = RoadByIdResponse.newBuilder()
                    .setStatusCode(404)
                    .setErrorMessage("Road with requested id: " + id  + " not found")
                    .build();
        }
        else { // Success
            response = RoadByIdResponse.newBuilder()
                    .setRoad(createCRPCRoad(road.get()))
                    .setStatusCode(0)
                    .build();

            MapLogger.backendLogRoadRequest(id.intValue());
        }

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void getRoads(RoadsRequest request, StreamObserver<RoadsResponse> responseObserver) {
        List<Road> foundRoads = roads;

        Polygon bbox = createTransformedBboxPolygon(request.getBboxTlX(), request.getBboxTlY(), request.getBboxBrX(), request.getBboxBrY());
        foundRoads = foundRoads.stream()
            .filter(r -> Objects.requireNonNull(createTransformedGeometry(r.getGeom())).intersects(bbox))
            .toList();

        foundRoads = new ArrayList<>(foundRoads);
        foundRoads.sort(Comparator.comparing(Road::getId));

        int start = request.getPaging().getSkip();
        int end = Math.min(start + request.getPaging().getTake(), roads.size());
        List<GRPCRoad> pagedRoads;

        //TODO handle if skip is bigger than the list

        if (end > foundRoads.size()) {
            end = foundRoads.size();
        }
        if (start < foundRoads.size()) {
            pagedRoads = foundRoads.subList(start, end).stream().map(this::createCRPCRoad).toList();
        }
        else {
            pagedRoads = new ArrayList<>();
        }

        GRPCPaging paging = GRPCPaging.newBuilder()
                .setTake(request.getPaging().getTake())
                .setSkip(request.getPaging().getSkip())
                .setTotal(foundRoads.size())
                .build();

        RoadsResponse response = RoadsResponse.newBuilder()
                .addAllRoads(pagedRoads)
                .setPaging(paging)
                .build();

        MapLogger.backendLogRoadsRequest();

        responseObserver.onNext(response);
        responseObserver.onCompleted();

    }

    private Point createTransformedPoint(double x, double y) {
        try {
            CoordinateReferenceSystem source_crs = CRS.decode("EPSG:4326");
            CoordinateReferenceSystem target_crs = CRS.decode("EPSG:31256");
            MathTransform transform = CRS.findMathTransform(source_crs, target_crs, true);

            GeometryFactory geometryFactory = new GeometryFactory();
            return (Point) JTS.transform(geometryFactory.createPoint(new Coordinate(x, y)), transform);
        } catch (FactoryException | TransformException e) {
            return null;
        }
    }

    private Polygon createTransformedBboxPolygon (double tlX, double tlY, double brX, double brY) {
        try {
            CoordinateReferenceSystem source_crs = CRS.decode("EPSG:4326");
            CoordinateReferenceSystem target_crs = CRS.decode("EPSG:31256");
            MathTransform transform = CRS.findMathTransform(source_crs, target_crs, true);

            GeometryFactory geometryFactory = new GeometryFactory();
            Coordinate[] coordinates = new Coordinate[] {
                new Coordinate(tlX, tlY),
                new Coordinate(tlX, brY),
                new Coordinate(brX, brY),
                new Coordinate(brX, tlY),
                new Coordinate(tlX, tlY)
            };
            Polygon bbox = geometryFactory.createPolygon(coordinates);
            return (Polygon) JTS.transform(bbox, transform);
        } catch (FactoryException | TransformException e) {
            return null;
        }
    }

    private Geometry jsonToGeometry(ObjectNode json) {
        try {
            GeoJsonReader reader = new GeoJsonReader();
            String geoJson = json.toString();
            return reader.read(geoJson);
        } catch (ParseException e) {
            return null;
        }
    }

    private Geometry createTransformedGeometry(ObjectNode geom) {
        try {
            CoordinateReferenceSystem source_crs = CRS.decode("EPSG:4326");
            CoordinateReferenceSystem target_crs = CRS.decode("EPSG:31256");
            MathTransform transform = CRS.findMathTransform(source_crs, target_crs, true);

            return JTS.transform(jsonToGeometry(geom), transform);
        } catch (FactoryException | TransformException e) {
            return null;
        }
    }


}
