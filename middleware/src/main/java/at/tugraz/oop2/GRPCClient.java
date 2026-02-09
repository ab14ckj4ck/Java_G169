package at.tugraz.oop2;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKTReader;
import org.locationtech.jts.io.geojson.GeoJsonWriter;

import java.util.Collection;
import java.util.List;

public class GRPCClient {
    private final ManagedChannel channel;
    private final RequestServiceGrpc.RequestServiceBlockingStub blockingStub;

    public GRPCClient(String target) {
        this.channel = ManagedChannelBuilder.forTarget(target)
                .usePlaintext()
                .build();
        this.blockingStub = RequestServiceGrpc.newBlockingStub(channel);
    }


    private ObjectNode createGeom(GRPCGeometry grpcGeom) {
        ObjectNode geoJsonNode = null;
        try {
            geoJsonNode = new ObjectMapper().readValue(grpcGeom.getData(), ObjectNode.class);
        } catch (JsonProcessingException e) {
            //should never happen
            throw new RuntimeException(e);
        }
        return geoJsonNode;

    }

    private Amenity createAmenity(GRPCAmenity grpcAmenity) {
        return new Amenity(grpcAmenity.getName(), grpcAmenity.getId(), createGeom(grpcAmenity.getGeom()), grpcAmenity.getTagsMap(), grpcAmenity.getType());
    }

    private Road createRoad(GRPCRoad grpcRoad) {
        return new Road(grpcRoad.getName(), grpcRoad.getId(), createGeom(grpcRoad.getGeom()), grpcRoad.getTagsMap(), grpcRoad.getType(), grpcRoad.getChildIdsList());
    }

    private Paging createPaging(GRPCPaging grpcPaging) {
        return new Paging(grpcPaging.getTake(), grpcPaging.getTotal(), grpcPaging.getSkip());
    }

    private void checkForExceptions(long statusCode, String errorMessage) {
        if (statusCode != 0) {
            switch ((int) statusCode) {
                case 400:
                    throw new IllegalArgumentException(errorMessage);
                case 404:
                    throw new ResourceNotFoundException(errorMessage);
                case 500:
                    throw new RuntimeException("Internal Server Error: " + errorMessage);
                default:
                    throw new RuntimeException("Unknown error occurred: " + errorMessage);
            }
        }
    }

    public Amenity findAmenityById(Long id) {
        AmenityByIdRequest request = AmenityByIdRequest.newBuilder()
                .setId(id)
                .build();

        AmenityByIdResponse response = blockingStub.getAmenityById(request);

        checkForExceptions(response.getStatusCode(), response.getErrorMessage());

        GRPCAmenity grpcAmenity = response.getAmenity();
        return createAmenity(grpcAmenity);
    }

    public Road findRoadById(Long id) {
        RoadByIdRequest request = RoadByIdRequest.newBuilder()
                .setId(id)
                .build();

        RoadByIdResponse response = blockingStub.getRoadById(request);

        checkForExceptions(response.getStatusCode(), response.getErrorMessage());

        GRPCRoad grpcRoad = response.getRoad();
        return createRoad(grpcRoad);
    }

    public Wrapper findAmenities(
            int take,
            int skip,
            Double bbox_tl_x,
            Double bbox_tl_y,
            Double bbox_br_x,
            Double bbox_br_y,
            Double point_x,
            Double point_y,
            Double point_d,
            String amenity) {

        GRPCPaging paging = GRPCPaging.newBuilder()
                .setTake(take)
                .setTotal(0)
                .setSkip(skip)
                .build();
        
        AmenitiesRequest request;
        
        if (point_x == null && point_y == null && point_d == null) {
            request = AmenitiesRequest.newBuilder()
                    .setBboxTlX(bbox_tl_x)
                    .setBboxTlY(bbox_tl_y)
                    .setBboxBrX(bbox_br_x)
                    .setBboxBrY(bbox_br_y)
                    .setAmenity(amenity)
                    .setPaging(paging)
                    .build();
        } else {
            request = AmenitiesRequest.newBuilder()
                    .setPointX(point_x)
                    .setPointY(point_y)
                    .setPointD(point_d)
                    .setAmenity(amenity)
                    .setPaging(paging)
                    .build();
        }

        AmenitiesResponse res = blockingStub.getAmenities(request);

        Wrapper wrapper = new Wrapper(res.getAmenitiesList().stream().map(this::createAmenity), createPaging(res.getPaging()));

        return wrapper;
    }

    public Wrapper findRoads(
            int take,
            int skip,
            Double bbox_tl_x,
            Double bbox_tl_y,
            Double bbox_br_x,
            Double bbox_br_y,
            String road) {

        GRPCPaging paging = GRPCPaging.newBuilder()
                .setTake(take)
                .setTotal(0)
                .setSkip(skip)
                .build();

        RoadsRequest request = RoadsRequest.newBuilder()
                .setBboxTlX(bbox_tl_x)
                .setBboxTlY(bbox_tl_y)
                .setBboxBrX(bbox_br_x)
                .setBboxBrY(bbox_br_y)
                .setPaging(paging)
                .build();

        RoadsResponse res = blockingStub.getRoads(request);

        Wrapper wrapper = new Wrapper(res.getRoadsList().stream().map(this::createRoad), createPaging(res.getPaging()));

        return wrapper;
    }


}
