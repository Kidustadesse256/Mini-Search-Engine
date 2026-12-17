# Mini Search Engine

A from-scratch search engine in Java. It builds an **inverted index** over a document corpus, ranks results by term frequency, and benchmarks two different term-dictionary designs against each other:

| Implementation | Term lookup | Complexity |
|---|---|---|
| `HashMapIndex` | Java `HashMap` | O(1) average |
| `SortedArrayIndex` | Alphabetically sorted array + hand-written binary search | O(log n) |

Both share the same tokenizer, posting format, query processor and ranking rule, so the benchmark isolates the cost of the dictionary itself.

## Results

Median of 10 measured runs after 5 warm-up runs, at each corpus size. A lookup batch is 9 query terms repeated 10,000 times (90,000 lookups).

| Documents | Unique terms | HashMap lookup batch (ms) | Sorted array lookup batch (ms) | Sorted array comparisons |
|---:|---:|---:|---:|---:|
| 100 | 416 | 0.52 | 1.59 | 73 |
| 500 | 1,366 | 0.40 | 1.84 | 85 |
| 1,000 | 1,866 | 0.30 | 2.12 | 98 |
| 5,000 | 5,866 | 0.32 | 2.40 | 112 |
| 10,000 | 10,866 | 0.30 | 2.40 | 114 |

**What the numbers show:**
- HashMap lookups stay flat (~0.3 ms per batch) no matter how large the dictionary grows. That is constant-time behavior.
- Binary search comparisons grow slowly with dictionary size (73 → 114 as terms grow 26×), which matches O(log n). At 10,000 documents it ends up about **8× slower** per lookup batch.
- Index build times are nearly identical (≈13–15 ms at 10,000 documents), so the trade-off is almost entirely at query time.

Full data is in [`results/benchmark-results.csv`](results/benchmark-results.csv), and every timed run is in [`results/benchmark-raw.csv`](results/benchmark-raw.csv).

## How it works

1. **Tokenize:** text is lowercased, punctuation becomes spaces, and words are split on whitespace.
2. **Index:** each term maps to a postings list of `(documentId, termFrequency)` pairs.
3. **Query:** a document matches if it contains at least one unique query term (OR matching). Duplicate query terms don't inflate scores.
4. **Rank:** score = sum of query-term frequencies in the document. Ties are broken by ascending document ID.

The benchmark corpus is generated deterministically from the same news-style base text, so results are reproducible. Its `topicN`, `regionN`, `agencyN` and `sourceN` tokens grow predictably so dictionary size scales with document count.

## Correctness checks

The program verifies itself on a small hand-checkable corpus before benchmarking. All checks pass ([`results/correctness-results.txt`](results/correctness-results.txt)):

- Tokenizer normalization (`"AI, Healthcare!"` → `ai`, `healthcare`)
- Repeated-term postings and unknown-term handling
- Both indexes contain the same terms and return **identical ranked results** for every test query
- Ranking and tie-breaking order, and duplicate query terms not double-counting

Example query on the sample corpus:

```
patient safety -> [D2 score=2, D6 score=2, D3 score=1]
```

## Run it

Requires Java 17+. No external libraries.

```bash
javac -d out src/*.java
java -cp out Main
```

This regenerates everything in `results/`.

## Project structure

```
src/
  Main.java              # correctness checks + benchmark runner
  SearchEngine.java      # query processing and ranking
  SearchIndex.java       # common index interface
  HashMapIndex.java      # HashMap term dictionary
  SortedArrayIndex.java  # sorted array + binary search dictionary
  TextProcessor.java     # tokenizer
  Document.java, Posting.java, TermEntry.java, SearchResult.java
data/articles.txt        # sample corpus
results/                 # generated output
```

## Next steps

- Ingest a real public news feed instead of the generated corpus
- Add TF-IDF / BM25 ranking
- Support AND and phrase queries
