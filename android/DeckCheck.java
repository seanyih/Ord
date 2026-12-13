package se.ord;

import java.io.*;
import java.util.*;

public class DeckCheck {
    public static void main(String[] args) throws Exception {
        Deck d = new Deck(new FileInputStream("app/src/main/assets/words.txt"));
        Set<String> any = Collections.emptySet();
        List<Deck.Card> cards = d.filter(any, any);
        assert d.words.size() == 12177 && d.levels.size() == 6;
        assert d.topics.containsAll(Set.of("Plants", "Flowers", "Food", "Formal"));
        for (String name : List.of("juice", "rulle", "kvitto", "reception"))
            assert d.words.stream().anyMatch(w -> w.name.equals(name) && w.level.startsWith("A"));
        for (String name : List.of("arbetslöshet", "illustration", "destination"))
            assert d.words.stream().anyMatch(w -> w.name.equals(name) && w.level.startsWith("B"));
        assert d.words.stream().anyMatch(w -> w.name.equals("hjortron") && w.level.startsWith("C"));
        Set<String> ids = new HashSet<>();
        for (Deck.Card c : cards) {
            assert ids.add(c.key());
            assert !c.word.meanings[c.sense].isBlank() && !c.word.examples[c.sense].isBlank();
            if (c.word.pos.equals("v.")) assert !c.word.forms.isEmpty();
        }
        for (int hours : new int[]{1,6,12,24}) {
            long interval = hours * 3600000L;
            for (int i = 0; i < 2 * cards.size(); i++) {
                long t = 900 + i * interval;
                int expected = (3+i) % cards.size();
                assert Deck.index(3,900,t,hours,cards.size()) == expected;
                assert Deck.index(3,900,t+interval-1,hours,cards.size()) == expected;
            }
        }
        for (String level : d.levels) assert !d.filter(Set.of(level),any).isEmpty();
        for (String topic : d.topics) assert !d.filter(any,Set.of(topic)).isEmpty();
        assert cards.size() == 12277;
        List<Deck.Card> sample = d.filter(Set.of("A1"),Set.of("Home"));
        assert sample.stream().anyMatch(c -> c.word.name.equals("ljus") && c.word.meanings[c.sense].equals("candle"));
        Set<String> bands = new HashSet<>(Deck.BANDS);
        assert d.select(bands,d.categories(),any).size() == cards.size();
        assert d.select(bands,Set.of(Deck.LIKED),any).isEmpty();
        assert d.select(bands,Set.of(Deck.LIKED),Set.of("1127")).size() == 2;
        assert d.select(Set.of("Advanced"),Set.of(Deck.LIKED),Set.of("1127")).isEmpty();
        assert d.select(bands,Set.of("General"),any).stream().allMatch(c -> c.word.topic.isEmpty());
        for (String band : bands) {
            List<Deck.Card> subset = d.select(Set.of(band), d.categories(), any);
            assert !subset.isEmpty();
            for (Deck.Card c : subset) assert Deck.band(c.word.level).equals(band);
        }
        for (Deck.Word w : d.words) {
            if (w.pos.equals("v.")) assert w.forms.split(" · ").length == 3;
            assert !w.name.isBlank();
        }
        assert d.select(bands, Set.of(Deck.LIKED), Set.of("271")).size() == 1;
        assert d.select(bands, Set.of(Deck.LIKED), Set.of("333")).get(0).word.meanings[0].equals("law");
        assert d.select(bands, Set.of(Deck.LIKED), Set.of("271")).get(0).word.meanings[0].equals("team");
        assert d.select(bands, Set.of(Deck.LIKED), Set.of("144")).size() == 3;
        assert d.select(bands, Set.of(Deck.LIKED), Set.of("447")).size() == 2;
        List<Deck.Card> shuffled = d.available(123,0,bands,d.categories(),any,any);
        assert new HashSet<>(shuffled).equals(new HashSet<>(cards));
        assert !shuffled.equals(d.available(456,0,bands,d.categories(),any,any));
        assert !shuffled.equals(d.available(123,1,bands,d.categories(),any,any));
        assert shuffled.equals(d.available(123,0,bands,d.categories(),any,any));
        List<Deck.Card> learned = d.available(123,0,bands,d.categories(),Set.of("144"),Set.of("144"));
        assert learned.size()==cards.size()-3;
        shuffled.removeIf(c -> c.word.id.equals("144"));
        assert learned.equals(shuffled);
        assert d.available(123,0,bands,Set.of(Deck.LIKED),Set.of("144"),Set.of("144")).isEmpty();
        Map<String,String> types = new HashMap<>();
        for (Deck.Word w : d.words) if (w.pos.equals("v.")) {
            assert w.displayType().matches("v[.](1|2a|2b|3|4a|4b)");
            assert types.put(w.name,w.displayType()) == null;
        }
        for (String spec : List.of("tala:1","ringa:2a","köpa:2b","bo:3","skriva:4a","gå:4b",
                "tycka om:2b","läsa upp:2b","lära (sig):2a","lägga (sig):4b","klä (sig):3")) {
            String[] pair=spec.split(":");
            assert ("v."+pair[1]).equals(types.get(pair[0])) : spec;
        }
        System.out.println(d.words.size() + " words, " + cards.size() + " senses. Checks passed.");
    }
}

