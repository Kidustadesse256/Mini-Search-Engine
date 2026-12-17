import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SortedArrayIndex implements SearchIndex {
    private TermEntry[] entries = new TermEntry[0];
    private long comparisons;

    @Override
    public void buildIndex(List<Document> documents) {
        Map<String, List<Posting>> staging = new HashMap<>();
        comparisons = 0;
        for (Document document : documents) {
            Map<String, Integer> frequencies = new HashMap<>();
            for (String token : TextProcessor.tokenize(document.getText()))
                frequencies.merge(token, 1, Integer::sum);
            for (Map.Entry<String, Integer> entry : frequencies.entrySet())
                staging.computeIfAbsent(entry.getKey(), ignored -> new ArrayList<>())
                       .add(new Posting(document.getId(), entry.getValue()));
        }
        entries = staging.entrySet().stream()
                .map(entry -> new TermEntry(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(TermEntry::getTerm))
                .toArray(TermEntry[]::new);
    }

    @Override
    public List<Posting> getPostings(String term) {
        int low = 0, high = entries.length - 1;
        while (low <= high) {
            int mid = low + (high - low) / 2;
            comparisons++;
            int comparison = entries[mid].getTerm().compareTo(term);
            if (comparison == 0) return entries[mid].getPostings();
            if (comparison < 0) low = mid + 1; else high = mid - 1;
        }
        return List.of();
    }

    @Override public int uniqueTermCount() { return entries.length; }
    @Override public long getAndResetComparisonCount() { long value = comparisons; comparisons = 0; return value; }
    @Override public String name() { return "SortedArray"; }
}
