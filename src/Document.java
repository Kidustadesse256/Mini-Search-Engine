public final class Document {
    private final String id;
    private final String text;

    public Document(String id, String text) {
        this.id = id;
        this.text = text;
    }

    public String getId() { return id; }
    public String getText() { return text; }
}
