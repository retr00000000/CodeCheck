import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Comparison {
    record Score(String file, int covered) {}

    static final class Phrase {
        final List<Integer> starts = new ArrayList<>();
        final Map<String, List<String>> locations = new LinkedHashMap<>();
        long occurrences;
    }

    final Map<List<String>, Phrase> phrases = new LinkedHashMap<>();
    final List<Score> scores = new ArrayList<>();
    final JavaText query;
    final int width;

    Comparison(JavaText query, int width) {
        this.query = query;
        this.width = width;
        for (int i = 0; i <= query.words.size() - width; i++) {
            var key = query.words.subList(i, i + width);
            phrases.computeIfAbsent(key, ignored -> new Phrase()).starts.add(i);
        }
    }

    void compare(String name, JavaText sample, boolean details) {
        BitSet covered = new BitSet(query.words.size());
        Set<Phrase> seen = new HashSet<>();
        for (int j = 0; j <= sample.words.size() - width; j++) {
            Phrase phrase = phrases.get(sample.words.subList(j, j + width));
            if (phrase == null) continue;
            if (seen.add(phrase)) {
                for (int start : phrase.starts) covered.set(start, start + width);
            }
            if (details) {
                phrase.occurrences++;
                phrase.locations.computeIfAbsent(name, ignored -> new ArrayList<>())
                    .add(sample.position(j));
            }
        }
        scores.add(new Score(name, covered.cardinality()));
    }

    List<Score> ranked() {
        return scores.stream().sorted(Comparator.comparingInt(Score::covered)
            .reversed().thenComparing(Score::file)).toList();
    }
}
