/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.livetiming.timing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import racecontrol.client.model.Car;
import static racecontrol.persistance.PersistantConfigKeys.LIVE_TIMING_TRACK_ORDER;
import racecontrol.persistance.PersistantConfig;

/**
 * Order of the cars in the race table. Either the net race order (race
 * position) or the physical order of the cars on track.
 *
 * @author Leonard
 */
public class TrackOrder {

    private static Boolean trackOrder = null;

    private TrackOrder() {
    }

    /**
     * True if the race table lists cars in their physical on track order.
     */
    public static boolean isTrackOrder() {
        if (trackOrder == null) {
            trackOrder = PersistantConfig.get(LIVE_TIMING_TRACK_ORDER);
        }
        return trackOrder;
    }

    public static void setTrackOrder(boolean state) {
        trackOrder = state;
        PersistantConfig.put(LIVE_TIMING_TRACK_ORDER, state);
    }

    /**
     * Sorts cars by their physical position on the circuit. The first car is
     * the front of the pack: the car with the biggest empty stretch of track
     * in front of it. Every following car is the one directly behind the car
     * above it. A lapped car that is physically ahead of the leader is listed
     * above the leader.
     *
     * @param cars the cars to sort.
     * @return a new list in physical order, front first.
     */
    public static List<Car> sortByTrackPosition(List<Car> cars) {
        int n = cars.size();
        if (n < 2) {
            return new ArrayList<>(cars);
        }
        // furthest along the lap first.
        List<Car> sorted = new ArrayList<>(cars);
        sorted.sort(Comparator.<Car>comparingDouble(c -> -c.splinePosition)
                .thenComparingInt(c -> c.realtimePosition));

        // empty stretch of track in front of every car.
        int start = 0;
        double biggest = -1;
        for (int i = 0; i < n; i++) {
            double ahead = (i == 0)
                    ? sorted.get(n - 1).splinePosition + 1 - sorted.get(0).splinePosition
                    : sorted.get(i - 1).splinePosition - sorted.get(i).splinePosition;
            boolean better = ahead > biggest + 1e-9
                    || (Math.abs(ahead - biggest) <= 1e-9
                    && sorted.get(i).realtimePosition < sorted.get(start).realtimePosition);
            if (better) {
                biggest = ahead;
                start = i;
            }
        }
        List<Car> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            result.add(sorted.get((start + i) % n));
        }
        return result;
    }

    /**
     * Number of laps a car is behind the race leader. 0 for cars on the lead
     * lap.
     */
    public static int lapsDown(Car car, Car leader) {
        if (leader == null) {
            return 0;
        }
        return Math.max(0, leader.lapCount - car.lapCount);
    }

    /**
     * The car in first place by race position, or null if there are no cars.
     */
    public static Car findLeader(List<Car> cars) {
        Car leader = null;
        for (Car c : cars) {
            if (leader == null || c.realtimePosition < leader.realtimePosition) {
                leader = c;
            }
        }
        return leader;
    }
}
