package at.tugraz.oop2;

import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Map;

@Getter
@AllArgsConstructor
public class Amenity {
    private String name;
    private Long id;
    private ObjectNode geom;
    private Map<String, String> tags;
    private String type;
}
