import java.util.List;

public final class TermEntry {
    private final String term;
    private final List<Posting> postings;

    public TermEntry(String term, List<Posting> postings) {
        this.term = term;
        this.postings = postings;
    }
    public String getTerm() { return term; }
    public List<Posting> getPostings() { return postings; }
}
