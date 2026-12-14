package com.oopfp.football.repository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Reads a CSV file into objects. {@link #load(String)} fixes the steps (open, read the header, then
 * {@link #parseLine} and {@link #mapRow} for each line); a subclass only says how one row becomes one object.
 * A bad row is reported to {@link #onBadRow} and skipped.
 *
 * @param <T> the type one row becomes
 */
public abstract class CsvLoader<T> {

    private final List<String> badRows = new ArrayList<>();
    private Map<String, Integer> columns = Map.of();
    private int columnCount;

    /**
     * Loads every valid row of a classpath resource (e.g. {@code /data/stat_definitions.csv}); a file-system path is
     * accepted as a fallback. A name ending in {@code .gz} is read as a gzip-compressed CSV.
     *
     * @throws DataLoadException when the file does not exist, cannot be read, or has no header
     */
    public final List<T> load(String resource) {
        badRows.clear();
        onStart();
        try (BufferedReader in = open(resource)) {
            String header = in.readLine();
            if (header == null || header.isBlank()) {
                throw new DataLoadException(resource + " has no header row");
            }
            readHeader(stripBom(header));
            List<T> result = new ArrayList<>();
            String line;
            int lineNo = 1;
            while ((line = in.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) {
                    continue;
                }
                try {
                    T item = mapRow(parseLine(line));
                    if (item != null) {
                        result.add(item);
                    }
                } catch (RuntimeException e) {
                    onBadRow(lineNo, e.getMessage());
                }
            }
            return result;
        } catch (IOException | UncheckedIOException e) {
            throw new DataLoadException("cannot read " + resource, e);
        }
    }

    /** Splits one line and checks it has as many cells as the header. */
    protected CsvRow parseLine(String line) {
        List<String> cells = CsvRow.splitLine(line);
        if (cells.size() != columnCount) {
            throw new IllegalArgumentException("expected " + columnCount + " cells, found " + cells.size());
        }
        return new CsvRow(columns, cells);
    }

    /** Turns one row into one object; throw an unchecked exception to reject the row. */
    protected abstract T mapRow(CsvRow row);

    /** Hook called before the first line is read. Default: nothing. */
    protected void onStart() {
    }

    /** Hook for a skipped row. Default: remember it so the count can be logged. */
    protected void onBadRow(int lineNo, String reason) {
        badRows.add("line " + lineNo + ": " + reason);
    }

    public int badRowCount() {
        return badRows.size();
    }

    public List<String> badRows() {
        return Collections.unmodifiableList(badRows);
    }

    private void readHeader(String header) {
        List<String> names = CsvRow.splitLine(header);
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < names.size(); i++) {
            map.put(names.get(i).trim(), i);
        }
        columns = Map.copyOf(map);
        columnCount = names.size();
    }

    private BufferedReader open(String resource) throws IOException {
        String cp = resource.startsWith("/") ? resource : "/" + resource;
        InputStream in = CsvLoader.class.getResourceAsStream(cp);
        if (in == null) {
            Path p = Path.of(resource);
            if (!Files.isRegularFile(p)) {
                throw new DataLoadException("data file not found: " + resource);
            }
            in = Files.newInputStream(p);
        }
        if (resource.endsWith(".gz")) {
            in = new GZIPInputStream(in, 1 << 16);
        }
        return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private static String stripBom(String s) {
        return s.startsWith("﻿") ? s.substring(1) : s;
    }
}
