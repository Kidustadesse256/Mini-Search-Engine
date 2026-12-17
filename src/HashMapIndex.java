import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HashMapIndex implements SearchIndex {
    private Map<String, List<Posting>> index = new HashMap<>();
    private long lookups;

    @Override
    public void buildIndex(List<Document> documents) {
        index = new HashMap<>();
        lookups = 0;
        for (Document document : documents) {
            Map<String, Integer> frequencies = new HashMap<>();
            for (String token : TextProcessor.tokenize(document.getText()))
                frequencies.merge(token, 1, Integer::sum);
            for (Map.Entry<String, Integer> entry : frequencies.entrySet())
                index.computeIfAbsent(entry.getKey(), ignored -> new ArrayList<>())
                     .add(new Posting(document.getId(), entry.getValue()));
        }
    }

    @Override
    public List<Posting> getPostings(String term) {
        lookups++;
        return index.getOrDefault(term, List.of());
    }

    @Override public int uniqueTermCount() { return index.size(); }
    @Override public long getAndResetComparisonCount() { long value = lookups; lookups = 0; return value; }
    @Override public String name() { return "HashMap"; }
}
