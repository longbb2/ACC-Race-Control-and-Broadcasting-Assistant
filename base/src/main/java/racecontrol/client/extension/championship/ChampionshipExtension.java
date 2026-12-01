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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import racecontrol.client.ClientExtension;
import racecontrol.client.events.RealtimeUpdateEvent;
import racecontrol.client.events.SessionChangedEvent;
import racecontrol.client.extension.championship.ChampionshipData.ClassStandings;
import racecontrol.client.extension.championship.ChampionshipData.PointsSystem;
import racecontrol.client.extension.championship.ChampionshipProjection.LiveCar;
import racecontrol.client.extension.championship.ChampionshipProjection.Options;
import racecontrol.client.extension.championship.ChampionshipProjection.Result;
import racecontrol.client.model.Car;
import racecontrol.client.model.Model;
import static racecontrol.client.protocol.enums.SessionType.RACE;
import racecontrol.eventbus.Event;
import racecontrol.eventbus.EventBus;
import racecontrol.persistance.PersistantConfig;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_BONUS_FASTEST_LAP;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_BONUS_MOST_OVERTAKES;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_BONUS_POLE;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_CLASS_FILES;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_POINTS_FILE;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_POLE_OVERRIDES;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_SHOW_COLUMNS;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_SHOW_PAGE;

/**
 * Keeps the championship data and calculates the projected standings with
 * every realtime update.
 *
 * @author Leonard
 */
public class ChampionshipExtension
        extends ClientExtension {

    private static final Logger LOG = Logger.getLogger(ChampionshipExtension.class.getName());

    /**
     * Number of class slots available in the settings.
     */
    public static final int CLASS_SLOTS = 4;

    private static ChampionshipExtension instance;

    /**
     * A class slot: display name and standings file.
     */
    public static class ClassSlot {

        public String name = "";
        public String path = "";
        public ClassStandings standings;
        public String error = "";
    }

    private PointsSystem pointsSystem = null;
    private String pointsError = "";
    private final List<ClassSlot> slots = new ArrayList<>();
    private volatile Result result = Result.empty();

    public static ChampionshipExtension getInstance() {
        if (instance == null) {
            instance = new ChampionshipExtension();
        }
        return instance;
    }

    private ChampionshipExtension() {
        for (int i = 0; i < CLASS_SLOTS; i++) {
            slots.add(new ClassSlot());
        }
        loadFromConfig();
    }

    // ------------------------------------------------------------ events
    @Override
    public void onEvent(Event e) {
        if (e instanceof RealtimeUpdateEvent) {
            recalculate();
        } else if (e instanceof SessionChangedEvent) {
            recalculate();
        }
    }

    /**
     * Recalculates the projection from the current model.
     */
    public synchronized void recalculate() {
        if (!hasData()) {
            result = Result.empty();
            return;
        }
        try {
            Model model = getWritableModel();
            List<LiveCar> cars = new ArrayList<>();
            for (Car car : new ArrayList<>(model.getCars())) {
                if (!car.connected) {
                    continue;
                }
                cars.add(new LiveCar(car.carNumber,
                        car.realtimePosition,
                        car.raceStartPosition,
                        car.isSessionBestLaptime));
            }
            Options options = new Options();
            options.isRace = model.currentSessionId.getType() == RACE;
            options.fastestLapBonus = PersistantConfig.get(CHAMPIONSHIP_BONUS_FASTEST_LAP);
            options.poleBonus = PersistantConfig.get(CHAMPIONSHIP_BONUS_POLE);
            options.mostOvertakesBonus = PersistantConfig.get(CHAMPIONSHIP_BONUS_MOST_OVERTAKES);
            options.poleOverrides = getPoleOverrides();
            result = ChampionshipProjection.compute(pointsSystem, getLoadedClasses(), cars, options);
        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "Error calculating championship projection", ex);
        }
    }

    // --------------------------------------------------------- accessors
    public Result getResult() {
        return result;
    }

    public synchronized boolean hasData() {
        return pointsSystem != null && !getLoadedClasses().isEmpty();
    }

    public synchronized PointsSystem getPointsSystem() {
        return pointsSystem;
    }

    public synchronized String getPointsError() {
        return pointsError;
    }

    public synchronized List<ClassSlot> getSlots() {
        return Collections.unmodifiableList(slots);
    }

    public synchronized List<ClassStandings> getLoadedClasses() {
        return slots.stream()
                .filter(s -> s.standings != null)
                .map(s -> s.standings)
                .collect(Collectors.toList());
    }

    /**
     * True if the projection columns should be shown in the live timing.
     */
    public boolean showColumns() {
        return PersistantConfig.get(CHAMPIONSHIP_SHOW_COLUMNS) && hasData();
    }

    public boolean showPage() {
        return PersistantConfig.get(CHAMPIONSHIP_SHOW_PAGE);
    }

    public Set<Integer> getPoleOverrides() {
        Set<Integer> set = new HashSet<>();
        for (String s : PersistantConfig.get(CHAMPIONSHIP_POLE_OVERRIDES).split("[,;\\s]+")) {
            Integer v = ChampionshipData.parseInt(s);
            if (v != null) {
                set.add(v);
            }
        }
        return set;
    }

    // ---------------------------------------------------------- mutation
    /**
     * Loads the points file.
     *
     * @return error message or empty string.
     */
    public String setPointsFile(String path) {
        synchronized (this) {
            PersistantConfig.put(CHAMPIONSHIP_POINTS_FILE, path == null ? "" : path);
            loadPoints();
        }
        changed();
        return pointsError;
    }

    /**
     * Sets the file and name of a class slot and loads it.
     *
     * @return error message or empty string.
     */
    public String setClassFile(int slot, String name, String path) {
        ClassSlot s;
        synchronized (this) {
            s = slots.get(slot);
            s.path = path == null ? "" : path;
            s.name = name == null ? "" : name.trim();
            if (s.name.isEmpty() && !s.path.isEmpty()) {
                s.name = ChampionshipData.classNameFromFile(new File(s.path));
            }
            loadSlot(s);
            saveSlots();
        }
        changed();
        return s.error;
    }

    public void clearClass(int slot) {
        synchronized (this) {
            ClassSlot s = slots.get(slot);
            s.path = "";
            s.standings = null;
            s.error = "";
            saveSlots();
        }
        changed();
    }

    /**
     * Renames the class in a slot without reloading the file from disk
     * unless it was never loaded.
     */
    public void renameClass(int slot, String name) {
        synchronized (this) {
            ClassSlot s = slots.get(slot);
            String newName = name == null ? "" : name.trim();
            if (newName.equals(s.name)) {
                return;
            }
            s.name = newName;
            loadSlot(s);
            saveSlots();
        }
        changed();
    }

    /**
     * Reads all files from disk again, e.g. after updating the standings
     * between races.
     */
    public void reloadAll() {
        synchronized (this) {
            loadPoints();
            slots.forEach(this::loadSlot);
        }
        changed();
    }

    public void setPoleOverrides(String text) {
        PersistantConfig.put(CHAMPIONSHIP_POLE_OVERRIDES, text == null ? "" : text.trim());
        changed();
    }

    /**
     * Recalculates and notifies listeners.
     */
    public void changed() {
        recalculate();
        EventBus.publish(new ChampionshipChangedEvent());
    }

    // ----------------------------------------------------------- loading
    private void loadFromConfig() {
        loadPoints();
        String encoded = PersistantConfig.get(CHAMPIONSHIP_CLASS_FILES);
        String[] lines = encoded.split("\n");
        for (int i = 0; i < lines.length && i < CLASS_SLOTS; i++) {
            String[] parts = lines[i].split("\t", -1);
            if (parts.length >= 2) {
                slots.get(i).name = parts[0];
                slots.get(i).path = parts[1];
                loadSlot(slots.get(i));
            }
        }
        recalculate();
    }

    private void saveSlots() {
        StringBuilder sb = new StringBuilder();
        for (ClassSlot s : slots) {
            sb.append(s.name.replace('\t', ' ').replace('\n', ' '))
                    .append('\t')
                    .append(s.path.replace('\t', ' ').replace('\n', ' '))
                    .append('\n');
        }
        PersistantConfig.put(CHAMPIONSHIP_CLASS_FILES, sb.toString());
    }

    private void loadPoints() {
        String path = PersistantConfig.get(CHAMPIONSHIP_POINTS_FILE);
        pointsSystem = null;
        pointsError = "";
        if (path.isEmpty()) {
            return;
        }
        try {
            pointsSystem = ChampionshipData.loadPointsSystem(new File(path));
            LOG.info("Loaded championship points from " + path);
        } catch (IOException | RuntimeException ex) {
            pointsError = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            LOG.log(Level.WARNING, "Could not load points file " + path, ex);
        }
    }

    private void loadSlot(ClassSlot s) {
        s.standings = null;
        s.error = "";
        if (s.path.isEmpty()) {
            return;
        }
        if (s.name.isEmpty()) {
            s.name = ChampionshipData.classNameFromFile(new File(s.path));
        }
        try {
            s.standings = ChampionshipData.loadStandings(new File(s.path), s.name);
            LOG.info("Loaded " + s.standings.drivers.size() + " drivers for class "
                    + s.name + " from " + s.path);
        } catch (IOException | RuntimeException ex) {
            s.error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            LOG.log(Level.WARNING, "Could not load standings file " + s.path, ex);
        }
    }
}
