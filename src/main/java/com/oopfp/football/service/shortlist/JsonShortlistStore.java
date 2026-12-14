package com.oopfp.football.service.shortlist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps the shortlist in a small JSON file (default {@code ~/.football-compare/shortlist.json}):
 * <pre>{"players": [{"id": 28003, "name": "Lionel Messi", "added": "2026-12-04"}]}</pre>
 * A damaged file is renamed to {@code .bak} and the list starts empty. Writes go to a temporary file that then
 * replaces the old one, so a crash never leaves half a file.
 */
public class JsonShortlistStore implements ShortlistStore {

    private static final Pattern ENTRY = Pattern.compile(
            "\\{\\s*\"id\"\\s*:\\s*(\\d+)\\s*,\\s*\"name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"\\s*,\\s*\"added\"\\s*:\\s*\"(\\d{4}-\\d{2}-\\d{2})\"\\s*}");

    private final Path file;

    public JsonShortlistStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    public static JsonShortlistStore inUserHome() {
        return new JsonShortlistStore(Path.of(System.getProperty("user.home"), ".football-compare", "shortlist.json"));
    }

    public Path file() {
        return file;
    }

    @Override
    public Shortlist load() {
        Shortlist list = new Shortlist();
        if (!Files.exists(file)) {
            return list;
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8).trim();
            if (!text.startsWith("{") || !text.contains("\"players\"")) {
                throw new IllegalArgumentException("not a shortlist file");
            }
            Matcher m = ENTRY.matcher(text);
            int found = 0;
            while (m.find()) {
                list.add(new ShortlistEntry(Integer.parseInt(m.group(1)), unescape(m.group(2)), LocalDate.parse(m.group(3))));
                found++;
            }
            if (found == 0 && text.contains("\"id\"")) {
                throw new IllegalArgumentException("no readable entry");
            }
            return list;
        } catch (IOException | RuntimeException e) {
            backUpDamagedFile();
            return new Shortlist();
        }
    }

    @Override
    public void save(Shortlist list) {
        StringBuilder sb = new StringBuilder("{\"players\": [");
        for (int i = 0; i < list.entries().size(); i++) {
            ShortlistEntry e = list.entries().get(i);
            sb.append(i == 0 ? "\n  " : ",\n  ")
                    .append("{\"id\": ").append(e.playerId())
                    .append(", \"name\": \"").append(escape(e.name()))
                    .append("\", \"added\": \"").append(e.added()).append("\"}");
        }
        sb.append(list.entries().isEmpty() ? "]}\n" : "\n]}\n");
        try {
            Path dir = file.toAbsolutePath().getParent();
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "shortlist", ".tmp");
            Files.writeString(tmp, sb, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot save the shortlist to " + file, e);
        }
    }

    private void backUpDamagedFile() {
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // nothing more to do: the list starts empty either way
        }
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    static String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
