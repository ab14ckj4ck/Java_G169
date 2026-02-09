package at.tugraz.oop2;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.Getter;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.io.geojson.GeoJsonWriter;

import java.util.HashMap;
import java.util.Map;
import java.util.List;

public class Entities {
    @Getter
    public HashMap<String, Amenity> amenities_ = new HashMap<>();
    @Getter
    public HashMap<String, Road> roads_ = new HashMap<>();

    private final geomHandler geom_handler_;
    private final SaxParser parser_handler_;

    public Entities(geomHandler geom_handler, SaxParser parser_handler) {
        geom_handler_ = geom_handler;
        parser_handler_ = parser_handler;
    }

    public void build() {
        buildAmenities();
        buildRoads();

    }

    private void buildAmenities() {
        AmenityFromPoint();
        AmenityFromPolygon();
        AmenityFromMultiPolygon();
    }

    private void AmenityFromPoint(){
        for (String point_id : geom_handler_.getPoints().keySet()) {
            Node node = parser_handler_.getNodes().get(point_id);
            if (node != null && node.getTags_().containsKey("amenity")) {
                String name = node.getTags_().getOrDefault("name", "");
                Long id = Long.valueOf(node.getId_());

                Coordinate coordinate = new Coordinate(node.getLon_(), node.getLat_());

                Geometry geom = new GeometryFactory().createPoint(coordinate);



                Amenity amenity = new Amenity(name, id, createGeoJsonNode(geom), node.getTags_(), node.getTags_().get("amenity"));
                amenities_.put(point_id, amenity);
            }

        }
    }

    private void AmenityFromPolygon() {
        for (String p_id : geom_handler_.getPolygons().keySet()) {
            Way way = parser_handler_.getWays().get(p_id);
            if (way != null && way.getTags_().containsKey("amenity")) {
                String name = way.getTags_().getOrDefault("name", "");
                Long id = Long.valueOf(way.getId_());

                Geometry geom = geom_handler_.getPolygons().get(p_id);
                Amenity amenity = new Amenity(name, id, createGeoJsonNode(geom), way.getTags_(), way.getTags_().get("amenity"));
                amenities_.put(p_id, amenity);
            }

        }
    }

    private void AmenityFromMultiPolygon()  {
        for (String mp_id : geom_handler_.getMultipolygons().keySet()) {
            Relation relation = parser_handler_.getRelations().get(mp_id);
            if (relation != null && relation.getTags_().containsKey("amenity")) {
                String name = relation.getTags_().getOrDefault("name", "");
                Long id = Long.valueOf(relation.getId_());
                MultiPolygon multiPolygon = geom_handler_.getMultipolygons().get(mp_id);

                Geometry geom = multiPolygon;
                Amenity amenity = new Amenity(name, id, createGeoJsonNode(geom), relation.getTags_(), relation.getTags_().get("amenity"));
                amenities_.put(mp_id, amenity);
            }

        }
    }

    private void buildRoads() {
        RoadFromPoint();
        RoadFromLineString();
        RoadFromMultiLineString();
        RoadFromPolygon();
    }

    private void RoadFromLineString() {
        for (String line_id : geom_handler_.getLineStrings().keySet()) {
            Way way = parser_handler_.getWays().get(line_id);
            if (way != null && way.getTags_().containsKey("highway")) {

                String name = way.getTags_().getOrDefault("name", "");
                Long id = Long.valueOf(way.getId_());
                LineString lineString = geom_handler_.getLineStrings().get(line_id);

                Geometry geom = lineString;
                List<Long> child_ids = way.getNode_ref_().stream().map(Long::valueOf).toList();

                Road road = new Road(name, id, createGeoJsonNode(geom), way.getTags_(), way.getTags_().get("highway"), child_ids);
                roads_.put(line_id, road);
            }

        }
    }

    private void RoadFromMultiLineString() {
        for (String mline_id : geom_handler_.getMultiLineStrings().keySet()) {
            Relation relation = parser_handler_.getRelations().get(mline_id);
            if (relation != null && relation.getTags_().containsKey("highway")) {

                String name = relation.getTags_().getOrDefault("name", "");
                Long id = Long.valueOf(relation.getId_());
                MultiLineString multiLineString = geom_handler_.getMultiLineStrings().get(mline_id);

                Geometry geom = multiLineString;
                List<Long> child_ids = relation.getMembers_()
                    .stream()
                    .filter(member -> member.member_type_().equals("way"))
                    .map(member -> Long.valueOf(member.ref_()))
                    .toList();

                Road road = new Road(name, id, createGeoJsonNode(geom), relation.getTags_(), relation.getTags_().get("highway"), child_ids);
                roads_.put(mline_id, road);
            }

        }
    }

    private void RoadFromPoint() {
        for (String point_id : geom_handler_.getPoints().keySet()) {
            Node node = parser_handler_.getNodes().get(point_id);
            if (node != null && node.getTags_().containsKey("highway")) {
                String name = node.getTags_().getOrDefault("name", "");
                Long id = Long.valueOf(node.getId_());


                Coordinate coordinate = new Coordinate(node.getLon_(), node.getLat_());

                Geometry geom = new GeometryFactory().createPoint(coordinate);

                Road road = new Road(name, id, createGeoJsonNode(geom), node.getTags_(), node.getTags_().get("highway"), List.of(id));
                roads_.put(point_id, road);
            }
        }
    }

    private void RoadFromPolygon() {
        for (String p_id : geom_handler_.getPolygons().keySet()) {
            Way way = parser_handler_.getWays().get(p_id);
            if (way != null && way.getTags_().containsKey("highway")) {
                String name = way.getTags_().getOrDefault("name", "");
                Long id = Long.valueOf(way.getId_());

                Polygon polygon = geom_handler_.getPolygons().get(p_id);

                Geometry geom = polygon;

                List<Long> child_ids = way.getNode_ref_().stream().map(Long::valueOf).toList();

                Road road = new Road(name, id, createGeoJsonNode(geom), way.getTags_(), way.getTags_().get("highway"), child_ids);
                roads_.put(p_id, road);
            }
        }
    }

    private ObjectNode createGeoJsonNode(Geometry geom){
        GeoJsonWriter writer = new GeoJsonWriter();
        ObjectNode geoJsonNode = null;

        try {
            geoJsonNode = new ObjectMapper().readValue(writer.write(geom).toString(), ObjectNode.class);
        } catch (JsonProcessingException e) {
            //should never happen
            throw new RuntimeException(e);
        }
        return geoJsonNode;
    }
}
