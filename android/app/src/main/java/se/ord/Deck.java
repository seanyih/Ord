package se.ord;

import java.io.*;
import java.util.*;

final class Deck {
    static final class Word {
        final String id, name, level, pos, topic, forms;
        final String[] meanings, examples;
        String displayType() {
            if (!pos.equals("v.")) return pos;
            String[] parts = forms.split(" · ");
            String past = parts[1].split(" ")[0], sup = parts[2].split(" ")[0];
            String verb = name.split(" ")[0];
            if (verb.endsWith("s") && past.endsWith("s") && sup.endsWith("s")) {
                verb = verb.substring(0,verb.length()-1);
                past = past.substring(0,past.length()-1);
                sup = sup.substring(0,sup.length()-1);
            }
            if (past.endsWith("ade") && sup.endsWith("at")) return "v.1";
            if (past.endsWith("dde") && sup.endsWith("tt") && !verb.endsWith("a")) return "v.3";
            if (sup.endsWith("it")) return "v.4a";
            if (verb.matches(".*(sätta|göra|lägga|bringa|sälja|välja|svälja|dölja|smörja|vänja|säga|glädja|stödja|veta|inneha|närvara|övervara|strida|smida)")
                    || verb.equals("ha") || verb.equals("kunna")) return "v.4b";
            if (past.endsWith("te")) return "v.2b";
            if (past.endsWith("de")) return "v.2a";
            return "v.4b";
        }
        Word(String line) {
            String[] f = line.split("\\|", -1);
            id = f[3];
            name = f[0];
            level = f[1];
            pos = switch (f[2]) {
                case "noun-en" -> "n.c.";
                case "noun-ett" -> "n.n.";
                case "noun-pl" -> "n.pl.";
                case "noun" -> "n.";
                case "pronoun" -> "pron.";
                case "verb" -> "v.";
                case "adjective" -> "adj.";
                case "adverb" -> "adv.";
                default -> f[2] + ".";
            };
            // f[3] is a stable ID, retaining original worksheet IDs.
            topic = f[4];
            forms = f[5];
            int count = (f.length - 6) / 2;
            if (count < 1 || count > 3 || f.length % 2 != 0) throw new IllegalArgumentException(name);
            meanings = new String[count];
            examples = new String[count];
            for (int i = 0; i < count; i++) {
                meanings[i] = f[6 + 2*i];
                examples[i] = f[7 + 2*i];
            }
        }
    }

    static final class Card {
        final Word word;
        final int sense;
        Card(Word w, int s) { word = w; sense = s; }
        String key() { return word.id + "/" + sense; }
    }

    final List<Word> words = new ArrayList<>();
    final Set<String> levels = new TreeSet<>(), topics = new TreeSet<>();
    final List<Card> rotation = new ArrayList<>();
    private Set<String> lastBands, lastTopics, lastLikes;
    private List<Card> cached;
    Deck(InputStream input) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.trim().isEmpty()) continue;
                Word w = new Word(line);
                words.add(w);
                levels.add(w.level);
                if (!w.topic.isEmpty()) topics.add(w.topic);
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        // Space alternate meanings across the rotation, even for a large deck.
        for (int slot = 0; slot < words.size(); slot++) {
            for (int sense = 0; sense < 3; sense++) {
                int offset = sense * words.size() / 3;
                Word w = words.get(Math.floorMod(slot - offset, words.size()));
                if (w.meanings.length > sense) rotation.add(new Card(w, sense));
            }
        }
    }

    List<Card> filter(Set<String> level, Set<String> topic) {
        List<Card> result = new ArrayList<>();
        for (Card c : rotation)
            if ((level.isEmpty() || level.contains(c.word.level))
                    && (topic.isEmpty() || topic.contains(c.word.topic))) result.add(c);
        return result;
    }

    static final List<String> BANDS = Arrays.asList("Beginner", "Intermediate", "Advanced");
    static final String LIKED = "Liked list";

    static String band(String level) { return BANDS.get(level.charAt(0) - 'A'); }

    Set<String> categories() {
        Set<String> result = new LinkedHashSet<>();
        result.add(LIKED);
        result.add("General");
        result.addAll(topics);
        return result;
    }

    List<Card> select(Set<String> bands, Set<String> categories, Set<String> likes) {
        if (bands.equals(lastBands) && categories.equals(lastTopics) && likes.equals(lastLikes))
            return cached;
        List<Card> result = new ArrayList<>();
        for (Card card : rotation) {
            Word w = card.word;
            String topic = w.topic.isEmpty() ? "General" : w.topic;
            if (bands.contains(band(w.level)) && (categories.contains(topic)
                    || (categories.contains(LIKED) && likes.contains(w.id)))) result.add(card);
        }
        lastBands = new HashSet<>(bands);
        lastTopics = new HashSet<>(categories);
        lastLikes = new HashSet<>(likes);
        cached = Collections.unmodifiableList(result);
        return cached;
    }

    // Shuffle before filtering, so removing a learned word preserves its neighbours.
    private final Map<Long,List<Card>> cycles = new LinkedHashMap<>();
    private long installSeed;
    List<Card> cycle(long seed, long round) {
        if (installSeed != seed) {
            cycles.clear();
            installSeed = seed;
        }
        List<Card> result = cycles.get(round);
        if (result == null) {
            result = new ArrayList<>(rotation);
            Collections.shuffle(result, new Random(seed + 0x9e3779b97f4a7c15L * round));
            if (cycles.size() >= 3) cycles.remove(cycles.keySet().iterator().next());
            cycles.put(round, result);
        }
        return result;
    }

    List<Card> available(long seed, long round, Set<String> bands, Set<String> categories,
                         Set<String> likes, Set<String> learned) {
        List<Card> result = new ArrayList<>();
        for (Card card : cycle(seed, round)) {
            Word w = card.word;
            if (learned.contains(w.id) || !bands.contains(band(w.level))) continue;
            if (categories.contains(w.topic.isEmpty() ? "General" : w.topic)
                    || (categories.contains(LIKED) && likes.contains(w.id))) result.add(card);
        }
        return result;
    }

    static int index(int base, long start, long now, int hours, int size) {
        long steps = Math.max(0, now - start) / (hours * 3600000L);
        return Math.floorMod(base + (int)(steps % size), size);
    }
}
