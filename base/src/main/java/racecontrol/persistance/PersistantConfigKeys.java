/*
 * Copyright (c) 2021 Leonard Schüngel
 * 
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.persistance;

import racecontrol.persistance.PersistantConfig.Key;

/**
 *
 * @author Leonard
 */
public interface PersistantConfigKeys {

    /**
     * Path to credentials file.
     */
    public Key<String> CREDENTIALS_FILE_PATH = new Key<>(String.class, "Google Sheets Api Key\\credentials.json", "credentialsFile");

    /**
     * Enable experimental features.
     */
    public Key<Boolean> ENABLE_EXPERIMENTAL_FEATURES
            = new Key<>(Boolean.class, false, "enableExperimentalFeatures");

    /**
     * Connection settings.
     */
    public Key<String> CONNECTION_IP = new Key<>(String.class, "127.0.0.1", "connectionIp");
    public Key<String> CONNECTION_PORT = new Key<>(String.class, "9000", "connectionPort");
    public Key<String> CONNECTION_PASSWORD = new Key<>(String.class, "asd", "connectionPassword");
    public Key<String> CONNECTION_COMMAND_PW = new Key<>(String.class, "", "commandPassword");
    public Key<Boolean> USE_AUTO_CONNECT_SETTINGS = new Key<>(Boolean.class, true, "useAutoConnectionSettings");

    public Key<Boolean> BROADCASTING_CONTROLS_COLLAPSED = new Key<>(Boolean.class, false, "broadcastingControlsCollapsed");
    public Key<Boolean> MENU_COLLAPSED = new Key<>(Boolean.class, false, "menuCollapsed");

    /**
     * Contact config panel
     */
    public Key<Boolean> CONTACT_CONFIG_ENABLED = new Key<>(Boolean.class, true, "contactConfigEnabled");
    public Key<Boolean> CONTACT_CONFIG_ADVANCED_ENABLED = new Key<>(Boolean.class, true, "contactConfigAdvancedEnabled");
    public Key<Boolean> CONTACT_CONFIG_HINT_LAPCOUNT = new Key<>(Boolean.class, true, "contactConfigHintLapCount");
    public Key<Boolean> CONTACT_CONFIG_HINT_SPIN = new Key<>(Boolean.class, true, "contactConfigHintSpin");
    public Key<Boolean> CONTACT_CONFIG_HINT_INVALID = new Key<>(Boolean.class, true, "contactConfigHintInvalid");

    public Key<String> CHAMPIONSHIP_POINTS_FILE = new Key<>(String.class, "", "championshipPointsFile");
    public Key<String> CHAMPIONSHIP_SEASON_FILE = new Key<>(String.class, "", "championshipSeasonFile");
    public Key<String> CHAMPIONSHIP_CLASS_FILES = new Key<>(String.class, "", "championshipClassFiles");
    public Key<String> CHAMPIONSHIP_POLE_OVERRIDES = new Key<>(String.class, "", "championshipPoleOverrides");
    public Key<Boolean> CHAMPIONSHIP_SHOW_COLUMNS = new Key<>(Boolean.class, true, "championshipShowColumns");
    public Key<Boolean> CHAMPIONSHIP_SHOW_PAGE = new Key<>(Boolean.class, true, "championshipShowPage");
    public Key<Boolean> CHAMPIONSHIP_BONUS_FASTEST_LAP = new Key<>(Boolean.class, true, "championshipBonusFastestLap");
    public Key<Boolean> CHAMPIONSHIP_BONUS_POLE = new Key<>(Boolean.class, true, "championshipBonusPole");
    public Key<Boolean> CHAMPIONSHIP_BONUS_MOST_OVERTAKES = new Key<>(Boolean.class, true, "championshipBonusMostOvertakes");
    public Key<Boolean> LIVE_TIMING_TRACK_ORDER = new Key<>(Boolean.class, false, "liveTimingTrackOrder");
    public Key<Boolean> ANALYSIS_SHOW_COLUMNS = new Key<>(Boolean.class, true, "analysisShowColumns");
    public Key<String> ANALYSIS_STRIKING_DISTANCE = new Key<>(String.class, "1.0", "analysisStrikingDistance");
}
