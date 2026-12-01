/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.championship;

import racecontrol.client.events.RealtimeUpdateEvent;
import racecontrol.client.extension.championship.ChampionshipChangedEvent;
import racecontrol.eventbus.Event;
import racecontrol.eventbus.EventBus;
import racecontrol.eventbus.EventListener;
import racecontrol.gui.CustomPApplet;
import racecontrol.gui.RaceControlApplet;
import racecontrol.gui.app.Menu.MenuItem;
import racecontrol.gui.app.PageController;
import racecontrol.gui.lpui.LPContainer;

/**
 * Page with the projected championship standings.
 *
 * @author Leonard
 */
public class ChampionshipController
        implements PageController, EventListener {

    private final ChampionshipPanel panel = new ChampionshipPanel();
    private final MenuItem menuItem;

    public ChampionshipController() {
        EventBus.register(this);
        menuItem = new MenuItem("Championship",
                ((CustomPApplet) panel.getApplet())
                        .loadResourceAsPImage("/images/RC_Menu_Championship.png"));
    }

    @Override
    public LPContainer getPanel() {
        return panel;
    }

    @Override
    public MenuItem getMenuItem() {
        return menuItem;
    }

    @Override
    public void onEvent(Event e) {
        if (e instanceof RealtimeUpdateEvent) {
            RaceControlApplet.runLater(panel::refresh);
        } else if (e instanceof ChampionshipChangedEvent) {
            RaceControlApplet.runLater(panel::rebuildClassButtons);
        }
    }
}
