/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.championship;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Writes simple .xlsx files without any external library. Supports several
 * sheets, text and number cells, a header style and column widths.
 *
 * @author Leonard
 */
public class XlsxWriter {

    /**
     * Cell styles available in the workbook.
     */
    public static final int STYLE_NORMAL = 0;
    public static final int STYLE_HEADER = 1;
    public static final int STYLE_TITLE = 2;
    public static final int STYLE_WRAP = 3;

    public static class Sheet {

        final String name;
        final List<List<Object>> rows = new ArrayList<>();
        final List<List<Integer>> styles = new ArrayList<>();
        float[] widths = null;

        Sheet(String name) {
            this.name = name;
        }

        /**
         * Adds a row. Integer, Long and Double values become number cells,
         * everything else text.
         */
        public Sheet row(Object... values) {
            return rowStyled(STYLE_NORMAL, values);
        }

        public Sheet header(Object... values) {
            return rowStyled(STYLE_HEADER, values);
        }

        public Sheet title(Object... values) {
            return rowStyled(STYLE_TITLE, values);
        }

        public Sheet rowStyled(int style, Object... values) {
            List<Object> row = new ArrayList<>();
            List<Integer> st = new ArrayList<>();
            for (Object v : values) {
                row.add(v);
                st.add(style);
            }
            rows.add(row);
            styles.add(st);
            return this;
        }

        public Sheet blank() {
            rows.add(new ArrayList<>());
            styles.add(new ArrayList<>());
            return this;
        }

        public Sheet widths(float... w) {
            this.widths = w;
            return this;
        }
    }

    private final List<Sheet> sheets = new ArrayList<>();

    public Sheet addSheet(String name) {
        Sheet s = new Sheet(sanitizeName(name));
        sheets.add(s);
        return s;
    }

    /**
     * Excel does not allow some characters in sheet names and limits them to
     * 31 characters.
     */
    static String sanitizeName(String name) {
        String n = name.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        if (n.isEmpty()) {
            n = "Sheet";
        }
        return n.length() > 31 ? n.substring(0, 31) : n;
    }

    /**
     * Writes the workbook to a temporary file next to the target and moves it
     * into place, so a failed write never destroys an existing file.
     */
    public void write(File target) throws IOException {
        File dir = target.getAbsoluteFile().getParentFile();
        File tmp = File.createTempFile("season", ".tmp", dir);
        try {
            try (OutputStream out = Files.newOutputStream(tmp.toPath())) {
                write(out);
            }
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            tmp.delete();
        }
    }

    public void write(OutputStream out) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            put(zip, "[Content_Types].xml", contentTypes());
            put(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/workbook.xml", workbook());
            put(zip, "xl/_rels/workbook.xml.rels", workbookRels());
            put(zip, "xl/styles.xml", styles());
            for (int i = 0; i < sheets.size(); i++) {
                put(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", sheetXml(sheets.get(i)));
            }
        }
    }

    public byte[] toBytes() throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        write(bos);
        return bos.toByteArray();
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private String contentTypes() {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 0; i < sheets.size(); i++) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(i + 1)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        }
        return sb.append("</Types>").toString();
    }

    private String workbook() {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
        for (int i = 0; i < sheets.size(); i++) {
            sb.append("<sheet name=\"").append(escape(sheets.get(i).name))
                    .append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1).append("\"/>");
        }
        return sb.append("</sheets></workbook>").toString();
    }

    private String workbookRels() {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (int i = 0; i < sheets.size(); i++) {
            sb.append("<Relationship Id=\"rId").append(i + 1)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                    .append(i + 1).append(".xml\"/>");
        }
        sb.append("<Relationship Id=\"rId").append(sheets.size() + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>");
        return sb.append("</Relationships>").toString();
    }

    /**
     * Style 0 normal, 1 header (bold on the yellow of the app), 2 title (bold,
     * larger), 3 wrapped text.
     */
    private String styles() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<fonts count=\"3\">"
                + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"14\"/><name val=\"Calibri\"/></font>"
                + "</fonts>"
                + "<fills count=\"3\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE0E320\"/><bgColor indexed=\"64\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"4\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\"><alignment wrapText=\"1\" vertical=\"top\"/></xf>"
                + "</cellXfs>"
                + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
                + "</styleSheet>";
    }

    private String sheetXml(Sheet sheet) {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        // column widths: given or from the longest text in the column.
        int maxCols = 0;
        for (List<Object> r : sheet.rows) {
            maxCols = Math.max(maxCols, r.size());
        }
        if (maxCols > 0) {
            sb.append("<cols>");
            for (int c = 0; c < maxCols; c++) {
                float w;
                if (sheet.widths != null && c < sheet.widths.length) {
                    w = sheet.widths[c];
                } else {
                    int longest = 6;
                    for (List<Object> r : sheet.rows) {
                        if (c < r.size() && r.get(c) != null && r.size() > 1) {
                            longest = Math.max(longest, Math.min(60, String.valueOf(r.get(c)).length()));
                        }
                    }
                    w = longest + 2;
                }
                sb.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1)
                        .append("\" width=\"").append(w).append("\" customWidth=\"1\"/>");
            }
            sb.append("</cols>");
        }
        sb.append("<sheetData>");
        for (int r = 0; r < sheet.rows.size(); r++) {
            List<Object> row = sheet.rows.get(r);
            sb.append("<row r=\"").append(r + 1).append("\">");
            for (int c = 0; c < row.size(); c++) {
                Object v = row.get(c);
                if (v == null || (v instanceof String && ((String) v).isEmpty()
                        && sheet.styles.get(r).get(c) == STYLE_NORMAL)) {
                    continue;
                }
                String ref = columnName(c) + (r + 1);
                int style = sheet.styles.get(r).get(c);
                String s = style == 0 ? "" : " s=\"" + style + "\"";
                if (v instanceof Integer || v instanceof Long) {
                    sb.append("<c r=\"").append(ref).append("\"").append(s).append("><v>")
                            .append(v).append("</v></c>");
                } else if (v instanceof Double || v instanceof Float) {
                    sb.append("<c r=\"").append(ref).append("\"").append(s).append("><v>")
                            .append(v).append("</v></c>");
                } else {
                    sb.append("<c r=\"").append(ref).append("\"").append(s)
                            .append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                            .append(escape(String.valueOf(v))).append("</t></is></c>");
                }
            }
            sb.append("</row>");
        }
        return sb.append("</sheetData></worksheet>").toString();
    }

    static String columnName(int index) {
        StringBuilder sb = new StringBuilder();
        int i = index;
        do {
            sb.insert(0, (char) ('A' + i % 26));
            i = i / 26 - 1;
        } while (i >= 0);
        return sb.toString();
    }

    /**
     * Escapes text for XML and removes characters XML cannot hold.
     */
    static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&':
                    sb.append("&amp;");
                    break;
                case '<':
                    sb.append("&lt;");
                    break;
                case '>':
                    sb.append("&gt;");
                    break;
                case '"':
                    sb.append("&quot;");
                    break;
                default:
                    if (ch >= 0x20 || ch == '\n' || ch == '\t' || ch == '\r') {
                        sb.append(ch);
                    }
            }
        }
        return sb.toString();
    }
}
