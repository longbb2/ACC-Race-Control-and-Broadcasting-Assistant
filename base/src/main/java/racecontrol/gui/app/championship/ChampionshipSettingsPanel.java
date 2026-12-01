/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.championship;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import processing.core.PApplet;
import static processing.core.PConstants.CENTER;
import static processing.core.PConstants.LEFT;
import racecontrol.client.extension.championship.ChampionshipData.PointsSystem;
import racecontrol.client.extension.championship.ChampionshipChangedEvent;
import racecontrol.client.extension.championship.ChampionshipExtension;
import racecontrol.eventbus.Event;
import racecontrol.eventbus.EventBus;
import racecontrol.eventbus.EventListener;
import racecontrol.gui.RaceControlApplet;
import racecontrol.client.extension.championship.ChampionshipExtension.ClassSlot;
import racecontrol.gui.LookAndFeel;
import static racecontrol.gui.LookAndFeel.COLOR_DARK_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_GREEN;
import static racecontrol.gui.LookAndFeel.COLOR_LIGHT_GRAY;
import static racecontrol.gui.LookAndFeel.COLOR_RED;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import static racecontrol.gui.LookAndFeel.TEXT_SIZE;
import racecontrol.gui.lpui.LPButton;
import racecontrol.gui.lpui.LPCheckBox;
import racecontrol.gui.lpui.LPContainer;
import racecontrol.gui.lpui.LPLabel;
import racecontrol.gui.lpui.LPTextField;
import racecontrol.persistance.PersistantConfig;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_BONUS_FASTEST_LAP;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_BONUS_MOST_OVERTAKES;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_BONUS_POLE;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_POLE_OVERRIDES;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_SHOW_COLUMNS;
import static racecontrol.persistance.PersistantConfigKeys.CHAMPIONSHIP_SHOW_PAGE;
import racecontrol.persistance.PersistantConfig.Key;

/**
 * Settings section for the championship: files, bonus points and display
 * options.
 *
 * @author Leonard
 */
public class ChampionshipSettingsPanel
        extends LPContainer
        implements EventListener {

    public static final float WIDTH = 420;
    private static final float ROW = LINE_HEIGHT * 1.1f;

    private final ChampionshipExtension ext = ChampionshipExtension.getInstance();

    private final LPLabel heading = new LPLabel("Championship:");

    private final LPLabel pointsLabel = new LPLabel("Points file");
    private final LPButton pointsLoadButton = new LPButton("Load");
    private final LPButton pointsClearButton = new LPButton("X");

    private final List<LPCheckBox> checkBoxes = new ArrayList<>();
    private final List<LPLabel> checkLabels = new ArrayList<>();

    private final LPLabel poleLabel = new LPLabel("Pole override #");
    private final LPTextField poleTextField = new LPTextField();
    private final LPButton poleApplyButton = new LPButton("Set");

    private final LPLabel classesLabel = new LPLabel("Class standings files");
    private final List<LPTextField> classNameFields = new ArrayList<>();
    private final List<LPButton> classLoadButtons = new ArrayList<>();
    private final List<LPButton> classClearButtons = new ArrayList<>();

    private final LPButton reloadButton = new LPButton("Reload all files");

    /**
     * Rows where the status text is drawn: y position to slot index (-1 for
     * the points file).
     */
    private float pointsRowY;
    private float classRowStartY;

    private static File lastDirectory = null;

    public ChampionshipSettingsPanel() {
        heading.setSize(WIDTH, LINE_HEIGHT);
        heading.setHAlign(CENTER);
        addComponent(heading);

        addComponent(pointsLabel);
        pointsLoadButton.setSize(70, LINE_HEIGHT);
        pointsLoadButton.setAction(this::loadPointsFile);
        addComponent(pointsLoadButton);
        pointsClearButton.setSize(LINE_HEIGHT, LINE_HEIGHT);
        pointsClearButton.setAction(() -> ext.setPointsFile(""));
        addComponent(pointsClearButton);

        addCheckBox("Bonus: fastest lap (overall)", CHAMPIONSHIP_BONUS_FASTEST_LAP);
        addCheckBox("Bonus: pole position (per class)", CHAMPIONSHIP_BONUS_POLE);
        addCheckBox("Bonus: most places gained (overall)", CHAMPIONSHIP_BONUS_MOST_OVERTAKES);

        addComponent(poleLabel);
        poleTextField.setSize(150, LINE_HEIGHT);
        poleTextField.setValue(PersistantConfig.get(CHAMPIONSHIP_POLE_OVERRIDES));
        addComponent(poleTextField);
        poleApplyButton.setSize(70, LINE_HEIGHT);
        poleApplyButton.setAction(() -> ext.setPoleOverrides(poleTextField.getValue()));
        addComponent(poleApplyButton);

        addComponent(classesLabel);
        var slots = ext.getSlots();
        for (int i = 0; i < ChampionshipExtension.CLASS_SLOTS; i++) {
            final int slot = i;
            LPTextField name = new LPTextField();
            name.setSize(110, LINE_HEIGHT);
            name.setValue(slots.get(i).name.isEmpty() ? defaultName(i) : slots.get(i).name);
            classNameFields.add(name);
            addComponent(name);

            LPButton load = new LPButton("Load");
            load.setSize(70, LINE_HEIGHT);
            load.setAction(() -> loadClassFile(slot));
            classLoadButtons.add(load);
            addComponent(load);

            LPButton clear = new LPButton("X");
            clear.setSize(LINE_HEIGHT, LINE_HEIGHT);
            clear.setAction(() -> ext.clearClass(slot));
            classClearButtons.add(clear);
            addComponent(clear);
        }

        reloadButton.setSize(WIDTH - 40, LINE_HEIGHT);
        reloadButton.setAction(this::reloadAll);
        addComponent(reloadButton);

        addCheckBox("Show projection columns in live timing", CHAMPIONSHIP_SHOW_COLUMNS);
        addCheckBox("Show championship standings page", CHAMPIONSHIP_SHOW_PAGE);

        setSize(WIDTH, preferredHeight());
        EventBus.register(this);
    }

    @Override
    public void onEvent(Event e) {
        if (e instanceof ChampionshipChangedEvent) {
            RaceControlApplet.runLater(this::invalidate);
        }
    }

    private static String defaultName(int slot) {
        String[] names = {"Pro", "Amateur", "Junior", ""};
        return slot < names.length ? names[slot] : "";
    }

    private void addCheckBox(String text, Key<Boolean> key) {
        LPLabel label = new LPLabel(text);
        LPCheckBox box = new LPCheckBox();
        box.setSelected(PersistantConfig.get(key));
        box.setChangeAction(state -> {
            PersistantConfig.put(key, state);
            ext.changed();
        });
        checkLabels.add(label);
        checkBoxes.add(box);
        addComponent(label);
        addComponent(box);
    }

    public static float preferredHeight() {
        return ROW * 16;
    }

    @Override
    public void onResize(float w, float h) {
        float y = 0;
        heading.setPosition(0, y);
        y += ROW;
        // points file
        pointsRowY = y;
        pointsLabel.setPosition(20, y);
        pointsLoadButton.setPosition(WIDTH - 20 - LINE_HEIGHT - 75, y);
        pointsClearButton.setPosition(WIDTH - 20 - LINE_HEIGHT, y);
        y += ROW * 2; // second row is the status text.
        // bonus check boxes
        for (int i = 0; i < 3; i++) {
            placeCheckBox(i, y);
            y += ROW;
        }
        poleLabel.setPosition(20, y);
        poleTextField.setPosition(WIDTH - 20 - 75 - 155, y);
        poleApplyButton.setPosition(WIDTH - 20 - 70, y);
        y += ROW;
        classesLabel.setPosition(20, y);
        y += ROW;
        classRowStartY = y;
        for (int i = 0; i < classNameFields.size(); i++) {
            classNameFields.get(i).setPosition(20, y);
            classLoadButtons.get(i).setPosition(WIDTH - 20 - LINE_HEIGHT - 75, y);
            classClearButtons.get(i).setPosition(WIDTH - 20 - LINE_HEIGHT, y);
            y += ROW;
        }
        reloadButton.setPosition(20, y);
        y += ROW * 1.25f;
        placeCheckBox(3, y);
        y += ROW;
        placeCheckBox(4, y);
    }

    private void placeCheckBox(int i, float y) {
        checkLabels.get(i).setPosition(20, y);
        checkBoxes.get(i).setPosition(WIDTH - 20 - TEXT_SIZE,
                y + (LINE_HEIGHT - TEXT_SIZE) / 2f);
    }

    @Override
    public void draw(PApplet applet) {
        applet.fill(COLOR_DARK_GRAY);
        applet.noStroke();
        applet.rect(0, 0, getWidth(), getHeight());

        applet.textFont(LookAndFeel.fontRegular());
        applet.textAlign(LEFT, CENTER);

        // points file status
        PointsSystem ps = ext.getPointsSystem();
        String pointsStatus;
        int pointsColor;
        if (ps != null) {
            pointsStatus = new File(ps.sourceFile).getName() + ": "
                    + ps.positionPoints.size() + " places, FL "
                    + ps.fastestLapPoints + ", pole " + ps.polePoints
                    + ", OT " + ps.mostOvertakesPoints;
            pointsColor = COLOR_GREEN;
        } else if (!ext.getPointsError().isEmpty()) {
            pointsStatus = ext.getPointsError();
            pointsColor = COLOR_RED;
        } else {
            pointsStatus = "No points file loaded (.xlsx or .csv)";
            pointsColor = COLOR_LIGHT_GRAY;
        }
        drawStatus(applet, pointsStatus, pointsColor, 20, pointsRowY + ROW, WIDTH - 40);

        // class status, between the name field and the load button
        var slots = ext.getSlots();
        float statusX = 20 + 110 + 10;
        float statusW = WIDTH - 20 - LINE_HEIGHT - 75 - 10 - statusX;
        for (int i = 0; i < slots.size(); i++) {
            ClassSlot s = slots.get(i);
            float y = classRowStartY + ROW * i;
            String text;
            int color;
            if (s.standings != null) {
                text = s.standings.drivers.size() + " drivers";
                color = COLOR_GREEN;
            } else if (!s.error.isEmpty()) {
                text = s.error;
                color = COLOR_RED;
            } else {
                text = "empty";
                color = COLOR_GRAY;
            }
            drawStatus(applet, text, color, statusX, y, statusW);
        }
    }

    private void drawStatus(PApplet applet, String text, int color, float x, float y, float w) {
        applet.fill(color);
        String t = text;
        if (applet.textWidth(t) > w) {
            while (t.length() > 1 && applet.textWidth(t + "...") > w) {
                t = t.substring(0, t.length() - 1);
            }
            t += "...";
        }
        applet.text(t, x, y + LINE_HEIGHT / 2f);
    }

    // ----------------------------------------------------------- actions
    private void loadPointsFile() {
        chooseFile("Select the points file", file -> {
            String error = ext.setPointsFile(file.getAbsolutePath());
            showError(error);
        });
    }

    private void loadClassFile(int slot) {
        chooseFile("Select the standings file for slot " + (slot + 1), file -> {
            String error = ext.setClassFile(slot,
                    classNameFields.get(slot).getValue(), file.getAbsolutePath());
            // show the name that was actually used (may come from the file name).
            classNameFields.get(slot).setValue(ext.getSlots().get(slot).name);
            showError(error);
        });
    }

    private void reloadAll() {
        for (int i = 0; i < classNameFields.size(); i++) {
            ClassSlot s = ext.getSlots().get(i);
            String name = classNameFields.get(i).getValue().trim();
            if (!s.path.isEmpty() && !name.isEmpty() && !name.equals(s.name)) {
                ext.renameClass(i, name);
            }
        }
        PersistantConfig.put(CHAMPIONSHIP_POLE_OVERRIDES, poleTextField.getValue().trim());
        ext.reloadAll();
        invalidate();
    }

    private void showError(String error) {
        invalidate();
        if (error != null && !error.isEmpty()) {
            javax.swing.JOptionPane.showMessageDialog(null, error,
                    "Championship file", javax.swing.JOptionPane.WARNING_MESSAGE);
        }
    }

    private void chooseFile(String title, Consumer<File> action) {
        JFileChooser chooser = new JFileChooser(lastDirectory);
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Spreadsheets (*.xlsx, *.csv)", "xlsx", "xlsm", "csv"));
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            lastDirectory = file.getParentFile();
            action.accept(file);
        }
    }

    /**
     * Refreshes the status texts.
     */
    public void refresh() {
        invalidate();
    }
}
