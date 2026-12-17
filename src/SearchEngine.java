import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class SearchEngine {
    private final SearchIndex index;
    public SearchEngine(SearchIndex index) { this.index = index; }

    public List<SearchResult> search(String query) {
        LinkedHashSet<String> uniqueTerms = new LinkedHashSet<>(TextProcessor.tokenize(query));
        Map<String, Integer> scores = new HashMap<>();
        for (String term : uniqueTerms)
            for (Posting posting : index.getPostings(term))
                scores.merge(posting.getDocumentId(), posting.getTermFrequency(), Integer::sum);
        List<SearchResult> results = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : scores.entrySet())
            results.add(new SearchResult(entry.getKey(), entry.getValue()));
        results.sort(Comparator.comparingInt(SearchResult::getScore).reversed()
                .thenComparing(SearchResult::getDocumentId));
        return results;
    }
}
