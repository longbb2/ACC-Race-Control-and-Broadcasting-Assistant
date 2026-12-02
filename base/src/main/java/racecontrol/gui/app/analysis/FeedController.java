/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.gui.app.analysis;

import racecontrol.client.events.RealtimeUpdateEvent;
import racecontrol.eventbus.Event;
import racecontrol.eventbus.EventBus;
import racecontrol.eventbus.EventListener;
import racecontrol.gui.CustomPApplet;
import racecontrol.gui.RaceControlApplet;
import racecontrol.gui.app.Menu.MenuItem;
import racecontrol.gui.app.PageController;
import racecontrol.gui.lpui.LPContainer;

/**
 * Page with the overtake feed.
 *
 * @author Leonard
 */
public class FeedController
        implements PageController, EventListener {

    private final FeedPanel panel = new FeedPanel();
    private final MenuItem menuItem;

    public FeedController() {
        EventBus.register(this);
        menuItem = new MenuItem("Race Feed",
                ((CustomPApplet) panel.getApplet())
                        .loadResourceAsPImage("/images/RC_Menu_Feed.png"));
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
        }
    }
}
