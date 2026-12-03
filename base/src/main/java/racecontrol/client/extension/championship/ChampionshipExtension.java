/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.championship;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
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
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_SEASON_FILE;
import racecontrol.client.extension.championship.ChampionshipProjection.DriverProjection;
import racecontrol.client.extension.championship.SeasonWorkbook.ResultRow;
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
    /**
     * Points system of the old points file, used to convert old files.
     */
    private PointsSystem legacyPoints = null;
    private SeasonWorkbook season = null;
    private List<ClassStandings> seasonClasses = new ArrayList<>();
    private String seasonError = "";
    private boolean seasonDirty = false;
    /**
     * Round that was saved during the current session. Its results are left
     * out of the standings the projection starts from, so the projection does
     * not count them twice.
     */
    private int liveRound = 0;
    private List<List<String>> lastSummary = new ArrayList<>();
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
            synchronized (this) {
                if (liveRound != 0) {
                    liveRound = 0;
                    rebuildSeason();
                }
            }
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
        if (season != null) {
            return seasonClasses;
        }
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
            loadSeason();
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
        loadSeason();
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
        legacyPoints = null;
        pointsError = "";
        if (path.isEmpty()) {
            return;
        }
        try {
            pointsSystem = ChampionshipData.loadPointsSystem(new File(path));
            legacyPoints = pointsSystem;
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

    // ------------------------------------------------------ season file
    /**
     * True if the data comes from a season file.
     */
    public synchronized boolean hasSeason() {
        return season != null;
    }

    public synchronized SeasonWorkbook getSeason() {
        return season;
    }

    public String getSeasonPath() {
        return PersistantConfig.get(CHAMPIONSHIP_SEASON_FILE);
    }

    public synchronized String getSeasonError() {
        return seasonError;
    }

    public synchronized boolean isSeasonDirty() {
        return seasonDirty;
    }

    public synchronized List<List<String>> getLastSummary() {
        return lastSummary;
    }

    /**
     * Round number the next saved race gets.
     */
    public synchronized int suggestedRound() {
        if (season == null) {
            return 1;
        }
        return liveRound != 0 ? liveRound : season.lastRound() + 1;
    }

    /**
     * Talking points for the race that is running: what drivers need to
     * finish, clinch alerts and season form. Empty outside a race.
     */
    public synchronized List<ChampionshipContext.Statement> getContext() {
        if (season == null || result.classes.isEmpty()
                || getWritableModel().currentSessionId.getType() != RACE) {
            return new ArrayList<>();
        }
        int thisRound = suggestedRound();
        List<ResultRow> baseline = new ArrayList<>();
        for (ResultRow r : season.results) {
            if (r.round != thisRound) {
                baseline.add(r);
            }
        }
        int roundsAfter = season.totalRounds > 0
                ? Math.max(0, season.totalRounds - thisRound) : -1;
        return ChampionshipContext.compute(result, pointsSystem, baseline, roundsAfter);
    }

    /**
     * Notes kept for a car number, empty if there are none.
     */
    public synchronized String getNotes(int carNumber) {
        if (season == null) {
            return "";
        }
        SeasonWorkbook.Entry e = season.find(carNumber);
        return e == null ? "" : e.notes;
    }

    /**
     * Name of the driver for a car number from the championship data, empty
     * if unknown.
     */
    public synchronized String getDriverName(int carNumber) {
        for (ClassStandings c : getLoadedClasses()) {
            for (ChampionshipData.Driver d : c.drivers) {
                if (d.carNumber == carNumber) {
                    return d.name;
                }
            }
        }
        return "";
    }

    /**
     * Loads a season file and uses it as the source for the championship.
     *
     * @return error message or empty string.
     */
    public String setSeasonFile(String path) {
        synchronized (this) {
            PersistantConfig.put(CHAMPIONSHIP_SEASON_FILE, path == null ? "" : path);
            liveRound = 0;
            loadSeason();
        }
        changed();
        return seasonError;
    }

    /**
     * Stops using the season file and goes back to the separate files.
     */
    public void clearSeasonFile() {
        setSeasonFile("");
    }

    private void loadSeason() {
        season = null;
        seasonClasses = new ArrayList<>();
        seasonError = "";
        seasonDirty = false;
        String path = PersistantConfig.get(CHAMPIONSHIP_SEASON_FILE);
        if (path.isEmpty()) {
            pointsSystem = legacyPoints;
            return;
        }
        try {
            season = SeasonWorkbook.load(new File(path));
            LOG.info("Loaded season file " + path);
            if (!season.strikingDistance.isEmpty()) {
                racecontrol.client.extension.analysis.RaceAnalysisExtension.getInstance()
                        .setStrikingDistance(season.strikingDistance);
            }
            rebuildSeason();
            int last = 0;
            lastSummary = new ArrayList<>();
            for (var e : season.summaries.entrySet()) {
                Integer n = e.getKey().replaceAll("(?i)[^0-9]", "").isEmpty() ? null
                        : Integer.valueOf(e.getKey().replaceAll("(?i)[^0-9]", ""));
                if (n != null && n > last) {
                    last = n;
                    lastSummary = e.getValue();
                }
            }
        } catch (IOException | RuntimeException ex) {
            seasonError = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            LOG.log(Level.WARNING, "Could not load season file " + path, ex);
            pointsSystem = legacyPoints;
        }
    }

    /**
     * Recalculates the standings and points from the season workbook.
     */
    private void rebuildSeason() {
        if (season == null) {
            return;
        }
        pointsSystem = season.pointsSystem();
        if (liveRound != 0) {
            SeasonWorkbook copy = new SeasonWorkbook();
            copy.drivers.addAll(season.drivers);
            copy.positionPoints.putAll(season.positionPoints);
            copy.fastestLapPoints = season.fastestLapPoints;
            copy.polePoints = season.polePoints;
            copy.mostOvertakesPoints = season.mostOvertakesPoints;
            for (ResultRow r : season.results) {
                if (r.round != liveRound) {
                    copy.results.add(r);
                }
            }
            seasonClasses = copy.toStandings();
        } else {
            seasonClasses = season.toStandings();
        }
    }

    /**
     * Writes an empty season file to start a new season.
     *
     * @return error message or empty string.
     */
    public String createTemplate(File file) {
        try {
            SeasonWorkbook.template().save(file);
        } catch (IOException | RuntimeException ex) {
            return "Could not write " + file.getName() + ": " + messageOf(ex);
        }
        return setSeasonFile(file.getAbsolutePath());
    }

    /**
     * Converts the separate points and standings files that are loaded now
     * into a season file and switches to it.
     *
     * @return error message or empty string.
     */
    public String convertToSeason(File file) {
        SeasonWorkbook wb;
        synchronized (this) {
            List<ClassStandings> classes = slots.stream()
                    .filter(s -> s.standings != null)
                    .map(s -> s.standings)
                    .collect(Collectors.toList());
            if (legacyPoints == null || classes.isEmpty()) {
                return "Load a points file and at least one class standings file first.";
            }
            wb = SeasonWorkbook.fromLegacy(legacyPoints, classes);
        }
        try {
            wb.save(file);
        } catch (IOException | RuntimeException ex) {
            return "Could not write " + file.getName() + ": " + messageOf(ex);
        }
        return setSeasonFile(file.getAbsolutePath());
    }

    /**
     * Writes the season file.
     *
     * @return error message or empty string.
     */
    public String saveSeason() {
        synchronized (this) {
            if (season == null) {
                return "No season file is loaded.";
            }
            try {
                season.strikingDistance = String.valueOf(
                        racecontrol.client.extension.analysis.RaceAnalysisExtension.getInstance()
                                .strikingDistanceMs() / 1000.0);
                season.save(new File(PersistantConfig.get(CHAMPIONSHIP_SEASON_FILE)));
                seasonDirty = false;
                return "";
            } catch (IOException | RuntimeException ex) {
                seasonDirty = true;
                return "Could not save the season file (is it open in Excel?): " + messageOf(ex);
            }
        }
    }

    /**
     * Sets the notes of a driver and saves the season file.
     *
     * @return error message or empty string.
     */
    public String setNotes(int carNumber, String notes) {
        String error;
        synchronized (this) {
            if (season == null) {
                return "No season file is loaded.";
            }
            SeasonWorkbook.Entry e = season.find(carNumber);
            if (e == null) {
                return "Car #" + carNumber + " is not in the season file.";
            }
            e.notes = notes == null ? "" : notes.trim();
            seasonDirty = true;
            rebuildSeason();
            error = saveSeason();
        }
        changed();
        return error;
    }

    private static String messageOf(Exception ex) {
        return ex.getMessage() == null ? ex.toString() : ex.getMessage();
    }

    /**
     * Adds the race that is in the session now to the season file as a round,
     * with a summary, and saves the file. A round that exists is replaced.
     *
     * @return error message or empty string.
     */
    public String saveRace(int round) {
        String error = saveRaceInternal(round);
        changed();
        return error;
    }

    private String saveRaceInternal(int round) {
        synchronized (this) {
            if (season == null) {
                return "No season file is loaded.";
            }
            if (round < 1) {
                return "The round number must be 1 or higher.";
            }
            Model model = getWritableModel();
            if (model.currentSessionId.getType() != RACE) {
                return "The session is not a race.";
            }
            if (result.classes.isEmpty()) {
                return "There are no results to save yet.";
            }
            String track = model.trackInfo.getTrackName();
            Map<Integer, Car> carsByNumber = new HashMap<>();
            for (Car c : model.getCars()) {
                if (c.connected) {
                    carsByNumber.put(c.carNumber, c);
                }
            }
            // standings before this race: without the round that is replaced.
            SeasonWorkbook before = new SeasonWorkbook();
            before.drivers.addAll(season.drivers);
            before.positionPoints.putAll(season.positionPoints);
            for (ResultRow r : season.results) {
                if (r.round != round) {
                    before.results.add(r);
                }
            }
            List<ClassStandings> standingsBefore = before.toStandings();

            List<ResultRow> rows = new ArrayList<>();
            for (var cls : result.classes) {
                for (DriverProjection p : cls.standings) {
                    ResultRow r = new ResultRow();
                    r.round = round;
                    r.track = track;
                    r.carNumber = p.driver.carNumber;
                    r.className = cls.name;
                    if (p.inSession) {
                        Car car = carsByNumber.get(p.driver.carNumber);
                        r.classPosition = p.classPosition;
                        r.points = p.racePoints;
                        r.bonusPoints = p.bonusPoints;
                        r.bonuses = p.bonusLabel();
                        r.status = car != null && car.isCheckeredFlag ? "Finished" : "DNF";
                    } else {
                        r.status = "DNS";
                    }
                    rows.add(r);
                }
            }
            season.setRound(round, rows, null);
            List<List<String>> summary = buildSummary(round, track, rows, standingsBefore,
                    carsByNumber);
            season.summaries.put(SeasonWorkbook.summaryName(round), summary);
            lastSummary = summary;
            liveRound = round;
            rebuildSeason();
            return saveSeason();
        }
    }

    private List<List<String>> buildSummary(int round, String track, List<ResultRow> rows,
            List<ClassStandings> before, Map<Integer, Car> cars) {
        List<List<String>> s = new ArrayList<>();
        s.add(row("Round " + round + " summary"));
        s.add(row("Track", track));
        s.add(row("Date", LocalDate.now().toString()));
        s.add(row());
        for (String cls : season.classNames()) {
            s.add(row(cls + " race result"));
            s.add(row("Pos", "Car no", "Driver", "Points", "Bonuses", "Status"));
            List<ResultRow> ordered = new ArrayList<>(rows);
            ordered.sort((a, b) -> Integer.compare(a.classPosition, b.classPosition));
            for (ResultRow r : ordered) {
                if (r.className.equals(cls) && r.classPosition > 0) {
                    s.add(row(String.valueOf(r.classPosition), String.valueOf(r.carNumber),
                            nameOf(r.carNumber), String.valueOf(r.score()), r.bonuses, r.status));
                }
            }
            s.add(row());
        }
        // bonuses and the biggest gainers.
        for (ResultRow r : rows) {
            if (r.bonuses.contains("FL")) {
                s.add(row("Fastest lap", "#" + r.carNumber + " " + nameOf(r.carNumber)));
            }
        }
        for (ResultRow r : rows) {
            if (r.bonuses.contains("OT")) {
                Car c = cars.get(r.carNumber);
                String gain = c != null && c.raceStartPosition > 0
                        ? " (P" + c.raceStartPosition + " to P" + c.realtimePosition + ")" : "";
                s.add(row("Most places gained", "#" + r.carNumber + " " + nameOf(r.carNumber) + gain));
            }
        }
        List<Car> gainers = new ArrayList<>();
        for (Car c : cars.values()) {
            if (c.raceStartPosition > 0 && c.raceStartPosition - c.realtimePosition > 0
                    && season.find(c.carNumber) != null) {
                gainers.add(c);
            }
        }
        gainers.sort((a, b) -> Integer.compare(b.raceStartPosition - b.realtimePosition,
                a.raceStartPosition - a.realtimePosition));
        for (int i = 0; i < Math.min(3, gainers.size()); i++) {
            Car c = gainers.get(i);
            s.add(row(i == 0 ? "Biggest gainers" : "",
                    "#" + c.carNumber + " " + nameOf(c.carNumber) + " +"
                    + (c.raceStartPosition - c.realtimePosition) + " (P" + c.raceStartPosition
                    + " to P" + c.realtimePosition + ")"));
        }
        s.add(row());
        // championship after the round.
        List<ClassStandings> after = season.toStandings();
        for (ClassStandings cls : after) {
            s.add(row(cls.name + " championship after round " + round));
            s.add(row("Pos", "Car no", "Driver", "Total", "Change"));
            ClassStandings old = null;
            for (ClassStandings b : before) {
                if (b.name.equals(cls.name)) {
                    old = b;
                }
            }
            int pos = 1;
            for (ChampionshipData.Driver d : cls.drivers) {
                int oldPos = 0;
                if (old != null) {
                    for (int i = 0; i < old.drivers.size(); i++) {
                        if (old.drivers.get(i).carNumber == d.carNumber) {
                            oldPos = i + 1;
                        }
                    }
                }
                int change = oldPos == 0 ? 0 : oldPos - pos;
                s.add(row(String.valueOf(pos), String.valueOf(d.carNumber), d.name,
                        String.valueOf(d.points),
                        change > 0 ? "+" + change : (change < 0 ? String.valueOf(change) : "")));
                pos++;
            }
            s.add(row());
        }
        return s;
    }

    private String nameOf(int carNumber) {
        SeasonWorkbook.Entry e = season.find(carNumber);
        return e == null ? "" : e.name;
    }

    private static List<String> row(String... cells) {
        List<String> l = new ArrayList<>();
        for (String c : cells) {
            l.add(c);
        }
        return l;
    }
}
