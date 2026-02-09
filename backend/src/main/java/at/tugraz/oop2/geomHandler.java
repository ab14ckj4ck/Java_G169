package at.tugraz.oop2;

import java.util.ArrayList;
import java.util.HashMap;

import lombok.Getter;
import org.locationtech.jts.geom.*;

public class geomHandler {
    // only for internal use
    @Getter
    private final HashMap<String, Node> l_nodes_;
    @Getter
    private final HashMap<String, Way> l_ways_;
    private final HashMap<String, Relation> l_relations;

    private final HashMap<String, Way> l_point_ways_;
    private final HashMap<String, Way> l_line_ways_;
    private final HashMap<String, Way> l_polygon_ways_;

    private final GeometryFactory factory_;

    // for external use
    public HashMap<String, Point> points_;
    public HashMap<String, LineString> line_strings_;
    public HashMap<String, Polygon> polygons_;

    public HashMap<String, MultiPolygon> multipolygons_;
    public HashMap<String, MultiLineString> multiLineStrings_;

    public geomHandler(HashMap<String, Node> nodes, HashMap<String, Way> ways, HashMap<String, Relation> relations) {
        l_nodes_ = nodes;
        l_ways_ = ways;
        l_relations = relations;

        points_ = new HashMap<>();
        line_strings_ = new HashMap<>();
        polygons_ = new HashMap<>();

        l_point_ways_ = new HashMap<>();
        l_line_ways_ = new HashMap<>();
        l_polygon_ways_ = new HashMap<>();

        multipolygons_ = new HashMap<>();
        multiLineStrings_ = new HashMap<>();

        factory_ = new GeometryFactory();
    }

    public void build() {
        try {
            filterInput();

            createPoints();

            divideWays();

            createLineStrings();
            createPolygons();


            createRelations();
        } catch (InvalidMemberType | Exception e) {
            e.printStackTrace();
        }
    }

    public HashMap<String, Point> getPoints() {
        return points_;
    }

    public HashMap<String, LineString> getLineStrings() {
        return line_strings_;
    }

    public HashMap<String, Polygon> getPolygons() {
        return polygons_;
    }

    public HashMap<String, MultiPolygon> getMultipolygons() {
        return multipolygons_;
    }

    public HashMap<String, MultiLineString> getMultiLineStrings() {
        return multiLineStrings_;
    }

    private void filterInput() throws InputDataNull {
        if (l_nodes_ == null || l_ways_ == null || l_relations == null) {
            throw new InputDataNull("Input data is null");
        }

        filterNodes();
        filterWays();
        filterRelations();
    }

    private void filterNodes() {
        l_nodes_.values().removeIf(
                node -> node.getId_() == null
                        || node.getLat_() < -90 || node.getLat_() > 90
                        || node.getLon_() < -180 || node.getLon_() > 180);
    }

    private void filterWays() {
        l_ways_.values().removeIf(
                way -> way.getId_() == null
                        || way.getNode_ref_().isEmpty()
                        || way.getNode_ref_().size() < 2
                        || !way.getNode_ref_().stream().allMatch(l_nodes_::containsKey));
    }

    private void filterRelations() {
        l_relations.values().removeIf(relation -> relation.getId_() == null
                || relation.getMembers_().isEmpty());

        l_relations.values().removeIf(relation ->
                !relation.getMembers_().stream().allMatch(member -> {
                    if (member.member_type_().equals("way")) {
                        return l_ways_.containsKey(member.ref_());
                    } else if (member.member_type_().equals("node")) {
                        return l_nodes_.containsKey(member.ref_());
                    }
                    // Ungültiger Typ von member_type_
                    return false;
                })
        );
    }

    private void createPoints() {
        for (Node node : l_nodes_.values()) {
            if (node == null) throw new NullPointerException("createPoints: node is null");

            Coordinate coord = new Coordinate(node.getLon_(), node.getLat_());
            Point point = factory_.createPoint(coord);
            points_.put(node.getId_(), point);
        }
    }

    private void divideWays() {
        for (Way way : l_ways_.values()) {
            if (way.getNode_ref_().size() < 2) {
                throw new IllegalArgumentException("divideWays: way has less than 2 nodes");
            }

            if (way.getNode_ref_().get(0).equals(way.getNode_ref_().get(way.getNode_ref_().size() - 1))) {
                l_polygon_ways_.put(way.getId_(), way);
            } else {
                l_line_ways_.put(way.getId_(), way);
            }
        }
    }

    private void createLineStrings() {
        for (Way way : l_line_ways_.values()) {
            Coordinate[] coord = getCoordinates(way);
            LineString line = factory_.createLineString(coord);
            line_strings_.put(way.getId_(), line);
        }
    }

    private void createPolygons() {
        for (Way way : l_polygon_ways_.values()) {
            Coordinate[] coord = getCoordinates(way);
            Polygon polygon = factory_.createPolygon(coord);
            polygons_.put(way.getId_(), polygon);
        }
    }

    private Coordinate[] getCoordinates(Way way) {
        Coordinate[] coord = new Coordinate[way.getNode_ref_().size()];
        for (int i = 0; i < way.getNode_ref_().size(); i++) {
            Node node = l_nodes_.get(way.getNode_ref_().get(i));
            if (node == null) throw new NullPointerException("getCoordinates: referenced node of a way " + way.getId_() + " is null");

            coord[i] = new Coordinate(node.getLon_(), node.getLat_());
        }
        return coord;
    }

    private void createRelations() throws InvalidMemberType {
        for (Relation r : l_relations.values()) {

            // wenn eine relation "outline" oder "part als member hat dann angeblich skippen
            // die brauchen wir nicht bearbeiten TODO hinterfragen ob das stimmt
            if (skipUnwantedRelation(r)) {
                continue;
            }

            // wenn der tag multipolygon ist dann machen wir gleich eins
            String type = r.getTags_().get("type");

            if ("multipolygon".equals(type)) {
                createMultiPolygon(r);
            } else {
                // wenn unser type kein multipolygon ist machen wir stattdessen MultiLineStrings
                createMultiLineStringGeo(r);
            }
        }
    }

    private boolean skipUnwantedRelation(Relation relation) {
        for (RelationTriple member : relation.getMembers_()) {
            if (member.role_().equals("outline") || member.role_().equals("part")) {
                return true;
            }
        }

        return false;
    }

    private void createMultiPolygon(Relation relation) throws InvalidMemberType {
        ArrayList<Polygon> outerPolygons = new ArrayList<>();
        ArrayList<Polygon> innerPolygons = new ArrayList<>();
        ArrayList<Polygon> completed_polygons = new ArrayList<>();

        //Sammelt inner und outer polygone aus den membern der relation
        for (RelationTriple member : relation.getMembers_()) {
            if (!member.member_type_().equals("way")) {
                throw new InvalidMemberType("Invalid member type " + member.member_type_() + " for relation " + relation.getId_());
            }

            Polygon polygon = polygons_.get(member.ref_());
            if (polygon == null) {
                throw new InvalidMemberType("Polygon not found: " + member.ref_());
            }

            //Polygons einsortieren je nach art
            switch (member.role_()) {
                case "outer":
                    outerPolygons.add(polygon);
                    break;
                case "inner":
                    innerPolygons.add(polygon);
                    break;
                default:
                    throw new InvalidMemberType("Role not found: " + member.ref_());
            }
        }

        // Erstellt aus einem outer polygon und allen inner polygons die es enthält ein neues polygon mit holes
        for (Polygon outer : outerPolygons) {
            ArrayList<LinearRing> holes = new ArrayList<>();
            for (Polygon inner : innerPolygons) {
                if (outer.contains(inner)) {
                    holes.add(inner.getExteriorRing());
                }
            }

            Polygon polygon_with_holes = factory_.createPolygon(outer.getExteriorRing(), holes.toArray(new LinearRing[0]));
            completed_polygons.add(polygon_with_holes);
        }

        MultiPolygon multiPolygon = factory_.createMultiPolygon(completed_polygons.toArray(new Polygon[0]));
        multipolygons_.put(relation.getId_(), multiPolygon);
    }

    private void createMultiLineStringGeo(Relation relation) throws InvalidMemberType {
        ArrayList<LineString> line_strings = new ArrayList<>();

        //Sammelt alle linestrings aus den membern der relation
        for (RelationTriple member : relation.getMembers_()) {
            if (!member.member_type_().equals("way")) {
                throw new InvalidMemberType("Invalid member type " + member.member_type_() + " for relation " + relation.getId_());
            }

            LineString line = line_strings_.get(member.ref_());
            if (line == null) {
                throw new InvalidMemberType("LineString not found: " + member.ref_());
            }

            line_strings.add(line);
        }

        MultiLineString multiLineString = factory_.createMultiLineString(line_strings.toArray(new LineString[0]));
        multiLineStrings_.put(relation.getId_(), multiLineString);
    }

}
