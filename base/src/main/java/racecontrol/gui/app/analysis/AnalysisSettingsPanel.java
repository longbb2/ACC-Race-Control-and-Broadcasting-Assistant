/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.analysis;

import static processing.core.PConstants.CENTER;
import racecontrol.client.extension.analysis.RaceAnalysisExtension;
import static racecontrol.gui.LookAndFeel.LINE_HEIGHT;
import racecontrol.gui.lpui.LPButton;
import racecontrol.gui.lpui.LPCheckBox;
import racecontrol.gui.lpui.LPContainer;
import racecontrol.gui.lpui.LPLabel;
import racecontrol.gui.lpui.LPTextField;
import racecontrol.persistance.PersistantConfig;
import static racecontrol.persistance.PersistantConfigKeys.ANALYSIS_SHOW_COLUMNS;
import static racecontrol.persistance.PersistantConfigKeys.ANALYSIS_STRIKING_DISTANCE;
import racecontrol.eventbus.EventBus;
import racecontrol.client.extension.championship.ChampionshipChangedEvent;

/**
 * Settings section for the race analysis (pace, trend and catch columns).
 *
 * @author Leonard
 */
public class AnalysisSettingsPanel
        extends LPContainer {

    public static final float WIDTH = 400;

    private final LPLabel heading = new LPLabel("Race analysis:");
    private final LPLabel columnsLabel = new LPLabel("Show pace, trend and catch columns");
    private final LPCheckBox columnsCheckBox = new LPCheckBox();
    private final LPLabel strikingLabel = new LPLabel("Striking distance (s)");
    private final LPTextField strikingField = new LPTextField();
    private final LPButton strikingButton = new LPButton("Set");

    public AnalysisSettingsPanel() {
        heading.setSize(WIDTH, LINE_HEIGHT);
        heading.setHAlign(CENTER);
        heading.setPosition(0, 0);
        addComponent(heading);

        columnsLabel.setPosition(20, LINE_HEIGHT * 1.1f);
        addComponent(columnsLabel);
        columnsCheckBox.setPosition(WIDTH - LINE_HEIGHT, LINE_HEIGHT * 1.1f + LINE_HEIGHT * 0.25f);
        columnsCheckBox.setSelected(PersistantConfig.get(ANALYSIS_SHOW_COLUMNS));
        columnsCheckBox.setChangeAction(state -> {
            PersistantConfig.put(ANALYSIS_SHOW_COLUMNS, state);
            // reuse the event that makes the live timing rebuild its columns.
            EventBus.publish(new ChampionshipChangedEvent());
        });
        addComponent(columnsCheckBox);

        strikingLabel.setPosition(20, LINE_HEIGHT * 2.2f);
        addComponent(strikingLabel);
        strikingField.setSize(100, LINE_HEIGHT);
        strikingField.setPosition(WIDTH - 190, LINE_HEIGHT * 2.2f);
        strikingField.setValue(PersistantConfig.get(ANALYSIS_STRIKING_DISTANCE));
        addComponent(strikingField);
        strikingButton.setSize(70, LINE_HEIGHT);
        strikingButton.setPosition(WIDTH - 80, LINE_HEIGHT * 2.2f);
        strikingButton.setAction(() -> RaceAnalysisExtension.getInstance()
                .setStrikingDistance(strikingField.getValue()));
        addComponent(strikingButton);

        setSize(WIDTH, LINE_HEIGHT * 3.4f);
    }
}
