package at.tugraz.oop2;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.io.File;
import java.io.IOException;
import java.util.*;

//@SpringBootApplication
public class MapServiceServer{
    private static final int DEFAULT_BACKEND_PORT = 8020;
    private static final String DEFAULT_OSM_FILE = "data/styria_reduced.osm";

    public static GrpcServer gServer;
    public static void main(String[] args) throws IOException, InterruptedException {
        String port_env = System.getenv("JMAP_BACKEND_PORT");
        int port = DEFAULT_BACKEND_PORT;

        try {
            if (port_env != null) {
                port = Integer.parseInt(port_env);
                if (port < 0 || port >= 65535) {
                    throw new IllegalArgumentException("Port out of range!");
                }
            }
        } catch (IllegalArgumentException ex) {
            port = DEFAULT_BACKEND_PORT;
        }

        String osm_file = System.getenv("JMAP_BACKEND_OSMFILE");
        if (osm_file == null) {
            osm_file = DEFAULT_OSM_FILE;
        }

        // DEBUG
        //osm_file = "data/graz_tiny_reduced.osm";


/*        File file = new File(osm_file);
        if (!file.exists()) {
            System.exit(1);
        }*/

        MapLogger.backendStartup(port, osm_file);

        //new SpringApplicationBuilder(MapServiceServer.class).properties("server.port=" + port).run(args);

        SaxParser parser_handler = new SaxParser();

        parseOsmFile(osm_file, parser_handler);
        countTypes(parser_handler);
        parser_handler.filter();

        Entities entities = getEntities(parser_handler);


        gServer = new GrpcServer(port);

        gServer.amenities = entities.getAmenities_().values().stream().toList();
        gServer.roads = entities.getRoads_().values().stream().toList();

        gServer.server.awaitTermination();
    }

    private static Entities getEntities(SaxParser parser_handler) {
        geomHandler geom_parser_handler = new geomHandler(parser_handler.getNodes(), parser_handler.getWays(), parser_handler.getRelations());
        geom_parser_handler.build();

        Entities entities = new Entities(geom_parser_handler, parser_handler);
        entities.build();
        return entities;
    }

    public static void parseOsmFile(String osm_file, SaxParser parser_handler) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            SAXParser parser = factory.newSAXParser();
            
            parser.parse(new File(osm_file), parser_handler);

        } catch (Exception e) {
            e.printStackTrace();
        }
        
    }
    
    public static void countTypes(SaxParser parser_handler) {
        final HashMap<String, Node> nodes = parser_handler.getNodes();
        final HashMap<String, Way> ways = parser_handler.getWays();
        final HashMap<String, Relation> relations = parser_handler.getRelations();

        Set<String> referenced_nodes_by_ways = new HashSet<>();
        Set<String> referenced_nodes_by_relations = new HashSet<>();

        ways.values().forEach(way -> referenced_nodes_by_ways.addAll(way.getNode_ref_()));

        relations.values().forEach(relation ->
                relation.getMembers_().stream()
                        .map(RelationTriple::ref_)
                        .forEach(referenced_nodes_by_relations::add)
        );

        final long unref_nodes = nodes.values().stream()
                .filter(node -> !referenced_nodes_by_ways.contains(node.getId_())
                        && !referenced_nodes_by_relations.contains(node.getId_()))
                .count();

        final long unref_ways = ways.values().stream()
                .filter(way -> !referenced_nodes_by_relations.contains(way.getId_()))
                .count();

        MapLogger.backendLoadFinished(unref_nodes, unref_ways, relations.size());
    }
}
