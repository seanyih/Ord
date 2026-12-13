package se.ord;

import java.io.FileInputStream;
import java.io.PrintWriter;

// Use the Android deck's verb groups and part-of-speech labels.
public class Types {
    public static void main(String[] args) throws Exception {
        Deck deck = new Deck(new FileInputStream(args[0]));
        try (PrintWriter out = new PrintWriter(System.out, true, java.nio.charset.StandardCharsets.UTF_8)) {
            for (Deck.Word word : deck.words) out.println(word.id + "|" + word.displayType());
        }
    }
}

