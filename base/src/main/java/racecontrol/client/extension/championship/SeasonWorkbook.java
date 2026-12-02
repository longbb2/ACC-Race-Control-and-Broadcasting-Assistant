/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.championship;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import racecontrol.client.extension.championship.ChampionshipData.ClassStandings;
import racecontrol.client.extension.championship.ChampionshipData.Driver;
import racecontrol.client.extension.championship.ChampionshipData.PointsSystem;

/**
 * The season workbook: one .xlsx file that holds the season settings, the
 * points system, the drivers with their notes and every race result. It is
 * loaded before a race and saved after it. Totals are always calculated from
 * the results, so nobody has to do any hand maths.
 *
 * @author Leonard
 */
public class SeasonWorkbook {

    public static final String SHEET_SEASON = "Season";
    public static final String SHEET_POINTS = "Points";
    public static final String SHEET_DRIVERS = "Drivers";
    public static final String SHEET_RESULTS = "Results";
    public static final String SHEET_STANDINGS = "Standings";
    public static final String SHEET_README = "Read me";

    /**
     * A driver of the season.
     */
    public static class Entry {

        public int carNumber;
        public String name = "";
        public String shortName = "";
        public String className = "";
        public String carName = "";
        public String team = "";
        public String notes = "";
        /**
         * Penalty (negative) or bonus (positive) points.
         */
        public int adjustment;
    }

    /**
     * The result of one driver in one round.
     */
    public static class ResultRow {

        public int round;
        public String track = "";
        public int carNumber;
        public String className = "";
        /**
         * Position within the class, 0 if unknown.
         */
        public int classPosition;
        public int points;
        public int bonusPoints;
        public String bonuses = "";
        public String status = "Finished";
        /**
         * "imported" for rounds converted from the old standings files.
         */
        public String source = "";

        public int score() {
            return points + bonusPoints;
        }
    }

    public String championship = "";
    public int totalRounds = 0;
    public String strikingDistance = "";
    public String defaultPitLoss = "";
    public final TreeMap<Integer, Integer> positionPoints = new TreeMap<>();
    public int fastestLapPoints;
    public int polePoints;
    public int mostOvertakesPoints;
    public final List<Entry> drivers = new ArrayList<>();
    public final List<ResultRow> results = new ArrayList<>();
    /**
     * Round summary sheets, kept as they are when the file is saved again.
     * Keyed by sheet name.
     */
    public final Map<String, List<List<String>>> summaries = new LinkedHashMap<>();

    // ------------------------------------------------------------ queries
    public Entry find(int carNumber) {
        for (Entry e : drivers) {
            if (e.carNumber == carNumber) {
                return e;
            }
        }
        return null;
    }

    public int lastRound() {
        int max = 0;
        for (ResultRow r : results) {
            max = Math.max(max, r.round);
        }
        for (String name : summaries.keySet()) {
            Integer n = roundOfSummary(name);
            if (n != null) {
                max = Math.max(max, n);
            }
        }
        return max;
    }

    public int roundsRemaining() {
        return Math.max(0, totalRounds - lastRound());
    }

    public List<String> classNames() {
        List<String> names = new ArrayList<>();
        for (Entry e : drivers) {
            if (!names.contains(e.className)) {
                names.add(e.className);
            }
        }
        return names;
    }

    public PointsSystem pointsSystem() {
        TreeMap<Integer, Integer> map = new TreeMap<>(positionPoints);
        return new PointsSystem(map, fastestLapPoints, polePoints, mostOvertakesPoints, "");
    }

    /**
     * Points of a driver in a round including bonus points. 0 if the driver
     * has no result in that round.
     */
    public int roundScore(int carNumber, int round) {
        int sum = 0;
        for (ResultRow r : results) {
            if (r.carNumber == carNumber && r.round == round) {
                sum += r.score();
            }
        }
        return sum;
    }

    public int total(Entry e) {
        int sum = e.adjustment;
        for (ResultRow r : results) {
            if (r.carNumber == e.carNumber) {
                sum += r.score();
            }
        }
        return sum;
    }

    /**
     * Builds the standings per class from the results. Drivers are ordered by
     * total points, then count back (best finishes), then the order in the
     * Drivers sheet.
     */
    public List<ClassStandings> toStandings() {
        int rounds = lastRound();
        PointsSystem ps = pointsSystem();
        List<ClassStandings> out = new ArrayList<>();
        for (String cls : classNames()) {
            List<Driver> unordered = new ArrayList<>();
            for (Entry e : drivers) {
                if (!e.className.equals(cls)) {
                    continue;
                }
                List<Integer> pts = new ArrayList<>();
                List<Integer> pos = new ArrayList<>();
                for (int r = 1; r <= rounds; r++) {
                    pts.add(roundScore(e.carNumber, r));
                    int p = 0;
                    for (ResultRow row : results) {
                        if (row.carNumber == e.carNumber && row.round == r) {
                            p = row.classPosition;
                        }
                    }
                    pos.add(p);
                }
                unordered.add(new Driver(cls, e.carNumber, e.name, e.carName, total(e),
                        pts, unordered.size(), e.shortName, e.team, e.notes, pos));
            }
            Map<Driver, int[]> counts = new HashMap<>();
            for (Driver d : unordered) {
                counts.put(d, finishCounts(d, ps));
            }
            List<Driver> sorted = new ArrayList<>(unordered);
            sorted.sort(Comparator.<Driver>comparingInt(d -> -d.points)
                    .thenComparing((a, b) -> compareCounts(counts.get(a), counts.get(b)))
                    .thenComparingInt(d -> d.fileOrder));
            List<Driver> ordered = new ArrayList<>();
            for (int i = 0; i < sorted.size(); i++) {
                Driver d = sorted.get(i);
                ordered.add(new Driver(cls, d.carNumber, d.name, d.carName, d.points,
                        new ArrayList<>(d.raceResults), i, d.shortName, d.team, d.notes,
                        new ArrayList<>(d.racePositions)));
            }
            out.add(new ClassStandings(cls, "", ordered));
        }
        return out;
    }

    private static int[] finishCounts(Driver d, PointsSystem ps) {
        int[] counts = new int[64];
        for (int i = 0; i < d.raceResults.size(); i++) {
            int pos = i < d.racePositions.size() ? d.racePositions.get(i) : 0;
            if (pos <= 0) {
                pos = ps.estimatePosition(d.raceResults.get(i));
            }
            if (pos > 0 && pos <= counts.length) {
                counts[pos - 1]++;
            }
        }
        return counts;
    }

    private static int compareCounts(int[] a, int[] b) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return Integer.compare(b[i], a[i]);
            }
        }
        return 0;
    }

    // ----------------------------------------------------------- changes
    /**
     * Replaces all results of a round and its summary.
     */
    public void setRound(int round, List<ResultRow> rows, List<List<String>> summary) {
        results.removeIf(r -> r.round == round);
        results.addAll(rows);
        results.sort(Comparator.<ResultRow>comparingInt(r -> r.round)
                .thenComparing(r -> r.className)
                .thenComparingInt(r -> r.classPosition == 0 ? 999 : r.classPosition));
        summaries.remove(summaryName(round));
        if (summary != null) {
            summaries.put(summaryName(round), summary);
        }
        if (round > totalRounds && totalRounds > 0) {
            totalRounds = round;
        }
    }

    public static String summaryName(int round) {
        return "Round " + round + " summary";
    }

    static Integer roundOfSummary(String sheetName) {
        Matcher m = Pattern.compile("(?i)^round\\s+(\\d+)\\s+summary$").matcher(sheetName.trim());
        return m.matches() ? Integer.valueOf(m.group(1)) : null;
    }

    // ------------------------------------------------------------ factory
    /**
     * An empty workbook with the default points system.
     */
    public static SeasonWorkbook template() {
        SeasonWorkbook wb = new SeasonWorkbook();
        PointsSystem def = PointsSystem.defaultSystem();
        wb.championship = "My championship";
        wb.totalRounds = 8;
        wb.strikingDistance = "1.0";
        wb.defaultPitLoss = "30";
        wb.positionPoints.putAll(def.positionPoints);
        wb.fastestLapPoints = def.fastestLapPoints;
        wb.polePoints = def.polePoints;
        wb.mostOvertakesPoints = def.mostOvertakesPoints;
        String[] classes = {"Pro", "Amateur", "Junior"};
        int[] numbers = {1, 101, 201};
        for (int i = 0; i < classes.length; i++) {
            Entry e = new Entry();
            e.carNumber = numbers[i];
            e.name = "Example driver " + (i + 1);
            e.className = classes[i];
            e.notes = "Replace this row with your drivers.";
            wb.drivers.add(e);
        }
        return wb;
    }

    private static final Pattern SHORT = Pattern.compile("^(.*?)\\s*\\[([^\\]]+)\\]\\s*$");

    /**
     * Converts the old separate files (points file and one standings file per
     * class) into a workbook. Rounds come over as points only: class
     * positions are estimated from the points, so those rounds are marked as
     * imported.
     */
    public static SeasonWorkbook fromLegacy(PointsSystem points, List<ClassStandings> classes) {
        SeasonWorkbook wb = new SeasonWorkbook();
        wb.championship = "My championship";
        wb.strikingDistance = "1.0";
        wb.defaultPitLoss = "30";
        wb.positionPoints.putAll(points.positionPoints);
        wb.fastestLapPoints = points.fastestLapPoints;
        wb.polePoints = points.polePoints;
        wb.mostOvertakesPoints = points.mostOvertakesPoints;
        int rounds = 0;
        for (ClassStandings cls : classes) {
            for (Driver d : cls.drivers) {
                Entry e = new Entry();
                e.carNumber = d.carNumber;
                e.className = cls.name;
                e.carName = d.carName;
                Matcher m = SHORT.matcher(d.name);
                if (m.matches()) {
                    e.name = m.group(1).trim();
                    e.shortName = m.group(2).trim();
                } else {
                    e.name = d.name;
                }
                int sum = 0;
                for (int i = 0; i < d.raceResults.size(); i++) {
                    int pts = d.raceResults.get(i);
                    rounds = Math.max(rounds, i + 1);
                    if (pts <= 0) {
                        continue;
                    }
                    ResultRow r = new ResultRow();
                    r.round = i + 1;
                    r.carNumber = d.carNumber;
                    r.className = cls.name;
                    r.classPosition = points.estimatePosition(pts);
                    r.points = pts;
                    r.source = "imported";
                    wb.results.add(r);
                    sum += pts;
                }
                e.adjustment = d.points - sum;
                wb.drivers.add(e);
            }
        }
        wb.totalRounds = Math.max(rounds, 1);
        wb.results.sort(Comparator.<ResultRow>comparingInt(r -> r.round)
                .thenComparing(r -> r.className)
                .thenComparingInt(r -> r.classPosition == 0 ? 999 : r.classPosition));
        return wb;
    }

    // ------------------------------------------------------------ reading
    public static SeasonWorkbook load(File file) throws IOException {
        Map<String, List<List<String>>> sheets = TableFileReader.readSheets(file);
        SeasonWorkbook wb = new SeasonWorkbook();
        List<List<String>> drivers = sheet(sheets, SHEET_DRIVERS);
        List<List<String>> points = sheet(sheets, SHEET_POINTS);
        if (drivers == null || points == null) {
            throw new IOException(file.getName() + " is not a season file: it needs a \"Points\" and a \"Drivers\" sheet.");
        }
        List<List<String>> season = sheet(sheets, SHEET_SEASON);
        if (season != null) {
            wb.readSeason(season);
        }
        wb.readPoints(points, file);
        wb.readDrivers(drivers, file);
        List<List<String>> results = sheet(sheets, SHEET_RESULTS);
        if (results != null) {
            wb.readResults(results);
        }
        for (var e : sheets.entrySet()) {
            if (roundOfSummary(e.getKey()) != null) {
                wb.summaries.put(e.getKey(), e.getValue());
            }
        }
        return wb;
    }

    private static List<List<String>> sheet(Map<String, List<List<String>>> sheets, String name) {
        for (var e : sheets.entrySet()) {
            if (e.getKey().trim().equalsIgnoreCase(name)) {
                return e.getValue();
            }
        }
        return null;
    }

    private void readSeason(List<List<String>> rows) {
        for (List<String> row : rows) {
            String key = norm(cell(row, 0));
            String value = cell(row, 1);
            if (key.startsWith("championship") || key.equals("name")) {
                championship = value;
            } else if (key.startsWith("total rounds") || key.equals("rounds")) {
                Integer v = ChampionshipData.parseInt(value);
                totalRounds = v == null ? 0 : v;
            } else if (key.startsWith("striking")) {
                strikingDistance = value;
            } else if (key.startsWith("default pit")) {
                defaultPitLoss = value;
            }
        }
    }

    private void readPoints(List<List<String>> rows, File file) throws IOException {
        if (rows.isEmpty()) {
            throw new IOException(file.getName() + ": the Points sheet is empty.");
        }
        List<String> header = rows.get(0);
        int colPos = -1, colPts = -1, colBonus = -1, colBonusPts = -1;
        for (int c = 0; c < header.size(); c++) {
            String h = norm(header.get(c));
            if (colPos < 0 && (h.equals("position") || h.equals("pos"))) {
                colPos = c;
            } else if (colPos >= 0 && colPts < 0 && (h.equals("points") || h.equals("pts"))) {
                colPts = c;
            } else if (colBonus < 0 && h.startsWith("bonus")) {
                colBonus = c;
            } else if (colBonus >= 0 && colBonusPts < 0 && (h.equals("points") || h.equals("pts"))) {
                colBonusPts = c;
            }
        }
        if (colPos < 0 || colPts < 0) {
            throw new IOException(file.getName() + ": the Points sheet needs \"Position\" and \"Points\" columns.");
        }
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            Integer pos = ChampionshipData.parseInt(cell(row, colPos));
            Integer pts = ChampionshipData.parseInt(cell(row, colPts));
            if (pos != null && pos > 0 && pts != null) {
                positionPoints.put(pos, pts);
            }
            if (colBonus >= 0 && colBonusPts >= 0) {
                String bonus = norm(cell(row, colBonus));
                Integer bp = ChampionshipData.parseInt(cell(row, colBonusPts));
                if (bp != null) {
                    if (bonus.contains("fastest")) {
                        fastestLapPoints = bp;
                    } else if (bonus.contains("pole")) {
                        polePoints = bp;
                    } else if (bonus.contains("overtake") || bonus.contains("places")) {
                        mostOvertakesPoints = bp;
                    }
                }
            }
        }
        if (positionPoints.isEmpty()) {
            throw new IOException(file.getName() + ": the Points sheet has no points table.");
        }
    }

    private static Map<String, Integer> headerMap(List<String> header) {
        Map<String, Integer> map = new HashMap<>();
        for (int c = 0; c < header.size(); c++) {
            map.putIfAbsent(norm(header.get(c)), c);
        }
        return map;
    }

    private static int col(Map<String, Integer> map, String... names) {
        for (String n : names) {
            Integer i = map.get(n);
            if (i != null) {
                return i;
            }
        }
        return -1;
    }

    private void readDrivers(List<List<String>> rows, File file) throws IOException {
        if (rows.isEmpty()) {
            throw new IOException(file.getName() + ": the Drivers sheet is empty.");
        }
        Map<String, Integer> h = headerMap(rows.get(0));
        int cNo = col(h, "car no", "car number", "car #", "number", "no");
        int cName = col(h, "driver name", "driver", "name");
        int cShort = col(h, "short name", "short", "abbreviation");
        int cClass = col(h, "class", "category");
        int cCar = col(h, "car", "car name", "car model");
        int cTeam = col(h, "team");
        int cNotes = col(h, "notes", "note");
        int cAdj = col(h, "adjustment", "adjustment points", "penalty");
        if (cNo < 0) {
            throw new IOException(file.getName() + ": the Drivers sheet needs a \"Car no\" column.");
        }
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            Integer no = ChampionshipData.parseInt(cell(row, cNo));
            if (no == null) {
                continue;
            }
            Entry e = new Entry();
            e.carNumber = no;
            e.name = cell(row, cName);
            e.shortName = cell(row, cShort);
            e.className = cell(row, cClass);
            e.carName = cell(row, cCar);
            e.team = cell(row, cTeam);
            e.notes = cell(row, cNotes);
            Integer adj = ChampionshipData.parseInt(cell(row, cAdj));
            e.adjustment = adj == null ? 0 : adj;
            if (e.className.isEmpty()) {
                e.className = "Class";
            }
            drivers.add(e);
        }
        if (drivers.isEmpty()) {
            throw new IOException(file.getName() + ": the Drivers sheet has no drivers.");
        }
    }

    private void readResults(List<List<String>> rows) {
        if (rows.isEmpty()) {
            return;
        }
        Map<String, Integer> h = headerMap(rows.get(0));
        int cRound = col(h, "round", "race");
        int cTrack = col(h, "track");
        int cNo = col(h, "car no", "car number", "number");
        int cClass = col(h, "class");
        int cPos = col(h, "class pos", "class position", "position", "pos");
        int cPts = col(h, "race points", "points");
        int cBonus = col(h, "bonus points", "bonus");
        int cBonuses = col(h, "bonuses");
        int cStatus = col(h, "status");
        int cSource = col(h, "source");
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            Integer round = ChampionshipData.parseInt(cell(row, cRound));
            Integer no = ChampionshipData.parseInt(cell(row, cNo));
            if (round == null || no == null) {
                continue;
            }
            ResultRow x = new ResultRow();
            x.round = round;
            x.carNumber = no;
            x.track = cell(row, cTrack);
            x.className = cell(row, cClass);
            if (x.className.isEmpty()) {
                Entry d = find(no);
                x.className = d == null ? "" : d.className;
            }
            Integer p = ChampionshipData.parseInt(cell(row, cPos));
            x.classPosition = p == null ? 0 : p;
            Integer pts = ChampionshipData.parseInt(cell(row, cPts));
            x.points = pts == null ? 0 : pts;
            Integer b = ChampionshipData.parseInt(cell(row, cBonus));
            x.bonusPoints = b == null ? 0 : b;
            x.bonuses = cell(row, cBonuses);
            x.status = cell(row, cStatus);
            x.source = cell(row, cSource);
            results.add(x);
        }
    }

    private static String cell(List<String> row, int c) {
        return c < 0 || c >= row.size() ? "" : row.get(c).trim();
    }

    private static String norm(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    // ------------------------------------------------------------ writing
    public void save(File file) throws IOException {
        XlsxWriter x = new XlsxWriter();

        var season = x.addSheet(SHEET_SEASON).widths(26, 30, 4, 70);
        season.title("Season").blank();
        season.row("Championship", championship);
        season.row("Total rounds", totalRounds);
        season.row("Striking distance (s)", strikingDistance);
        season.row("Default pit loss (s)", defaultPitLoss);

        var pts = x.addSheet(SHEET_POINTS).widths(12, 10, 4, 22, 10);
        pts.header("Position", "Points", "", "Bonus", "Points");
        String[] bonusNames = {"Fastest lap", "Pole position", "Most places gained"};
        int[] bonusValues = {fastestLapPoints, polePoints, mostOvertakesPoints};
        int rows = Math.max(positionPoints.size(), 3);
        List<Map.Entry<Integer, Integer>> pp = new ArrayList<>(positionPoints.entrySet());
        for (int i = 0; i < rows; i++) {
            Object a = i < pp.size() ? (Object) pp.get(i).getKey() : "";
            Object b = i < pp.size() ? (Object) pp.get(i).getValue() : "";
            Object c = i < 3 ? bonusNames[i] : "";
            Object d = i < 3 ? (Object) bonusValues[i] : "";
            pts.row(a, b, "", c, d);
        }

        var drv = x.addSheet(SHEET_DRIVERS).widths(9, 28, 11, 12, 28, 22, 60, 12);
        drv.header("Car no", "Driver name", "Short name", "Class", "Car", "Team", "Notes", "Adjustment");
        for (Entry e : drivers) {
            drv.row(e.carNumber, e.name, e.shortName, e.className, e.carName, e.team, e.notes, e.adjustment);
        }

        var res = x.addSheet(SHEET_RESULTS).widths(8, 22, 9, 12, 11, 13, 13, 14, 12, 11);
        res.header("Round", "Track", "Car no", "Class", "Class pos", "Race points",
                "Bonus points", "Bonuses", "Status", "Source");
        for (ResultRow r : results) {
            res.row(r.round, r.track, r.carNumber, r.className,
                    r.classPosition == 0 ? "" : (Object) r.classPosition,
                    r.points, r.bonusPoints, r.bonuses, r.status, r.source);
        }

        writeStandings(x.addSheet(SHEET_STANDINGS));

        for (var e : summaries.entrySet()) {
            var s = x.addSheet(e.getKey());
            for (List<String> row : e.getValue()) {
                s.row(row.toArray());
            }
        }

        var readme = x.addSheet(SHEET_README).widths(110);
        readme.title("How this file works").blank();
        for (String line : new String[]{
            "Season: championship name, number of rounds, striking distance and default pit loss.",
            "Points: points per finishing position, and the bonus points.",
            "Drivers: one row per driver. Edit names and notes here (or in the app). Adjustment is a penalty (negative) or bonus (positive) in points.",
            "Results: one row per driver per round. The app adds a round after each race (\"Save race\"). You can correct any row.",
            "Standings: worked out from Results on every save. Do not edit, it is rewritten.",
            "Round N summary: the wrap-up of each race, written by the app.",
            "Totals are always calculated from Results and Adjustment, so there is no hand maths."}) {
            readme.row(line);
        }
        x.write(file);
    }

    private void writeStandings(XlsxWriter.Sheet sheet) {
        int rounds = lastRound();
        for (ClassStandings cls : toStandings()) {
            sheet.title(cls.name).blank();
            List<Object> head = new ArrayList<>();
            head.add("Pos");
            head.add("Car no");
            head.add("Driver");
            head.add("Car");
            for (int r = 1; r <= rounds; r++) {
                head.add("R" + r);
            }
            head.add("Adjustment");
            head.add("Total");
            sheet.header(head.toArray());
            int pos = 1;
            for (Driver d : cls.drivers) {
                List<Object> row = new ArrayList<>();
                row.add(pos++);
                row.add(d.carNumber);
                row.add(d.name);
                row.add(d.carName);
                Entry e = find(d.carNumber);
                for (int r = 0; r < rounds; r++) {
                    int v = d.raceResults.get(r);
                    row.add(v == 0 ? "" : (Object) v);
                }
                row.add(e == null ? 0 : e.adjustment);
                row.add(d.points);
                sheet.row(row.toArray());
            }
            sheet.blank();
        }
    }
}
