/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.analysis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Detects on track overtakes from changes in the race order. Position changes
 * caused by pit stops are ignored and a new order has to be seen twice in a
 * row before it counts, to filter out flickering positions.
 *
 * @author Leonard
 */
public class OvertakeFeed {

    public static class CarState {

        public final int id;
        public final int position;
        public final boolean inPit;
        public final int lapCount;

        public CarState(int id, int position, boolean inPit, int lapCount) {
            this.id = id;
            this.position = position;
            this.inPit = inPit;
            this.lapCount = lapCount;
        }
    }

    public static class Overtake {

        public final int passerId;
        public final int passedId;
        /**
         * New overall position of the passing car.
         */
        public final int position;
        /**
         * Lap the overtake happened on.
         */
        public final int lap;

        Overtake(int passerId, int passedId, int position, int lap) {
            this.passerId = passerId;
            this.passedId = passedId;
            this.position = position;
            this.lap = lap;
        }
    }

    private Map<Integer, CarState> confirmed = new HashMap<>();
    private Map<Integer, CarState> pending = null;

    public void reset() {
        confirmed = new HashMap<>();
        pending = null;
    }

    /**
     * Feeds the current race order and returns overtakes that were just
     * confirmed.
     */
    public List<Overtake> update(List<CarState> cars) {
        Map<Integer, CarState> now = new HashMap<>();
        for (CarState c : cars) {
            if (c.position > 0) {
                now.put(c.id, c);
            }
        }
        List<Overtake> result = new ArrayList<>();
        if (confirmed.isEmpty()) {
            confirmed = now;
            return result;
        }
        if (samePositions(now, confirmed)) {
            confirmed = now;
            pending = null;
            return result;
        }
        if (pending == null || !samePositions(now, pending)) {
            pending = now;
            return result;
        }
        // seen twice: the new order is real.
        for (CarState passer : now.values()) {
            CarState before = confirmed.get(passer.id);
            if (before == null || passer.position >= before.position) {
                continue;
            }
            for (CarState other : now.values()) {
                CarState otherBefore = confirmed.get(other.id);
                if (otherBefore == null || other.id == passer.id) {
                    continue;
                }
                boolean wasAhead = otherBefore.position < before.position;
                boolean nowBehind = other.position > passer.position;
                if (wasAhead && nowBehind
                        && !before.inPit && !passer.inPit
                        && !otherBefore.inPit && !other.inPit) {
                    result.add(new Overtake(passer.id, other.id, passer.position,
                            passer.lapCount + 1));
                }
            }
        }
        confirmed = now;
        pending = null;
        return result;
    }

    private static boolean samePositions(Map<Integer, CarState> a, Map<Integer, CarState> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (CarState c : a.values()) {
            CarState o = b.get(c.id);
            if (o == null || o.position != c.position) {
                return false;
            }
        }
        return true;
    }
}
