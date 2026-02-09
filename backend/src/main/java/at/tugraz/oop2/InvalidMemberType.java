package at.tugraz.oop2;

public class InvalidMemberType extends Throwable {
    public InvalidMemberType(String invalidMemberType) {
        super(invalidMemberType);
    }
}
