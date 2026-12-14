package com.oopfp.football.model;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Lower case without accents, so "Suárez", "SUAREZ" and "suarez" compare equal. */
public final class NameNormalizer {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private NameNormalizer() {
    }

    public static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(s.trim(), Normalizer.Form.NFD);
        String plain = MARKS.matcher(decomposed).replaceAll("")
                .replace("ø", "o").replace("Ø", "O")
                .replace("ß", "ss").replace("ł", "l").replace("Ł", "L")
                .replace("đ", "d").replace("Đ", "D")
                .replace("ı", "i");
        return plain.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
