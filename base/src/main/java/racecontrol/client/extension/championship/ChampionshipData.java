/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.championship;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Data loaded from the championship spreadsheets: the points system and the
 * current standings for every class.
 *
 * @author Leonard
 */
public class ChampionshipData {

    private ChampionshipData() {
    }

    /**
     * A driver in the championship standings of one class.
     */
    public static class Driver {

        public final String className;
        public final int carNumber;
        public final String name;
        public final String carName;
        public final int points;
        /**
         * Points scored in each previous race. Used for tie breaks.
         */
        public final List<Integer> raceResults;
        /**
         * Position in the standings file. Used as the final tie break.
         */
        public final int fileOrder;
        /**
         * Short name (three letters), team and the notes kept for the driver.
         * Empty if not known.
         */
        public final String shortName;
        public final String team;
        public final String notes;
        /**
         * Class position in each previous race, 0 if unknown. Same order as
         * raceResults. Used for tie breaks when known.
         */
        public final List<Integer> racePositions;

        public Driver(String className, int carNumber, String name, String carName,
                int points, List<Integer> raceResults, int fileOrder) {
            this(className, carNumber, name, carName, points, raceResults, fileOrder,
                    "", "", "", new ArrayList<>());
        }

        public Driver(String className, int carNumber, String name, String carName,
                int points, List<Integer> raceResults, int fileOrder,
                String shortName, String team, String notes, List<Integer> racePositions) {
            this.className = className;
            this.carNumber = carNumber;
            this.name = name;
            this.carName = carName;
            this.points = points;
            this.raceResults = Collections.unmodifiableList(raceResults);
            this.fileOrder = fileOrder;
            this.shortName = shortName;
            this.team = team;
            this.notes = notes;
            this.racePositions = Collections.unmodifiableList(racePositions);
        }

        /**
         * Label for messages: car number and driver name.
         */
        public String label() {
            return "#" + carNumber + " " + name;
        }
    }

    /**
     * The standings of one class.
     */
    public static class ClassStandings {

        public final String name;
        public final String sourceFile;
        public final List<Driver> drivers;

        public ClassStandings(String name, String sourceFile, List<Driver> drivers) {
            this.name = name;
            this.sourceFile = sourceFile;
            this.drivers = Collections.unmodifiableList(drivers);
        }
    }

    /**
     * Points awarded per finishing position plus bonus points.
     */
    public static class PointsSystem {

        /**
         * Finishing position to points.
         */
        public final TreeMap<Integer, Integer> positionPoints;
        public final int fastestLapPoints;
        public final int polePoints;
        public final int mostOvertakesPoints;
        public final String sourceFile;

        public PointsSystem(TreeMap<Integer, Integer> positionPoints,
                int fastestLapPoints, int polePoints, int mostOvertakesPoints,
                String sourceFile) {
            this.positionPoints = positionPoints;
            this.fastestLapPoints = fastestLapPoints;
            this.polePoints = polePoints;
            this.mostOvertakesPoints = mostOvertakesPoints;
            this.sourceFile = sourceFile;
        }

        public int pointsFor(int position) {
            return positionPoints.getOrDefault(position, 0);
        }

        /**
         * Estimates the finishing position from the points a driver scored in
         * a race (which may include bonus points). Used for count back tie
         * breaks. Returns 0 if no points were scored.
         */
        public int estimatePosition(int points) {
            if (points <= 0) {
                return 0;
            }
            for (var e : positionPoints.entrySet()) {
                if (e.getValue() <= points) {
                    return e.getKey();
                }
            }
            return 0;
        }

        /**
         * Default points system (the one in the example Points.xlsx).
         */
        public static PointsSystem defaultSystem() {
            int[] pts = {25, 18, 15, 12, 10, 8, 6, 4, 2, 1};
            TreeMap<Integer, Integer> map = new TreeMap<>();
            for (int i = 0; i < pts.length; i++) {
                map.put(i + 1, pts[i]);
            }
            return new PointsSystem(map, 1, 1, 1, "");
        }
    }

    // ------------------------------------------------------------- parsing
    /**
     * Loads the standings for one class.
     *
     * @param file the standings file.
     * @param className the class name to use.
     */
    public static ClassStandings loadStandings(File file, String className) throws IOException {
        var sheets = TableFileReader.readSheets(file);
        if (sheets.isEmpty()) {
            throw new IOException(file.getName() + " contains no data.");
        }
        List<List<String>> rows = sheets.values().iterator().next();
        int headerIndex = -1;
        int colCar = -1, colPoints = -1, colName = -1, colCarName = -1;
        List<Integer> raceCols = new ArrayList<>();
        // find the header row within the first 10 rows.
        for (int r = 0; r < Math.min(10, rows.size()) && headerIndex < 0; r++) {
            List<String> row = rows.get(r);
            int car = -1, points = -1, name = -1, carName = -1;
            List<Integer> races = new ArrayList<>();
            for (int c = 0; c < row.size(); c++) {
                String h = normalize(row.get(c));
                if (car < 0 && (h.equals("car no") || h.equals("car number")
                        || h.equals("car #") || h.equals("car nr")
                        || h.equals("number") || h.equals("race number"))) {
                    car = c;
                } else if (points < 0 && (h.equals("total points")
                        || h.equals("total") || h.equals("points") || h.equals("pts"))) {
                    points = c;
                } else if (name < 0 && (h.equals("driver name") || h.equals("driver")
                        || h.equals("name"))) {
                    name = c;
                } else if (carName < 0 && (h.equals("car name") || h.equals("car")
                        || h.equals("car model"))) {
                    carName = c;
                } else if (h.startsWith("race") || h.startsWith("round")
                        || h.matches("r\\d+")) {
                    races.add(c);
                }
            }
            if (car >= 0 && points >= 0) {
                headerIndex = r;
                colCar = car;
                colPoints = points;
                colName = name;
                colCarName = carName;
                raceCols = races;
            }
        }
        if (headerIndex < 0) {
            throw new IOException(file.getName()
                    + ": could not find the header row. It needs a \"Car no\" and a \"Total Points\" column.");
        }
        List<Driver> drivers = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (int r = headerIndex + 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            String carStr = cell(row, colCar);
            Integer carNumber = parseInt(carStr);
            if (carNumber == null) {
                if (!carStr.isEmpty()) {
                    skipped.add(carStr);
                }
                continue;
            }
            Integer points = parseInt(cell(row, colPoints));
            List<Integer> results = new ArrayList<>();
            for (int c : raceCols) {
                Integer v = parseInt(cell(row, c));
                results.add(v == null ? 0 : v);
            }
            String carName = cell(row, colCarName);
            if (carName.startsWith("Car #")) {
                carName = carName.substring(5);
            }
            drivers.add(new Driver(className, carNumber, cell(row, colName), carName,
                    points == null ? 0 : points, results, drivers.size()));
        }
        if (drivers.isEmpty()) {
            throw new IOException(file.getName() + ": no drivers with a car number found.");
        }
        return new ClassStandings(className, file.getAbsolutePath(), drivers);
    }

    /**
     * Loads the points system. Expects a sheet with "Position" and "Points"
     * columns and optionally a sheet with bonus points ("Bonus", "Points").
     */
    public static PointsSystem loadPointsSystem(File file) throws IOException {
        var sheets = TableFileReader.readSheets(file);
        TreeMap<Integer, Integer> positionPoints = new TreeMap<>();
        Integer fastestLap = null, pole = null, overtakes = null;
        for (Map.Entry<String, List<List<String>>> sheet : sheets.entrySet()) {
            List<List<String>> rows = sheet.getValue();
            if (rows.isEmpty()) {
                continue;
            }
            List<String> header = rows.get(0);
            int colPos = -1, colPoints = -1, colBonus = -1;
            for (int c = 0; c < header.size(); c++) {
                String h = normalize(header.get(c));
                if (colPos < 0 && (h.equals("position") || h.equals("pos") || h.equals("place"))) {
                    colPos = c;
                } else if (colPoints < 0 && (h.equals("points") || h.equals("pts"))) {
                    colPoints = c;
                } else if (colBonus < 0 && h.startsWith("bonus")) {
                    colBonus = c;
                }
            }
            if (colPoints < 0) {
                continue;
            }
            for (int r = 1; r < rows.size(); r++) {
                List<String> row = rows.get(r);
                Integer pts = parseInt(cell(row, colPoints));
                if (pts == null) {
                    continue;
                }
                if (colPos >= 0) {
                    Integer pos = parseInt(cell(row, colPos));
                    if (pos != null && pos > 0) {
                        positionPoints.put(pos, pts);
                    }
                } else if (colBonus >= 0) {
                    String bonus = normalize(cell(row, colBonus));
                    if (bonus.contains("fastest")) {
                        fastestLap = pts;
                    } else if (bonus.contains("pole")) {
                        pole = pts;
                    } else if (bonus.contains("overtake")) {
                        overtakes = pts;
                    }
                }
            }
        }
        if (positionPoints.isEmpty()) {
            throw new IOException(file.getName()
                    + ": no points table found. It needs a \"Position\" and a \"Points\" column.");
        }
        return new PointsSystem(positionPoints,
                fastestLap == null ? 0 : fastestLap,
                pole == null ? 0 : pole,
                overtakes == null ? 0 : overtakes,
                file.getAbsolutePath());
    }

    /**
     * Guesses a class name from a file name, e.g. "standings_sos3_pro.csv"
     * becomes "Pro".
     */
    public static String classNameFromFile(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        String[] parts = name.split("[_\\-\\s]+");
        String last = parts.length > 0 ? parts[parts.length - 1] : name;
        if (last.isEmpty()) {
            return name;
        }
        return last.substring(0, 1).toUpperCase(Locale.ROOT) + last.substring(1);
    }

    private static String cell(List<String> row, int col) {
        if (col < 0 || col >= row.size()) {
            return "";
        }
        return row.get(col).trim();
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /**
     * Parses the leading integer of a string, e.g. "1st" -> 1, "25" -> 25,
     * "#707" -> 707, "12.0" -> 12.
     */
    static Integer parseInt(String s) {
        if (s == null) {
            return null;
        }
        s = s.trim();
        if (s.startsWith("#")) {
            s = s.substring(1).trim();
        }
        int i = 0;
        boolean neg = false;
        if (i < s.length() && s.charAt(i) == '-') {
            neg = true;
            i++;
        }
        int start = i;
        while (i < s.length() && Character.isDigit(s.charAt(i))) {
            i++;
        }
        if (i == start) {
            return null;
        }
        try {
            int v = Integer.parseInt(s.substring(start, i));
            return neg ? -v : v;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
