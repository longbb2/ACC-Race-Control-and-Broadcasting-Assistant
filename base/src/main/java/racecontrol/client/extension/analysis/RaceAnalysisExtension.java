/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.analysis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import racecontrol.client.ClientExtension;
import racecontrol.client.events.ConnectionClosedEvent;
import racecontrol.client.events.RealtimeUpdateEvent;
import racecontrol.client.events.SessionChangedEvent;
import racecontrol.client.extension.analysis.OvertakeFeed.CarState;
import racecontrol.client.extension.analysis.OvertakeFeed.Overtake;
import racecontrol.client.extension.analysis.RaceAnalysis.Prediction;
import racecontrol.client.extension.laptimes.LapCompletedEvent;
import racecontrol.client.model.Car;
import racecontrol.client.protocol.LapInfo;
import racecontrol.client.protocol.enums.LapType;
import static racecontrol.client.protocol.enums.SessionType.RACE;
import racecontrol.eventbus.Event;
import racecontrol.persistance.PersistantConfig;
import static racecontrol.persistance.PersistantConfigKeys.ANALYSIS_SHOW_COLUMNS;
import static racecontrol.persistance.PersistantConfigKeys.ANALYSIS_STRIKING_DISTANCE;

/**
 * Feeds the race analysis (pace, gap trend, catch prediction) and the
 * overtake feed from the live session.
 *
 * @author Leonard
 */
public class RaceAnalysisExtension
        extends ClientExtension {

    /**
     * A line in the overtake feed.
     */
    public static class FeedEntry {

        public final int lap;
        public final int passerNumber;
        public final String passerName;
        public final int passedNumber;
        public final String passedName;
        public final int position;

        FeedEntry(int lap, Car passer, Car passed, int position) {
            this.lap = lap;
            this.passerNumber = passer.carNumber;
            this.passerName = passer.getDriver().fullName().trim();
            this.passedNumber = passed.carNumber;
            this.passedName = passed.getDriver().fullName().trim();
            this.position = position;
        }
    }

    private static final int MAX_FEED = 300;
    private static RaceAnalysisExtension instance;

    private final RaceAnalysis analysis = new RaceAnalysis();
    private final OvertakeFeed overtakeFeed = new OvertakeFeed();
    private final LinkedList<FeedEntry> feed = new LinkedList<>();
    private volatile double lapsRemaining = -1;

    public static RaceAnalysisExtension getInstance() {
        if (instance == null) {
            instance = new RaceAnalysisExtension();
        }
        return instance;
    }

    private RaceAnalysisExtension() {
    }

    @Override
    public void onEvent(Event e) {
        if (e instanceof LapCompletedEvent) {
            onLap((LapCompletedEvent) e);
        } else if (e instanceof RealtimeUpdateEvent) {
            onUpdate();
        } else if (e instanceof SessionChangedEvent || e instanceof ConnectionClosedEvent) {
            synchronized (this) {
                analysis.reset();
                overtakeFeed.reset();
                feed.clear();
                lapsRemaining = -1;
            }
        }
    }

    private synchronized void onLap(LapCompletedEvent e) {
        Car car = e.getCar();
        LapInfo lap = e.getLap();
        boolean clean = lap != null
                && lap.getType() == LapType.REGULAR
                && !lap.isInvalid()
                && car.lapCount > 1;
        analysis.lapCompleted(car.id, car.lapCount, e.getLapTime(), clean,
                car.carPositionAhead, car.gapPositionAhead);
    }

    private synchronized void onUpdate() {
        var model = getWritableModel();
        if (model.session.raw.getSessionType() != RACE) {
            return;
        }
        List<Car> cars = new ArrayList<>();
        List<CarState> states = new ArrayList<>();
        for (Car c : model.getCars()) {
            if (c.connected) {
                cars.add(c);
                states.add(new CarState(c.id, c.realtimePosition, c.isInPit(), c.lapCount));
            }
        }
        for (Overtake o : overtakeFeed.update(states)) {
            Car passer = find(cars, o.passerId);
            Car passed = find(cars, o.passedId);
            if (passer != null && passed != null) {
                feed.addFirst(new FeedEntry(o.lap, passer, passed, o.position));
                while (feed.size() > MAX_FEED) {
                    feed.removeLast();
                }
            }
        }
        // laps remaining from the time left and the leader's pace.
        int left = model.session.raw.getSessionEndTime();
        Car leader = cars.stream().min((a, b) -> Integer.compare(a.realtimePosition, b.realtimePosition)).orElse(null);
        int leaderPace = leader == null ? 0 : analysis.pace(leader.id);
        lapsRemaining = (left > 0 && leaderPace > 0) ? left / (double) leaderPace + 1 : -1;
    }

    private static Car find(List<Car> cars, int id) {
        for (Car c : cars) {
            if (c.id == id) {
                return c;
            }
        }
        return null;
    }

    /**
     * Average of the last clean laps in ms, 0 if unknown.
     */
    public synchronized int pace(Car car) {
        return analysis.pace(car.id);
    }

    public synchronized Prediction prediction(Car car) {
        return analysis.predict(car.id, lapsRemaining, strikingDistanceMs());
    }

    public synchronized List<FeedEntry> getFeed() {
        return Collections.unmodifiableList(new ArrayList<>(feed));
    }

    /**
     * Fastest current pace of all cars in ms, 0 if unknown.
     */
    public synchronized int bestPace(List<Car> cars) {
        int best = 0;
        for (Car c : cars) {
            int p = analysis.pace(c.id);
            if (p > 0 && (best == 0 || p < best)) {
                best = p;
            }
        }
        return best;
    }

    public int strikingDistanceMs() {
        try {
            double s = Double.parseDouble(PersistantConfig.get(ANALYSIS_STRIKING_DISTANCE).trim().replace(',', '.'));
            return (int) Math.max(100, Math.min(10000, Math.round(s * 1000)));
        } catch (NumberFormatException ex) {
            return 1000;
        }
    }

    public void setStrikingDistance(String seconds) {
        PersistantConfig.put(ANALYSIS_STRIKING_DISTANCE, seconds);
    }

    public boolean showColumns() {
        return PersistantConfig.get(ANALYSIS_SHOW_COLUMNS);
    }

}
