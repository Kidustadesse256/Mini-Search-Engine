import java.util.ArrayList;
import java.util.List;

public final class TextProcessor {
    private TextProcessor() { }

    public static List<String> tokenize(String text) {
        String cleaned = text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").trim();
        if (cleaned.isEmpty()) return List.of();
        String[] words = cleaned.split("\\s+");
        List<String> tokens = new ArrayList<>();
        for (String word : words) if (!word.isEmpty()) tokens.add(word);
        return tokens;
    }
}
