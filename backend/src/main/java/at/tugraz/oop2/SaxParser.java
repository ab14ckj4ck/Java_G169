package at.tugraz.oop2;

import lombok.Getter;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import java.util.*;
import java.util.stream.Collectors;

@Getter
public class SaxParser extends  DefaultHandler{
    private Node curr_node;
    private Way curr_way;
    private Relation curr_relation;
    private HashMap <String, Node> nodes = new HashMap<>();
    private HashMap <String, Way> ways = new HashMap<>();
    private HashMap <String, Relation> relations = new HashMap<>();
    
    @Override
    public void startElement(String uri, String localName, String qName, Attributes attributed) {
        switch (qName) {
            case "node" -> {
                final String id = attributed.getValue("id");
                final double lat = Double.parseDouble(attributed.getValue("lat"));
                final double lon = Double.parseDouble(attributed.getValue("lon"));
                
                curr_node = new Node(id, lat, lon, new HashMap<>());
                nodes.put(id, curr_node);
            }
            
            case "way" -> {
                final String id = attributed.getValue("id");
                curr_way = new Way(id, new ArrayList<>(), new HashMap<>());
                ways.put(id, curr_way);
            }
            
            case "relation" -> {
                final String id = attributed.getValue("id");
                curr_relation = new Relation(id, new HashMap<>(), new ArrayList<>());
                relations.put(id, curr_relation);
            }
            
            case "nd" -> {
                final String ref = attributed.getValue("ref");
                curr_way.addNodeRef(ref);
            }
            
            case "tag" -> {
                final String key = attributed.getValue("k");
                final  String value = attributed.getValue("v");
                if (curr_node != null) {
                    curr_node.addTag(key, value);
                } else if (curr_way != null){
                    curr_way.addTag(key, value);
                } else {
                    curr_relation.addTag(key, value);
                }
            }
            
            case "member" -> {
                final String type = attributed.getValue("type");
                final String ref = attributed.getValue("ref");
                final String role = attributed.getValue("role");
                
                curr_relation.addMember(type, ref, role);
            }

            case "bounds" -> {
                final String max_lat = attributed.getValue("maxlat");
                final String max_lon = attributed.getValue("maxlon");
                final String min_lat = attributed.getValue("minlat");
                final String min_lon = attributed.getValue("minlon");

                // all die values in dem case "bounds" sind jetzt dann auch nicht mehr benutzt wenn das print weg ist
                // System.out.println("Bounds: " + max_lat + ", " + max_lon + ", " + min_lat + ", " + min_lon);
            }

            case "osm" -> {}
            
            default -> throw new IllegalArgumentException("Unknown element: " + qName);

        }
    }
    
    @Override
    public void endElement(String uri, String localName, String qName) {
        switch (qName) {
            case "node" -> curr_node = null;
            case "way" -> curr_way = null;
            case "relation" -> curr_relation = null;
            case "osm", "bounds", "tag", "nd", "member" -> {}
            default -> throw new IllegalArgumentException("Unknown element: " + qName);
        }
    }

    public void filter() {
        // 1. Sammle alle referenzierten Nodes
        Set<String> referencedNodeIds = new HashSet<>();
        ways.values().forEach(way -> referencedNodeIds.addAll(way.getNode_ref_()));
        relations.values().forEach(relation ->
                relation.getMembers_().stream()
                        .filter(member -> "node".equals(member.member_type_()))
                        .map(RelationTriple::ref_)
                        .forEach(referencedNodeIds::add)
        );

        // 2. Filtere Nodes
        Map<String, Node> filteredNodes = nodes.values().stream()
                .filter(node -> referencedNodeIds.contains(node.getId_()) || !node.getTags_().isEmpty())
                .collect(Collectors.toMap(Node::getId_, node -> node));

        // 3. Filtere Ways
        Map<String, Way> filteredWays = ways.values().stream()
                .filter(way -> way.getNode_ref_().stream().allMatch(filteredNodes::containsKey))
                .collect(Collectors.toMap(Way::getId_, way -> way));

        // 4. Filtere Relations
        Map<String, Relation> filteredRelations = relations.values().stream()
                .filter(relation -> {
                    // Typ der Relation prüfen
                    String type = relation.getTags_().get("type");
                    boolean isMultipolygon = "multipolygon".equals(type);
                    boolean isMultilinestring = "multilinestring".equals(type);

                    if (isMultipolygon) {
                        // Behalte nur, wenn alle referenzierten Ways gültige Polygone sind
                        return relation.getMembers_().stream()
                                .filter(member -> "way".equals(member.member_type_())) // Nur Ways prüfen
                                .allMatch(member -> {
                                    Way way = filteredWays.get(member.ref_());
                                    if (way == null) return false; // Fehlender Way ist ungültig

                                    List<String> nodeRefs = way.getNode_ref_();
                                    return nodeRefs.size() >= 3 && nodeRefs.get(0).equals(nodeRefs.get(nodeRefs.size() - 1)); // Polygon prüfen
                                });
                    }

                    if (isMultilinestring) {
                        // Behalte nur, wenn alle referenzierten Ways gültige Linien sind
                        return relation.getMembers_().stream()
                                .filter(member -> "way".equals(member.member_type_())) // Nur Ways prüfen
                                .allMatch(member -> {
                                    Way way = filteredWays.get(member.ref_());
                                    if (way == null) return false; // Fehlender Way ist ungültig

                                    List<String> nodeRefs = way.getNode_ref_();
                                    return nodeRefs.size() >= 2 && !nodeRefs.get(0).equals(nodeRefs.get(nodeRefs.size() - 1)); // Linie prüfen
                                });
                    }

                    // Für andere Typen nicht filtern
                    return true;
                })
                .collect(Collectors.toMap(Relation::getId_, relation -> relation));


        // 5. Setze gefilterte Daten zurück
        nodes = (HashMap<String, Node>) filteredNodes;
        ways = (HashMap<String, Way>) filteredWays;
        relations = (HashMap<String, Relation>) filteredRelations;
    }

}

