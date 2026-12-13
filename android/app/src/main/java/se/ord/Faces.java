package se.ord;

import android.content.Context;
import android.graphics.Typeface;
import java.util.HashMap;

final class Faces {
    static final String[] NAMES = {"Gelasio", "Lora", "Crimson Pro"};
    private static final HashMap<String,Typeface> cache = new HashMap<>();

    static Typeface get(Context c, String family, int style) {
        String key = family + style;
        if (!cache.containsKey(key)) {
            int weight = style == Typeface.BOLD ? 600 : 400;
            String path = "fonts/" + family.replace(" ", "")
                    + (style == Typeface.ITALIC ? "-Italic" : "") + ".ttf";
            Typeface face = new Typeface.Builder(c.getAssets(), path)
                    .setFontVariationSettings("'wght' " + weight)
                    .setWeight(weight).setItalic(style == Typeface.ITALIC).build();
            cache.put(key, face == null ? Typeface.SERIF : face);
        }
        return cache.get(key);
    }
}
