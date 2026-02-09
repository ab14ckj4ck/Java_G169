package at.tugraz.oop2;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
public class MapController {

    @GetMapping("/roads")
    public ResponseEntity<Wrapper> getRoads(
            @RequestParam(defaultValue = "50") int take,
            @RequestParam(defaultValue = "0") int skip,
            @RequestParam(name = "bbox.tl.x", required = false) Double bbox_tl_x,
            @RequestParam(name = "bbox.tl.y", required = false) Double bbox_tl_y,
            @RequestParam(name = "bbox.br.x", required = false) Double bbox_br_x,
            @RequestParam(name = "bbox.br.y", required = false) Double bbox_br_y,
            @RequestParam(name = "point.x", required = false) Double point_x,
            @RequestParam(name = "point.y", required = false) Double point_y,
            @RequestParam(name = "point.d", required = false) Double point_d,
            @RequestParam(required = false) String road
    ) {
        checkBoundaries(bbox_tl_x, bbox_tl_y, bbox_br_x, bbox_br_y, point_x, point_y, point_d);

        Wrapper filtered_roads = MapApplication.client.findRoads(take, skip, bbox_tl_x, bbox_tl_y, bbox_br_x, bbox_br_y, road);

        return ResponseEntity.ok(filtered_roads);
    }

    @GetMapping("/roads/{id}")
    public ResponseEntity<Road> findRoadById(@PathVariable Long id) {
        if (id == null || id < 0) {
            throw new IllegalArgumentException("ID out of range");
        }

        Road road = MapApplication.client.findRoadById(id);

        return ResponseEntity.ok(road);
    }

    @GetMapping("/amenities")
    public ResponseEntity<Wrapper> getAmenity(
            @RequestParam(defaultValue = "50") int take,
            @RequestParam(defaultValue = "0") int skip,
            @RequestParam(name = "bbox.tl.x", required = false) Double bbox_tl_x,
            @RequestParam(name = "bbox.tl.y", required = false) Double bbox_tl_y,
            @RequestParam(name = "bbox.br.x", required = false) Double bbox_br_x,
            @RequestParam(name = "bbox.br.y", required = false) Double bbox_br_y,
            @RequestParam(name = "point.x", required = false) Double point_x,
            @RequestParam(name = "point.y", required = false) Double point_y,
            @RequestParam(name = "point.d", required = false) Double point_d,
            @RequestParam(required = false) String amenity
    ) {
        checkBoundaries(bbox_tl_x, bbox_tl_y, bbox_br_x, bbox_br_y, point_x, point_y, point_d);
        if (amenity == null) {
            amenity = "null";
        }

        Wrapper filtered_amenities = MapApplication.client.findAmenities(take, skip, bbox_tl_x, bbox_tl_y, bbox_br_x, bbox_br_y, point_x, point_y, point_d, amenity);

        return ResponseEntity.ok(filtered_amenities);
    }

    @GetMapping("/amenities/{id}")
    public ResponseEntity<Amenity> findAmenityById(@PathVariable Long id) {
        if (id == null || id < 0) {
            throw new IllegalArgumentException("ID out of range");
        }

        Amenity amenity = MapApplication.client.findAmenityById(id);

        return ResponseEntity.ok(amenity);
    }

    private void checkBoundaries(Double tl_x, Double tl_y, Double br_x, Double br_y, Double point_x, Double point_y, Double point_d) {
        boolean bbox_provided = tl_x != null || tl_y != null || br_x != null || br_y != null;
        boolean point_provided = point_x != null || point_y != null || point_d != null;

        if (bbox_provided && point_provided) {
            throw new IllegalArgumentException("Either Bounding Box or Point parameters must be provided.");
        }

        if (bbox_provided) {
            if ((tl_x == null || tl_y == null || br_x == null || br_y == null)) {
                throw new IllegalArgumentException("Missing arguments in URL");
            }
            if (tl_x < -180 || tl_x > 180 || tl_y < -90 || tl_y > 90 || br_x < -180 || br_x > 180 || br_y < -90 || br_y > 90 ||
                    tl_x > br_x || tl_y < br_y) {
                throw new IllegalArgumentException("Invalid Boundaries!");
            }
        } else if (point_provided) {
            if (point_x == null || point_y == null || point_d == null) {
                throw new IllegalArgumentException("Missing arguments in URL");
            }
            if (point_x < -180 || point_x > 180 || point_y < -90 || point_y > 90 || point_d < 0) {
                throw new IllegalArgumentException("Invalid point coordinates!");
            }
        }
    }
}

