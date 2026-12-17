import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class Main {
    private static final int WARMUP_RUNS = 5;
    private static final int MEASURED_RUNS = 10;
    // The common terms in the largest synthetic corpus have thousands of postings.
    // 100 batches is long enough to reduce timer noise without turning lookup timing
    // into a multi-minute allocation benchmark.
    private static final int LOOKUP_REPETITIONS = 10_000;
    private static final int[] SIZES = {100, 500, 1_000, 5_000, 10_000};
    private static final List<String> FIXED_QUERIES = List.of(
            "patient safety", "healthcare", "ai data", "medical research", "nonexistent", "patient patient");
    private static final List<String> LOOKUP_TERMS = List.of(
            "patient", "safety", "healthcare", "ai", "data", "medical", "research", "nonexistent", "patient");
    private static volatile long lookupSink;

    public static void main(String[] args) throws Exception {
        Path root = Path.of(".").toAbsolutePath().normalize();
        Path results = root.resolve("results");
        Files.createDirectories(results);
        List<Document> controlled = loadDocuments(root.resolve("data/articles.txt"));
        writeCorrectnessReport(controlled, results.resolve("correctness-results.txt"));
        runBenchmarks(results);
        System.out.println("Created " + results.resolve("correctness-results.txt"));
        System.out.println("Created " + results.resolve("benchmark-results.csv"));
        System.out.println("Created " + results.resolve("benchmark-raw.csv"));
    }

    private static List<Document> loadDocuments(Path file) throws IOException {
        List<Document> documents = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\|", 2);
                if (parts.length == 2) documents.add(new Document(parts[0], parts[1]));
            }
        }
        return documents;
    }

    private static void writeCorrectnessReport(List<Document> documents, Path out) throws IOException {
        StringBuilder report = new StringBuilder();
        report.append("MINI SEARCH ENGINE - CORRECTNESS RESULTS\n");
        report.append("Corpus: 9 controlled news-style documents; D9 tests repeated terms.\n");
        report.append("Preprocessing: lowercase; punctuation -> spaces; whitespace tokenization.\n");
        report.append("Matching: OR over unique query terms. Scoring: sum of TF. Tie-break: document ID ascending.\n\n");
        SearchIndex hash = new HashMapIndex();
        SearchIndex array = new SortedArrayIndex();
        hash.buildIndex(documents);
        array.buildIndex(documents);
        check(report, "All 9 documents load", documents.size() == 9);
        check(report, "Tokenizer normalizes 'AI, Healthcare!'", TextProcessor.tokenize("AI, Healthcare!").equals(List.of("ai", "healthcare")));
        check(report, "D9 repeated-term postings: ai=(D9,2), healthcare=(D9,3)",
                postingFrequency(hash, "ai", "D9") == 2 && postingFrequency(hash, "healthcare", "D9") == 3);
        check(report, "Unknown term returns no postings", hash.getPostings("nonexistent").isEmpty() && array.getPostings("nonexistent").isEmpty());
        check(report, "Both indexes contain the same unique-term count", hash.uniqueTermCount() == array.uniqueTermCount());
        boolean sameAllQueries = true;
        for (String query : FIXED_QUERIES) sameAllQueries &= resultText(new SearchEngine(hash).search(query)).equals(resultText(new SearchEngine(array).search(query)));
        check(report, "Both implementations return identical ranked results for all fixed queries", sameAllQueries);
        List<SearchResult> expectedPatientSafety = List.of(new SearchResult("D2", 2), new SearchResult("D6", 2), new SearchResult("D3", 1));
        check(report, "Expected patient safety ranking and tie handling", resultText(new SearchEngine(hash).search("patient safety")).equals(resultText(expectedPatientSafety)));
        check(report, "Duplicate query terms do not double scores", resultText(new SearchEngine(hash).search("patient")).equals(resultText(new SearchEngine(hash).search("patient patient"))));
        report.append("\nUnique terms in controlled corpus: ").append(hash.uniqueTermCount()).append("\n\n");
        report.append("Hand-checkable postings\n");
        for (String term : List.of("ai", "data", "healthcare", "patient", "safety"))
            report.append(term).append(": ").append(hash.getPostings(term)).append("\n");
        report.append("\nFixed query output (HashMap and SortedArray were identical)\n");
        for (String query : FIXED_QUERIES)
            report.append(query).append(" -> ").append(resultText(new SearchEngine(hash).search(query))).append("\n");
        Files.writeString(out, report.toString());
    }

    private static void check(StringBuilder report, String label, boolean pass) { report.append(pass ? "PASS: " : "FAIL: ").append(label).append("\n"); }
    private static int postingFrequency(SearchIndex index, String term, String id) { for (Posting p : index.getPostings(term)) if (p.getDocumentId().equals(id)) return p.getTermFrequency(); return 0; }
    private static String resultText(List<SearchResult> results) { return results.toString(); }

    private static void runBenchmarks(Path results) throws IOException {
        StringBuilder summary = new StringBuilder("documents,unique_terms,implementation,median_build_ms,median_lookup_batch_ms,query_term_lookups_or_comparisons,runs,warmups,lookup_repetitions\n");
        StringBuilder raw = new StringBuilder("documents,unique_terms,implementation,run,build_ms,lookup_batch_ms\n");
        for (int size : SIZES) {
            List<Document> docs = generateDocuments(size);
            for (boolean useArray : List.of(false, true)) {
                for (int warmup = 0; warmup < WARMUP_RUNS; warmup++) singleRun(docs, useArray, false);
                double[] builds = new double[MEASURED_RUNS];
                double[] lookups = new double[MEASURED_RUNS];
                long operations = 0;
                int uniqueTerms = 0;
                for (int run = 0; run < MEASURED_RUNS; run++) {
                    RunMeasurement measurement = singleRun(docs, useArray, true);
                    builds[run] = measurement.buildMilliseconds;
                    lookups[run] = measurement.lookupMilliseconds;
                    operations = measurement.operations;
                    uniqueTerms = measurement.uniqueTerms;
                    raw.append(size).append(',').append(uniqueTerms).append(',').append(measurement.implementation).append(',').append(run + 1).append(',')
                            .append(format(measurement.buildMilliseconds)).append(',').append(format(measurement.lookupMilliseconds)).append('\n');
                }
                String implementation = useArray ? "SortedArray" : "HashMap";
                summary.append(size).append(',').append(uniqueTerms).append(',').append(implementation).append(',')
                        .append(format(median(builds))).append(',').append(format(median(lookups))).append(',').append(operations).append(',')
                        .append(MEASURED_RUNS).append(',').append(WARMUP_RUNS).append(',').append(LOOKUP_REPETITIONS).append('\n');
            }
        }
        Files.writeString(results.resolve("benchmark-results.csv"), summary.toString());
        Files.writeString(results.resolve("benchmark-raw.csv"), raw.toString());
    }

    private static RunMeasurement singleRun(List<Document> docs, boolean useArray, boolean countOperations) {
        SearchIndex index = useArray ? new SortedArrayIndex() : new HashMapIndex();
        long buildStart = System.nanoTime();
        index.buildIndex(docs);
        long buildEnd = System.nanoTime();
        long foundPostings = 0;
        long lookupStart = System.nanoTime();
        for (int repeat = 0; repeat < LOOKUP_REPETITIONS; repeat++)
            for (String term : LOOKUP_TERMS)
                foundPostings += index.getPostings(term).size();
        long lookupEnd = System.nanoTime();
        lookupSink = foundPostings;
        long operations = countOperations ? index.getAndResetComparisonCount() / LOOKUP_REPETITIONS : 0;
        return new RunMeasurement(index.name(), index.uniqueTermCount(), (buildEnd - buildStart) / 1_000_000.0,
                (lookupEnd - lookupStart) / 1_000_000.0, operations);
    }

    private static List<Document> generateDocuments(int size) {
        List<Document> docs = new ArrayList<>();
        String[] themes = {"healthcare patient safety", "medical research doctors", "artificial intelligence data", "hospital imaging science"};
        for (int i = 0; i < size; i++) {
            String text = themes[i % themes.length] + " reports analysis public news "
                    + "topic" + i + " region" + (i % 100) + " agency" + (i % 250) + " source" + (i % 500);
            docs.add(new Document(String.format(Locale.ROOT, "B%05d", i), text));
        }
        return docs;
    }

    private static double median(double[] values) { Arrays.sort(values); return (values[4] + values[5]) / 2.0; }
    private static String format(double value) { return String.format(Locale.ROOT, "%.4f", value); }

    private record RunMeasurement(String implementation, int uniqueTerms, double buildMilliseconds, double lookupMilliseconds, long operations) { }
}
