package com.oopfp.football.service.export;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes a {@link Table} in one file format (setting S4). */
public interface TableExporter {

    /** File extension without the dot, e.g. "csv". */
    String extension();

    void write(Table table, Writer out) throws IOException;

    default void writeTo(Table table, Path file) throws IOException {
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            write(table, w);
        }
    }
}
