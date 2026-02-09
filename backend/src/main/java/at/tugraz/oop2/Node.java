package at.tugraz.oop2;

import lombok.AllArgsConstructor;
import lombok.Getter;
import java.util.HashMap;

@Getter
@AllArgsConstructor
public class Node {
    private String id_;
    private double lat_;
    private double lon_;
    private HashMap <String, String> tags_ ;
    
    public void addTag(String key, String value) {
        tags_.put(key, value);
    }

/*    public Amenity toAmenity(){
        Map<String, String> properties = Map.of("name", "EPSG:0"); // hier evtl eben das hier einsetzen: EPSG:4326 to EPSG:31256
        Crs crs = new Crs("name", properties);

        List<Double> coords = new ArrayList<>();
        coords.add(lon_);
        coords.add(lat_);

        Geom geom = new Geom("Point", coords, crs);

        return new Amenity(tags_.getOrDefault("name", ""), Long.parseLong(id_), geom, tags_, tags_.get("amenity")); //todo empty string hier richtig?
    }*/

}
