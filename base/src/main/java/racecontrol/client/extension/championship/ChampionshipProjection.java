/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.championship;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import racecontrol.client.extension.championship.ChampionshipData.ClassStandings;
import racecontrol.client.extension.championship.ChampionshipData.Driver;
import racecontrol.client.extension.championship.ChampionshipData.PointsSystem;

/**
 * Calculates the projected championship standings if every car finished in
 * its current position. Pure calculation without any dependency on the game
 * connection so it can be tested on its own.
 *
 * @author Leonard
 */
public class ChampionshipProjection {

    /**
     * Snapshot of a car on track.
     */
    public static class LiveCar {

        public final int carNumber;
        /**
         * Current overall position.
         */
        public final int position;
        /**
         * Position at the race start, 0 if unknown.
         */
        public final int startPosition;
        /**
         * True if the car holds the overall fastest lap of the session.
         */
        public final boolean fastestLap;

        public LiveCar(int carNumber, int position, int startPosition, boolean fastestLap) {
            this.carNumber = carNumber;
            this.position = position;
            this.startPosition = startPosition;
            this.fastestLap = fastestLap;
        }
    }

    /**
     * Settings for the calculation.
     */
    public static class Options {

        public boolean isRace = true;
        public boolean fastestLapBonus = true;
        public boolean poleBonus = true;
        public boolean mostOvertakesBonus = true;
        /**
         * Car numbers set as pole sitter manually. Overrides the automatic
         * pole detection for the class the car is in.
         */
        public Set<Integer> poleOverrides = new HashSet<>();
    }

    /**
     * The projection for one driver.
     */
    public static class DriverProjection {

        public final Driver driver;
        /**
         * True if the car is currently on track.
         */
        public boolean inSession;
        /**
         * Position within the class, 0 if not in the session.
         */
        public int classPosition;
        public int racePoints;
        public int bonusPoints;
        public boolean hasFastestLap;
        public boolean hasPole;
        public boolean hasMostOvertakes;
        public int projectedTotal;
        public int currentStanding;
        public int projectedStanding;

        DriverProjection(Driver driver) {
            this.driver = driver;
            this.projectedTotal = driver.points;
        }

        /**
         * Points scored in this race including bonus points.
         */
        public int pointsGained() {
            return racePoints + bonusPoints;
        }

        /**
         * Positive if the driver gains places in the championship.
         */
        public int standingChange() {
            return currentStanding - projectedStanding;
        }

        public String bonusLabel() {
            StringBuilder sb = new StringBuilder();
            if (hasPole) {
                sb.append("P ");
            }
            if (hasFastestLap) {
                sb.append("FL ");
            }
            if (hasMostOvertakes) {
                sb.append("OT ");
            }
            return sb.toString().trim();
        }
    }

    /**
     * Projected standings of one class.
     */
    public static class ClassProjection {

        public final String name;
        /**
         * Drivers ordered by their projected standing.
         */
        public final List<DriverProjection> standings;

        ClassProjection(String name, List<DriverProjection> standings) {
            this.name = name;
            this.standings = Collections.unmodifiableList(standings);
        }
    }

    /**
     * Result of a projection.
     */
    public static class Result {

        public final List<ClassProjection> classes;
        private final Map<Integer, DriverProjection> byCarNumber;

        Result(List<ClassProjection> classes, Map<Integer, DriverProjection> byCarNumber) {
            this.classes = Collections.unmodifiableList(classes);
            this.byCarNumber = byCarNumber;
        }

        public DriverProjection forCar(int carNumber) {
            return byCarNumber.get(carNumber);
        }

        public static Result empty() {
            return new Result(new ArrayList<>(), new HashMap<>());
        }
    }

    private ChampionshipProjection() {
    }

    public static Result compute(PointsSystem points,
            List<ClassStandings> classes,
            List<LiveCar> cars,
            Options options) {
        Map<Integer, DriverProjection> byCar = new HashMap<>();
        Map<String, List<DriverProjection>> byClass = new HashMap<>();
        List<String> classOrder = new ArrayList<>();
        for (ClassStandings cls : classes) {
            List<DriverProjection> list = new ArrayList<>();
            for (Driver d : cls.drivers) {
                // first class that lists a car number wins.
                if (byCar.containsKey(d.carNumber)) {
                    continue;
                }
                DriverProjection p = new DriverProjection(d);
                byCar.put(d.carNumber, p);
                list.add(p);
            }
            byClass.put(cls.name, list);
            classOrder.add(cls.name);
        }

        // live cars that are part of the championship, by class.
        Map<String, List<LiveCar>> liveByClass = new HashMap<>();
        Map<Integer, LiveCar> liveByNumber = new HashMap<>();
        for (LiveCar car : cars) {
            DriverProjection p = byCar.get(car.carNumber);
            if (p == null || car.position <= 0) {
                continue;
            }
            liveByNumber.put(car.carNumber, car);
            liveByClass.computeIfAbsent(p.driver.className, k -> new ArrayList<>()).add(car);
        }

        // class positions and race points.
        for (var entry : liveByClass.entrySet()) {
            List<LiveCar> list = entry.getValue();
            list.sort(Comparator.comparingInt(c -> c.position));
            for (int i = 0; i < list.size(); i++) {
                DriverProjection p = byCar.get(list.get(i).carNumber);
                p.inSession = true;
                p.classPosition = i + 1;
                p.racePoints = points.pointsFor(i + 1);
            }
        }

        // fastest lap: one car overall.
        if (options.fastestLapBonus && options.isRace && points.fastestLapPoints != 0) {
            for (LiveCar car : liveByNumber.values()) {
                if (car.fastestLap) {
                    DriverProjection p = byCar.get(car.carNumber);
                    p.hasFastestLap = true;
                    p.bonusPoints += points.fastestLapPoints;
                    break;
                }
            }
        }

        // pole: one per class. Manual overrides first, then start positions.
        if (options.poleBonus && options.isRace && points.polePoints != 0) {
            Set<String> classesWithOverride = new HashSet<>();
            for (int carNumber : options.poleOverrides) {
                DriverProjection p = byCar.get(carNumber);
                if (p != null && classesWithOverride.add(p.driver.className)) {
                    p.hasPole = true;
                    p.bonusPoints += points.polePoints;
                }
            }
            {
                for (var entry : liveByClass.entrySet()) {
                    if (classesWithOverride.contains(entry.getKey())) {
                        continue;
                    }
                    entry.getValue().stream()
                            .filter(c -> c.startPosition > 0)
                            .min(Comparator.comparingInt(c -> c.startPosition))
                            .ifPresent(c -> {
                                DriverProjection p = byCar.get(c.carNumber);
                                p.hasPole = true;
                                p.bonusPoints += points.polePoints;
                            });
                }
            }
        }

        // most overtakes: most places gained since the start, one car overall.
        // Ties go to the car further ahead.
        if (options.mostOvertakesBonus && options.isRace && points.mostOvertakesPoints != 0) {
            liveByNumber.values().stream()
                    .filter(c -> c.startPosition > 0 && c.startPosition - c.position > 0)
                    .max(Comparator.<LiveCar>comparingInt(c -> c.startPosition - c.position)
                            .thenComparing(Comparator.<LiveCar>comparingInt(c -> c.position).reversed()))
                    .ifPresent(c -> {
                        DriverProjection p = byCar.get(c.carNumber);
                        p.hasMostOvertakes = true;
                        p.bonusPoints += points.mostOvertakesPoints;
                    });
        }

        // standings per class.
        List<ClassProjection> result = new ArrayList<>();
        for (String className : classOrder) {
            List<DriverProjection> list = byClass.get(className);
            // current standings: points, then order in the file.
            list.sort(Comparator.<DriverProjection>comparingInt(p -> -p.driver.points)
                    .thenComparingInt(p -> p.driver.fileOrder));
            for (int i = 0; i < list.size(); i++) {
                DriverProjection p = list.get(i);
                p.currentStanding = i + 1;
                p.projectedTotal = p.driver.points + p.pointsGained();
            }
            // projected standings: total, count back, current standing.
            Map<DriverProjection, int[]> countBack = new HashMap<>();
            for (DriverProjection p : list) {
                countBack.put(p, countBack(p, points));
            }
            list.sort(Comparator.<DriverProjection>comparingInt(p -> -p.projectedTotal)
                    .thenComparing((a, b) -> compareCountBack(countBack.get(a), countBack.get(b)))
                    .thenComparingInt(p -> p.currentStanding));
            for (int i = 0; i < list.size(); i++) {
                list.get(i).projectedStanding = i + 1;
            }
            result.add(new ClassProjection(className, new ArrayList<>(list)));
        }
        return new Result(result, byCar);
    }

    private static final int COUNT_BACK_DEPTH = 64;

    private static int[] countBack(DriverProjection p, PointsSystem points) {
        int[] counts = new int[COUNT_BACK_DEPTH];
        for (int i = 0; i < p.driver.raceResults.size(); i++) {
            int pos = i < p.driver.racePositions.size() ? p.driver.racePositions.get(i) : 0;
            if (pos <= 0) {
                pos = points.estimatePosition(p.driver.raceResults.get(i));
            }
            if (pos > 0 && pos <= COUNT_BACK_DEPTH) {
                counts[pos - 1]++;
            }
        }
        if (p.inSession && p.classPosition > 0 && p.classPosition <= COUNT_BACK_DEPTH) {
            counts[p.classPosition - 1]++;
        }
        return counts;
    }

    /**
     * More better results sorts first.
     */
    private static int compareCountBack(int[] a, int[] b) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return Integer.compare(b[i], a[i]);
            }
        }
        return 0;
    }
}
