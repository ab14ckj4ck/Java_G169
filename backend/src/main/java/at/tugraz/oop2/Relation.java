package at.tugraz.oop2;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.ArrayList;
import java.util.HashMap;

@Getter
@AllArgsConstructor
public class Relation {
    private String id_;
    private HashMap<String, String> tags_;
    private ArrayList<RelationTriple> members_;
    
    public void addTag(String key, String value) {
        tags_.put(key, value);
    }

    public void addMember(String role, String type, String ref) {
        members_.add(new RelationTriple(role, type, ref));
    }
}

