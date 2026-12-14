package com.oopfp.football.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/** Typed access to the cells of one CSV row, by column name. An empty cell means "not available". */
public class CsvRow {

    private final Map<String, Integer> columns;
    private final List<String> cells;

    /**
     * @param columns column name to cell index (from the header)
     * @param cells   the row's cells, already split
     */
    public CsvRow(Map<String, Integer> columns, List<String> cells) {
        this.columns = columns;
        this.cells = List.copyOf(cells);
    }

    /** The trimmed cell text ("" for an empty cell). @throws IllegalArgumentException for an unknown column */
    public String getString(String col) {
        Integer i = columns.get(col);
        if (i == null) {
            throw new IllegalArgumentException("no column '" + col + "'");
        }
        return cells.get(i).trim();
    }

    /** Player identifier in either a Sofascore dataset or the bundled dataset. */
    public String playerIdColumn() {
        return hasColumn("tm_player_id") ? "tm_player_id" : "sofascore_player_id";
    }

    public boolean hasColumn(String col) {
        return columns.containsKey(col);
    }

    public Integer getOptionalInt(String col) {
        return getString(col).isEmpty() ? null : getInt(col);
    }

    /** A required whole number. @throws IllegalArgumentException when empty or not a number */
    public int getInt(String col) {
        String s = getString(col);
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(col + " is not a whole number: '" + s + "'");
        }
    }

    /** An optional number: empty for an empty cell (never 0). @throws IllegalArgumentException when not a number */
    public OptionalDouble getDouble(String col) {
        String s = getString(col);
        if (s.isEmpty()) {
            return OptionalDouble.empty();
        }
        try {
            return OptionalDouble.of(Double.parseDouble(s));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(col + " is not a number: '" + s + "'");
        }
    }

    /** "true" / "false", case-insensitive. @throws IllegalArgumentException otherwise */
    public boolean getBoolean(String col) {
        String s = getString(col);
        if (s.equalsIgnoreCase("true")) {
            return true;
        }
        if (s.equalsIgnoreCase("false")) {
            return false;
        }
        throw new IllegalArgumentException(col + " is not true/false: '" + s + "'");
    }

    /**
     * Splits one CSV line on commas. A cell in double quotes may contain commas, and {@code ""} inside it is a
     * literal quote. Empty trailing cells are kept.
     */
    public static List<String> splitLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                out.add(cell.toString());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("unclosed quote");
        }
        out.add(cell.toString());
        return out;
    }
}
