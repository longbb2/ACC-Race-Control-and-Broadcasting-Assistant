/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.analysis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * Pace, gap trend and catch prediction per car. Pure calculation without any
 * dependency on the game connection so it can be tested on its own.
 *
 * @author Leonard
 */
public class RaceAnalysis {

    /**
     * Number of clean laps the pace is averaged over.
     */
    public static final int PACE_LAPS = 3;
    /**
     * Number of gap samples used for the closing rate (3 samples = 2 laps).
     */
    private static final int MAX_SAMPLES = 4;
    private static final int MIN_SAMPLES = 3;
    /**
     * Closing rate in seconds per lap that counts as no change.
     */
    private static final double FLAT_RATE = 0.05;
    /**
     * Largest spread in seconds between the per lap changes for the trend to
     * count as steady.
     */
    private static final double STEADY_SPREAD = 0.5;

    public enum Status {
        /**
         * Not enough or not steady data.
         */
        NONE,
        /**
         * Closing in, will be in striking distance on {@link Prediction#catchLap}.
         */
        CLOSING,
        /**
         * Already within the striking distance.
         */
        IN_RANGE,
        /**
         * Closing in, but not before the end of the race.
         */
        NO_CATCH,
        /**
         * The car ahead is pulling away.
         */
        LOSING
    }

    public static class Prediction {

        public final Status status;
        /**
         * Seconds gained on the car ahead per lap. Negative if losing time.
         */
        public final double closingRate;
        /**
         * Lap on which the car gets within striking distance. 0 if unknown.
         */
        public final int catchLap;
        public final int aheadId;
        public final int gapMs;

        Prediction(Status status, double closingRate, int catchLap, int aheadId, int gapMs) {
            this.status = status;
            this.closingRate = closingRate;
            this.catchLap = catchLap;
            this.aheadId = aheadId;
            this.gapMs = gapMs;
        }
    }

    private static class GapSample {

        final int lap;
        final int aheadId;
        final int gapMs;

        GapSample(int lap, int aheadId, int gapMs) {
            this.lap = lap;
            this.aheadId = aheadId;
            this.gapMs = gapMs;
        }
    }

    private final Map<Integer, LinkedList<Integer>> cleanLaps = new HashMap<>();
    private final Map<Integer, LinkedList<GapSample>> gaps = new HashMap<>();

    public void reset() {
        cleanLaps.clear();
        gaps.clear();
    }

    /**
     * Records a completed lap.
     *
     * @param carId the car.
     * @param lap the number of the lap that was completed.
     * @param lapTimeMs the lap time.
     * @param clean false for in laps, out laps, invalid laps and the first lap.
     * @param aheadId the car directly ahead in race order, 0 if none.
     * @param gapMs the gap to the car ahead in ms, negative or
     * Integer.MAX_VALUE if unknown.
     */
    public void lapCompleted(int carId, int lap, int lapTimeMs, boolean clean,
            int aheadId, int gapMs) {
        LinkedList<Integer> times = cleanLaps.computeIfAbsent(carId, k -> new LinkedList<>());
        LinkedList<GapSample> samples = gaps.computeIfAbsent(carId, k -> new LinkedList<>());
        if (!clean) {
            samples.clear();
            return;
        }
        if (lapTimeMs > 0 && lapTimeMs < Integer.MAX_VALUE) {
            times.add(lapTimeMs);
            while (times.size() > PACE_LAPS) {
                times.removeFirst();
            }
        }
        if (aheadId > 0 && gapMs >= 0 && gapMs != Integer.MAX_VALUE) {
            // a gap sample must follow the previous one directly.
            if (!samples.isEmpty()
                    && (samples.getLast().aheadId != aheadId || samples.getLast().lap != lap - 1)) {
                samples.clear();
            }
            samples.add(new GapSample(lap, aheadId, gapMs));
            while (samples.size() > MAX_SAMPLES) {
                samples.removeFirst();
            }
        } else {
            samples.clear();
        }
    }

    /**
     * Average of the last clean laps in ms, or 0 if there is none.
     */
    public int pace(int carId) {
        LinkedList<Integer> times = cleanLaps.get(carId);
        if (times == null || times.isEmpty()) {
            return 0;
        }
        long sum = 0;
        for (int t : times) {
            sum += t;
        }
        return (int) (sum / times.size());
    }

    /**
     * Predicts when a car catches the car ahead.
     *
     * @param carId the attacking car.
     * @param lapsRemaining laps left in the race, negative if unknown.
     * @param strikingMs the distance in ms that counts as within striking
     * distance.
     */
    public Prediction predict(int carId, double lapsRemaining, int strikingMs) {
        LinkedList<GapSample> samples = gaps.get(carId);
        if (samples == null || samples.isEmpty()) {
            return new Prediction(Status.NONE, 0, 0, 0, 0);
        }
        GapSample last = samples.getLast();
        if (last.gapMs <= strikingMs) {
            return new Prediction(Status.IN_RANGE, 0, last.lap, last.aheadId, last.gapMs);
        }
        if (samples.size() < MIN_SAMPLES) {
            return new Prediction(Status.NONE, 0, 0, last.aheadId, last.gapMs);
        }
        List<Double> deltas = new ArrayList<>();
        GapSample prev = null;
        for (GapSample s : samples) {
            if (prev != null) {
                deltas.add((prev.gapMs - s.gapMs) / 1000.0);
            }
            prev = s;
        }
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE, sum = 0;
        for (double d : deltas) {
            min = Math.min(min, d);
            max = Math.max(max, d);
            sum += d;
        }
        double rate = sum / deltas.size();
        if (max - min > STEADY_SPREAD) {
            return new Prediction(Status.NONE, 0, 0, last.aheadId, last.gapMs);
        }
        if (rate < -FLAT_RATE) {
            return new Prediction(Status.LOSING, rate, 0, last.aheadId, last.gapMs);
        }
        if (rate <= FLAT_RATE) {
            return new Prediction(Status.NONE, rate, 0, last.aheadId, last.gapMs);
        }
        double needed = (last.gapMs - strikingMs) / 1000.0 / rate;
        if (lapsRemaining >= 0 && needed > lapsRemaining) {
            return new Prediction(Status.NO_CATCH, rate, 0, last.aheadId, last.gapMs);
        }
        return new Prediction(Status.CLOSING, rate, last.lap + (int) Math.ceil(needed),
                last.aheadId, last.gapMs);
    }
}
