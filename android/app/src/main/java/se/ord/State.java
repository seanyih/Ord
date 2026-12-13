package se.ord;

import android.content.*;
import java.io.IOException;
import java.util.*;

final class State {
    enum WidgetSize {
        LARGE(1f, 1f), MEDIUM(.85f, .85f), SMALL(.85f, .72f);
        final float word, detail;
        WidgetSize(float word, float detail) {
            this.word = word;
            this.detail = detail;
        }
    }
    final WidgetSize widgetSize;
    private static Deck data;
    final Deck deck;
    final SharedPreferences prefs;
    final List<Deck.Card> cards;
    final Set<String> levels, topics;
    final int hours, position;
    final long seed, round;
    final Set<String> learned, likes;
    final long start;
    final String family;
    private Deck.Card preview;

    State(Context context) {
        if (data == null) {
            try { data = new Deck(context.getAssets().open("words.txt")); }
            catch (IOException e) { throw new IllegalStateException(e); }
        }
        deck = data;
        prefs = context.getSharedPreferences("ord", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("rowIds", false)) {
            // The first 50 cards were saved by spelling. Their surviving entries
            // precede any new homographs in the expanded vocabulary file.
            Set<String> old = set("likes"), ids = new HashSet<>();
            for (Deck.Word w : deck.words) if (old.remove(w.name)) ids.add(w.id);
            SharedPreferences.Editor upgrade = prefs.edit().putBoolean("rowIds", true)
                    .putStringSet("likes", ids).remove("preview");
            Set<String> prior = set("topics");
            if (prior.containsAll(Arrays.asList("Animals","Art","Flowers","Food","History",
                    "Home","Nature","Travel","General"))) {
                boolean liked = prior.contains(Deck.LIKED);
                prior.addAll(deck.categories());
                if (!liked) prior.remove(Deck.LIKED);
                upgrade.putStringSet("topics", prior);
            }
            upgrade.apply();
        }
        if (!prefs.getBoolean("mergedReflexives", false)) {
            Set<String> saved = set("likes");
            for (String[] pair : new String[][]{{"1862","1869"},{"2893","2955"},{"4775","406"},
                    {"4522","4550"},{"2615","2614"}})
                if (saved.remove(pair[0])) saved.add(pair[1]);
            prefs.edit().putBoolean("mergedReflexives",true).putStringSet("likes",saved).apply();
        }
        widgetSize = WidgetSize.valueOf(prefs.getString("widgetSize", WidgetSize.LARGE.name()));
        levels = set("bands");
        if (levels.isEmpty()) {
            for (String old : set("levels")) levels.add(Deck.band(old));
            if (levels.isEmpty()) levels.addAll(Deck.BANDS);
        }
        topics = set("topics");
        if (!prefs.getBoolean("expandedTopics", false)) {
            Set<String> previous = deck.categories();
            previous.removeAll(Arrays.asList("Plants", "Formal", Deck.LIKED));
            if (topics.containsAll(previous)) {
                topics.add("Plants");
                topics.add("Formal");
            }
            prefs.edit().putBoolean("expandedTopics", true).putStringSet("topics", topics).apply();
        }
        if (topics.isEmpty()) topics.addAll(deck.categories());
        family = prefs.getString("family", Faces.NAMES[0]);
        hours = prefs.getInt("hours", 24);
        learned = set("learned");
        likes = set("likes");
        long now = System.currentTimeMillis();
        if (!prefs.contains("shuffleSeed")) {
            prefs.edit().putLong("shuffleSeed", new java.security.SecureRandom().nextLong())
                    .putInt("base", 0).putLong("start", now).remove("preview").apply();
        }
        seed = prefs.getLong("shuffleSeed", 0);
        start = prefs.getLong("start", now);
        long initial = prefs.getLong("round", 0);
        List<Deck.Card> list = order(initial);
        int n = list.size();
        long steps = prefs.getInt("base",0) + Math.max(0, now-start)/(hours*3600000L);
        round = initial + (n == 0 ? 0 : steps/n);
        position = n == 0 ? 0 : (int)(steps%n);
        cards = round == initial ? list : order(round);
        String key = prefs.getString("preview", "");
        if (!key.isEmpty() && now < start + hours * 3600000L) {
            for (Deck.Card card : deck.rotation)
                if (card.key().equals(key)) preview = card;
        }
    }

    Set<String> set(String key) {
        return new HashSet<>(prefs.getStringSet(key, Collections.emptySet()));
    }

    private List<Deck.Card> order(long cycle) {
        return deck.available(seed, cycle, levels, topics, likes, learned);
    }

    int current() { return position; }
    Deck.Card previewForWidget() {
        return preview != null && !learned.contains(preview.word.id) ? preview : active();
    }
    Deck.Card active() { return cards.isEmpty() ? null : cards.get(position); }
    Deck.Card at(int pos, int delta) {
        if (delta == 0 && preview != null) return preview;
        if (cards.isEmpty()) return null;
        int index = pos + delta;
        if (preview != null && delta > 0) index--;
        int n = cards.size();
        if (index >= 0 && index < n) return cards.get(index);
        return order(round + Math.floorDiv(index,n)).get(Math.floorMod(index,n));
    }

    long next() {
        long interval = hours * 3600000L;
        return start + (1 + Math.max(0, System.currentTimeMillis()-start)/interval)*interval;
    }
    private SharedPreferences.Editor anchor(long cycle, int index) {
        return prefs.edit().putLong("round",cycle).putInt("base",index)
                .remove("preview").putLong("start",System.currentTimeMillis());
    }
    void choose(int index) {
        if (cards.isEmpty()) { anchor(round,0).apply(); return; }
        if (preview != null && index > position) index--;
        anchor(round + Math.floorDiv(index,cards.size()), Math.floorMod(index,cards.size())).apply();
    }

    static int find(List<Deck.Card> options, String key) {
        for (int i = 0; i < options.size(); i++) if (options.get(i).key().equals(key)) return i;
        return -1;
    }

    void open(String key) {
        int i = find(cards,key);
        if (i >= 0) choose(i);
        else anchor(round,position).putString("preview",key).apply();
    }

    void saveLikes(Set<String> ids) { update("likes", ids); }
    void update(String field, Set<String> ids) {
        List<Deck.Card> options = deck.available(seed,round,levels,topics,
                field.equals("likes") ? ids : likes, field.equals("learned") ? ids : learned);
        // Preserve the current card, or advance to its next surviving neighbour.
        Set<Deck.Card> remaining = new HashSet<>(options);
        int i = position;
        while (i < cards.size() && !remaining.contains(cards.get(i))) i++;
        boolean wrapped = i == cards.size() && !cards.isEmpty() && !options.isEmpty();
        int dest = i < cards.size() ? options.indexOf(cards.get(i)) : 0;
        SharedPreferences.Editor edit = anchor(wrapped ? round+1 : round,dest).putStringSet(field,ids);
        if (i == position) edit.putLong("start",next()-hours*3600000L);
        if (preview != null && field.equals("likes")) edit.putString("preview",preview.key());
        if (preview != null && field.equals("learned") && !ids.contains(preview.word.id)) {
            int restored = options.indexOf(preview);
            if (restored >= 0) edit.putInt("base",restored);
        }
        edit.apply();
    }

    void configure(Set<String> bands, Set<String> categories, int interval, String font, WidgetSize size) {
        SharedPreferences.Editor edit = prefs.edit();
        if (interval != hours || !bands.equals(levels) || !categories.equals(topics)) {
            List<Deck.Card> options = deck.available(seed,round,bands,categories,likes,learned);
            edit = anchor(round,Math.max(0,options.indexOf(active())))
                    .putStringSet("bands", bands).putStringSet("topics", categories)
                    .putInt("hours", interval);
        }
        edit.putString("family",font).putString("widgetSize",size.name()).apply();
    }
}
