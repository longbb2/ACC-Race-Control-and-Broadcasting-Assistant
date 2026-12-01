/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.championship;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Reads tabular data from .csv and .xlsx files without external libraries.
 * Every sheet is returned as a list of rows, every row as a list of cell
 * strings.
 *
 * @author Leonard
 */
public class TableFileReader {

    private TableFileReader() {
    }

    /**
     * Reads all sheets of a file. A csv file has exactly one sheet whose name
     * is the file name.
     *
     * @param file the file to read.
     * @return ordered map of sheet name to rows.
     * @throws IOException if the file could not be read or has an unsupported
     * format.
     */
    public static Map<String, List<List<String>>> readSheets(File file) throws IOException {
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (name.endsWith(".csv") || name.endsWith(".txt")) {
            Map<String, List<List<String>>> result = new LinkedHashMap<>();
            result.put(file.getName(), readCsv(file));
            return result;
        }
        if (name.endsWith(".xlsx") || name.endsWith(".xlsm")) {
            return readXlsx(file);
        }
        if (name.endsWith(".xls")) {
            throw new IOException("Old .xls files are not supported. "
                    + "Please save the file as .xlsx or .csv in Excel.");
        }
        throw new IOException("Unsupported file type: " + file.getName()
                + ". Use .xlsx or .csv");
    }

    // ------------------------------------------------------------------ CSV
    /**
     * Reads a csv file. Detects comma, semicolon or tab separators, supports
     * quoted fields and a UTF-8 BOM.
     */
    public static List<List<String>> readCsv(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        return parseCsv(text);
    }

    public static List<List<String>> parseCsv(String text) {
        char sep = detectSeparator(text);
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == sep) {
                row.add(cell.toString().trim());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString().trim());
                cell.setLength(0);
                addRow(rows, row);
                row = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        row.add(cell.toString().trim());
        addRow(rows, row);
        return rows;
    }

    private static void addRow(List<List<String>> rows, List<String> row) {
        boolean empty = row.stream().allMatch(String::isEmpty);
        if (!empty) {
            rows.add(row);
        }
    }

    private static char detectSeparator(String text) {
        int end = text.indexOf('\n');
        String firstLine = end < 0 ? text : text.substring(0, end);
        int commas = 0, semis = 0, tabs = 0;
        boolean q = false;
        for (char c : firstLine.toCharArray()) {
            if (c == '"') {
                q = !q;
            } else if (!q) {
                if (c == ',') {
                    commas++;
                } else if (c == ';') {
                    semis++;
                } else if (c == '\t') {
                    tabs++;
                }
            }
        }
        if (semis > commas && semis >= tabs) {
            return ';';
        }
        if (tabs > commas && tabs > semis) {
            return '\t';
        }
        return ',';
    }

    // ----------------------------------------------------------------- XLSX
    private static Map<String, List<List<String>>> readXlsx(File file) throws IOException {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        try (ZipFile zip = new ZipFile(file)) {
            List<String> sharedStrings = readSharedStrings(zip);

            // map relationship ids to sheet file paths.
            Map<String, String> rels = new HashMap<>();
            Document relDoc = parse(zip, "xl/_rels/workbook.xml.rels");
            if (relDoc != null) {
                NodeList relNodes = relDoc.getElementsByTagNameNS("*", "Relationship");
                for (int i = 0; i < relNodes.getLength(); i++) {
                    Element rel = (Element) relNodes.item(i);
                    String target = rel.getAttribute("Target");
                    if (target.startsWith("/")) {
                        target = target.substring(1);
                    } else if (!target.startsWith("xl/")) {
                        target = "xl/" + target;
                    }
                    rels.put(rel.getAttribute("Id"), target);
                }
            }

            Document workbook = parse(zip, "xl/workbook.xml");
            if (workbook == null) {
                throw new IOException("Not a valid .xlsx file: " + file.getName());
            }
            NodeList sheets = workbook.getElementsByTagNameNS("*", "sheet");
            for (int i = 0; i < sheets.getLength(); i++) {
                Element sheet = (Element) sheets.item(i);
                String sheetName = sheet.getAttribute("name");
                String rid = sheet.getAttributeNS(
                        "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id");
                String path = rels.get(rid);
                if (path == null) {
                    path = "xl/worksheets/sheet" + (i + 1) + ".xml";
                }
                Document sheetDoc = parse(zip, path);
                if (sheetDoc != null) {
                    result.put(sheetName, readSheet(sheetDoc, sharedStrings));
                }
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Could not read " + file.getName() + ": " + e.getMessage(), e);
        }
        return result;
    }

    private static List<String> readSharedStrings(ZipFile zip) throws Exception {
        List<String> strings = new ArrayList<>();
        Document doc = parse(zip, "xl/sharedStrings.xml");
        if (doc == null) {
            return strings;
        }
        NodeList items = doc.getElementsByTagNameNS("*", "si");
        for (int i = 0; i < items.getLength(); i++) {
            strings.add(collectText((Element) items.item(i)));
        }
        return strings;
    }

    /**
     * Collects the text of all t elements below an element, skipping phonetic
     * runs.
     */
    private static String collectText(Element element) {
        StringBuilder sb = new StringBuilder();
        NodeList ts = element.getElementsByTagNameNS("*", "t");
        for (int j = 0; j < ts.getLength(); j++) {
            Node t = ts.item(j);
            if (t.getParentNode() != null
                    && "rPh".equals(t.getParentNode().getLocalName())) {
                continue;
            }
            sb.append(t.getTextContent());
        }
        return sb.toString();
    }

    private static List<List<String>> readSheet(Document doc, List<String> sharedStrings) {
        List<List<String>> rows = new ArrayList<>();
        NodeList rowNodes = doc.getElementsByTagNameNS("*", "row");
        for (int i = 0; i < rowNodes.getLength(); i++) {
            Element rowEl = (Element) rowNodes.item(i);
            List<String> row = new ArrayList<>();
            NodeList cells = rowEl.getElementsByTagNameNS("*", "c");
            for (int j = 0; j < cells.getLength(); j++) {
                Element c = (Element) cells.item(j);
                int col = columnIndex(c.getAttribute("r"), row.size());
                while (row.size() < col) {
                    row.add("");
                }
                row.add(cellValue(c, sharedStrings).trim());
            }
            addRow(rows, row);
        }
        return rows;
    }

    private static String cellValue(Element c, List<String> sharedStrings) {
        String type = c.getAttribute("t");
        if ("inlineStr".equals(type)) {
            return collectText(c);
        }
        NodeList vs = c.getElementsByTagNameNS("*", "v");
        if (vs.getLength() == 0) {
            return "";
        }
        String v = vs.item(0).getTextContent();
        if ("s".equals(type)) {
            try {
                return sharedStrings.get(Integer.parseInt(v.trim()));
            } catch (RuntimeException e) {
                return "";
            }
        }
        if ("b".equals(type)) {
            return "1".equals(v) ? "TRUE" : "FALSE";
        }
        // numbers: show integers without a decimal part.
        if (type.isEmpty() || "n".equals(type)) {
            try {
                double d = Double.parseDouble(v);
                if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                    return String.valueOf((long) d);
                }
                return String.valueOf(d);
            } catch (NumberFormatException e) {
                return v;
            }
        }
        return v;
    }

    /**
     * Converts a cell reference like "C7" to a zero based column index.
     */
    private static int columnIndex(String ref, int fallback) {
        if (ref == null || ref.isEmpty()) {
            return fallback;
        }
        int col = 0;
        int i = 0;
        while (i < ref.length() && Character.isLetter(ref.charAt(i))) {
            col = col * 26 + (Character.toUpperCase(ref.charAt(i)) - 'A' + 1);
            i++;
        }
        return i == 0 ? fallback : col - 1;
    }

    private static Document parse(ZipFile zip, String path) throws Exception {
        ZipEntry entry = zip.getEntry(path);
        if (entry == null) {
            return null;
        }
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setExpandEntityReferences(false);
        try {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        } catch (Exception ignored) {
        }
        DocumentBuilder builder = factory.newDocumentBuilder();
        try (InputStream in = zip.getInputStream(entry)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            in.transferTo(out);
            return builder.parse(new java.io.ByteArrayInputStream(out.toByteArray()));
        }
    }
}
