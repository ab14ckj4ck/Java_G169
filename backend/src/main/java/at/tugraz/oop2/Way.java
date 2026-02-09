package at.tugraz.oop2;

import lombok.AllArgsConstructor;
import lombok.Getter;
import java.util.*;

@Getter
@AllArgsConstructor
public class Way {
    private String id_;
    private ArrayList<String> node_ref_;
    private HashMap<String, String> tags_;
    
    public void addTag(String key, String value) {
        tags_.put(key, value);
    }
    
    public void addNodeRef(String node_ref) {
        node_ref_.add(node_ref);
    }

    // Echte Road Klasse verwenden, nicht grpc road
/*    public Road toRoad(HashMap <String, Node> nodes) {

        ArrayList<double[]> nodeCoordinates = node_ref_.stream()
                .map(nodes::get)
                .filter(Objects::nonNull)
                .map(node -> new double[]{node.getLat_(), node.getLon_()}) // lat lon evtl falsch rum
                .collect(Collectors.toCollection(ArrayList::new));

        Map<String, String> properties = Map.of("name", "EPSG:0"); // hier evtl eben das hier einsetzen: EPSG:4326 to EPSG:31256

        Crs crs = new Crs("name", properties);

        Geom geom = new Geom("LineString", nodeCoordinates, crs);

        ArrayList<Long> child_ids = node_ref_.stream()
                .map(Long::parseLong)
                .collect(Collectors.toCollection(ArrayList::new));

        return new Road(tags_.getOrDefault("name", ""), Long.parseLong(id_), geom, tags_, tags_.get("highway"), child_ids); //todo empty string hier richtig?

    }*/
    
}
