public final class Posting {
    private final String documentId;
    private final int termFrequency;

    public Posting(String documentId, int termFrequency) {
        this.documentId = documentId;
        this.termFrequency = termFrequency;
    }

    public String getDocumentId() { return documentId; }
    public int getTermFrequency() { return termFrequency; }

    @Override
    public String toString() { return "(" + documentId + "," + termFrequency + ")"; }
}
