import java.util.List;

public interface SearchIndex {
    void buildIndex(List<Document> documents);
    List<Posting> getPostings(String term);
    int uniqueTermCount();
    long getAndResetComparisonCount();
    String name();
}
