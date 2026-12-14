package com.oopfp.football.service.export;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

/** RFC 4180 CSV: a cell with a comma, quote or line break is quoted and its quotes doubled. Opens in Excel. */
public class CsvTableExporter implements TableExporter {

    @Override
    public String extension() {
        return "csv";
    }

    @Override
    public void write(Table table, Writer out) throws IOException {
        line(table.headers(), out);
        for (List<String> r : table.rows()) {
            line(r, out);
        }
        out.flush();
    }

    private static void line(List<String> cells, Writer out) throws IOException {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                out.write(',');
            }
            out.write(cell(cells.get(i)));
        }
        out.write("\r\n");
    }

    static String cell(String s) {
        if (s == null) {
            return "";
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
