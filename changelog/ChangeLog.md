# v2.0.0 - ACC Race Control and Broadcasting Assistant

The app is now called ACC Race Control and Broadcasting Assistant and is
aimed at commentators. It is based on ACC Race Control by Leonard Schüngel
(MIT licence).

## Look and feel
* New name, yellow colour scheme (#E0E320), logo, window icon and splash
  screen. The logo keeps the style of the original: stopwatch, small line and
  bold italic title. The logo files are in docs/logo and the script that makes
  them is tools/make_logo.py (title font Anton, SIL OFL).
* Vietnamese and other accented characters (driver names, notes) are displayed
  correctly everywhere in the app.

## Live Timing
* **Net order / Track order selector** at the top of Live Timing. The choice is
  remembered between sessions.
  * Net order is the race order as before.
  * Track order lists the cars in the order they are physically on the track.
    Lapped cars are marked (-1L, -2L ...) in a "Down" column, and the new
    "Gap ahead" column shows the gap to the car physically in front, which is
    the car a driver is really fighting, even when it is a lap ahead.
* **Catch predictor** columns in the race table:
  * Pace: average of the last 3 clean laps (pit laps and slow laps are ignored).
  * Trend: seconds per lap gained or lost on the car ahead.
  * Catch: the lap on which the car gets within the striking distance of the
    car ahead, "in range" if it already is, or "no catch" if it will not
    happen before the finish. Only shown when the trend is steady, so it does
    not jump around.
  * Settings > Race analysis lets you turn the columns on or off and set the
    striking distance (default 1.0 s).
  * Columns are dropped from the right when the window is narrow, so the gap
    columns always stay visible.
* **Notes column**: driver notes from the season file are shown in Live Timing
  when there is room.

## Race Feed
* New Race Feed page: a running list of on track overtakes, always with car
  number and driver name. Position changes caused by pit stops are left out so
  only real passes are shown.

## Championship projection
* Shows the points every driver would get if the race finished right now,
  the projected championship total and the projected championship position.
  It is shown in the Live Timing table and on the Championship page and updates
  every time the order changes.
* Works for several classes at once (for example Pro, Amateur and Junior).
  Drivers are matched to their class by car number. Points are given by class
  position, not overall position.
* Points table (positions and points) and class standings are imported from
  .xlsx or .csv files. Each class can be loaded, cleared and reloaded on its
  own.
* Optional bonus points that can be switched on or off: fastest lap (overall),
  pole position (per class, with a "Pole override #" field when the pole is not
  detected correctly) and most places gained (overall).
* Ties in the projected standings are broken by count back (most wins, then
  second places and so on) using the results of the season.
* Saving a race during the same session does not count it twice in the
  projection.

## Season file
* One Excel workbook replaces the separate points and standings files. Its
  sheets are Season, Points, Drivers, Results, Standings, one summary sheet per
  round ("Round 1", "Round 2" ...) and a Read me sheet.
* Open it before the race (Championship settings > Season file > Open). The
  projection uses it for the standings, the points system and the results of
  the earlier rounds.
* After the flag, enter the round number and press **Save race**. The result
  of the race is added to the Results sheet as a new round together with a
  summary sheet, and the standings are recalculated. **Save season file**
  writes the workbook again without adding a race. The totals are calculated
  from the Results sheet and the Adjustment column, so penalties and
  corrections made by hand in Excel are included.
* **New season file** writes an empty template and **Convert old files** turns
  the points and standings files you use now into a season file.
* The old separate files still work if no season file is loaded.

## Prep and wrap-up for commentators
* **Driver notes**: click a driver on the Championship page, type a note and
  press Save note. Notes are kept in the Drivers sheet of the season file.
* **Race summary tab** on the Championship page: the result by class, fastest
  lap, biggest gainers, and the championship standings after the
  round. The same summary is written to the round sheet when you save the
  race.

## Championship talking points
* New "Talking points" tab on the Championship page (needs a season file) that
  gives the commentator something to say, always with car number and driver
  name:
  * What each driver needs to finish to keep or take a championship place
    ("#9 Phan Thien Nam needs P3 or better to stay ahead of #18 Vu Quoc
    Huy"). These statements follow the live order, so they change during the
    race.
  * What-if and clinch alerts: when a title could be decided in this race, or
    is mathematically out of reach.
  * Season form: podium streaks (consecutive rounds up to the latest), first
    win of the season, best result of the season. Only informative lines are
    shown to keep the list short.

## Not in this version yet
* Pit stop tracker (pit stop times, rejoin prediction, learned pit loss).

# v1.5.8

Changes:
* Add support for the Ford Mustang GT3
* Enabled yellow flag detection.
    The update of the game that causes this issue was resolved. This update
    makes sure to fix up the yellow flag detection to work with the newest verison
    of the game.

# v1.5.7

Changes:
* Add support for GT2 dlc cars (Audi, KTM, Maserati, Mercedes, Porsche 911, Porsche 935)

Bug fixes:
* Disable yellow flag detection.  
    With version 1.10 and upwards of the game the broadcasting api has changed a little but
    which means that the yellow flag detection does not work correctly and would show every car
    as causing a yellow flag.
    Until this change in the api is reverted or a workaround has been found the
    yellow flag detection will remain disabled.

# v1.5.6

Bug fixes:
* Avoid a crash when using Acc RaceControl on the Nordschleife.
* There is currently a bug with the game which means that some features do not work correctly on the Nordschleife. These features are unlikely to be fixed unless Kunos fixes the bug in the game. Using RaceControl on other tracks behaves like normal.  
A non exhaustive list of incorrectly working features:
    * changing hud pages
    * changing to tv/helicopter camera
    * gap calculation
    * advanced collision detection for endurance races.  
* Fixed a bug where third sector times will be identical to First Sector times for all cars (Fixed by Github@NoComment1105).



# v1.5.5

Bug fixes:
* Fix a bug where cars would disconnect continously after a while.

# v1.5.4

Changes:
* Add support for the Mclaren 720S GT3 Evo.
    
Bug fixes:
* Correctly display the places lost / gained.
* Correctly display the drivers table in the live timing table.
* Fix a potential crash in the accident detection algorithm.


# v1.5.3

Changes:
* Add an experimental features auto cam to automatically control the broadcasting camera.
    To enable the auto cam, check the "enable experimental features" checkbox on the settings page.
    It is an experimental features which means that it is not finished and more work is necessary.
    However it is already quite usable to create a dynamic broadcast without the 
    attention of a human broadcaster. This is particularly usefull for long endurance races
    where a broadcaster is on a break.
    * The auto cam will:
        * share roughly equal screen time between drivers
        * prioritise leading cars over backmarkers
        * prioritise battles between two or more drivers
    
Bug fixes:
* Fixed an issue where disconnecting and reconnecting would crash the program.

# v1.5.2

Changes:
* Add support for version 1.9.
* Add car information for new cars.
* Add track information for Valencia Ricardo Tormo.


# v1.5.1

Changes:
* Add an API to allow to create extensions for Race Control.
    For an example on how to create an extension visit https://github.com/LennysLounge/ACC-Race-Control-Extension-Example.

# v1.5.0

Changes:
* Verified ACC Race Control with google api's.
    * Race Control now comes with a default API key that has been verified by Google, which means it is no longer necessary to generate you own.
        The option to use a custom api key is still there, if there are every problem with the default key.
* Added the option to automatically detect the connection settings from the configuration file.
* Added a relative mode to the live timing which shows cars relative to each other.
* Added support for the American track Pack DLC.

        

# v1.4.2

Changes:
* Added support for the Challengers pack DLC.


# v1.4.1

Bug fixes:
* Fixed a bug where the program would crash because an image could not be loaded. 


# v1.4.0

Changes:
* Added animation to the UI.
* Added an advanced collision detection system to increase the reliability of reported collision for long endurance events.
    * Contacts will now always show at least two cars for every contact.
    * During long endurance events, the collision detection from the game gets continuously worse.
        This causes Race Control to miss some contacts.
        A system was added to help mitigate this.
        Contacts detected by this system are marked as "Possible contact".
* Added a yellow flag system and shows yellow flags in the live timing table.
* Show the current fastest lap holder as purple.
* Adjust rendering of car classes in the car number field.
* Add the constructor logo to the live timing table.
* Add command password to login.
    Loggin in without the correct command password puts Race Control into read only mode.
    In read only mode Race Control cannot control the game and can only read data.
* Rework the Google sheets API integration.
    * Improved the accuracy of the replay time in the google spreadsheet.
    * The entry list is now sorted based on car number.
    * Cars that have spun and caused a yellow flag after a contact will now be suffixed with "Spin" after the lap count.
    * Possible contacts, detected by the advanced collision detection, will be marked with the word "possible" in the cars column.
    * Race Control will now search all sheets of a spreadsheet to find a suitable targets.
* Improve logging to make it easier to find bugs.

Bug fixes:
* Detaching a page now correctly renders it.
* The live timing table will now correctly switch to "Race" when the session changes.

# v1.3.2

Changes:
* Added BMW M4 GT3 support.

# v1.3.1

Changes:
* Automatically scroll a table when at the bottom.

Bug fixes:
* Write the correct lap count to the google spreadsheet.

# v1.3.0

* UI changes (replce the tabs with a menu on the left hand side).
    * All menu items are now detachable by clicking on them with the mouse wheel.

* Changes to the live timing tab.
    * I now the "Live Timing" item in the menu.
    * Added multiple views to the live timing table to give different data.
        * Two views focused on qualifying.
        * One view focused on the race.
        * One view focused on miscellaneous statistics.
        * One view focused on the driver.
        * More miscellaneous changes.
    * Broadcasting control can now be hidden in a collapsable panel.
* The Main live timing table can be detached.

* Changes to the incident tab.
    * Is now the "Race Control" item in the menu.
    * Move google sheets integration configuration here.
        * When in a team event write all team members into the entry list in the google spreadsheet.
        * When a car has finished the session and causes an incident to be logged to the spreadsheet add a "[F]" behind the car number to signal that fact.
    * Add a virtual safety car system to set a strict speed limit.

# v1.2.1

Bug fixes:
* Prevent an error where clicking in certain spots would freeze Race Control.

# v1.2.0

* Add a broadcasting panel for easier control of the game for live broadcasts.
* You can now start an instant replay for an incident either 20s, 10s, or 5s before the contact happened by clicking on the corresponding button in the incident panel.
* You can now change the focused car by clicking on the car number in the incident panel.
* Add Hot-key to change the camera and hud similar to the ingame Hot-keys.
    * `1` select Cockpit camera
    * `2` select Bonnet camera
    * `3` select Chase camera
    * `F1` cycle car cameras
    * `F2` cycle hud
    * `F3` cycle TV cameras
    * `F6` cycle onboard cameras
    * `Shift + Left` or `Shift + Right` set focus to car infront/behind based on track position
    * `Shift + Up` or `Shift + Down` set focus to car infront/behind based on race position
* Code refactoring.

Bug fixes:
* Pressing Escape will no longer exit the application.
* Put meassures in place to prevent a bug where the font changes when it should not.
* Fix an error where the selection in a text box was shifted from where it should be.
* In multi driver events the live timing will now display the correct driver currently driving.
* Remove the start exe because it was causing problems with windows defender. Use the `Start.bat` instead.



# v1.1.0

* Show the car Class (GT3, GT4, ST, CUP) as a colored triangle in the live timing panel.
* Added a camera control panel to allow changing of the camera and hud pages and starting instant replays.
    * Predefined options to start an instant replay from 15s, 30s, or 60s back.
    * Option to start an instant replay for custom duration and starting point.
* When a replay is playing, the header will now turn blue and show the remaining replay time.
* Added the aproximate replay time for an incident in the incident panel.
* Enabled extensions are now remembered when closing the program.

Bug fixes:
* The entry list will no longer write duplicate entries into the spreadsheet. 
* Dont calculate the green flag offset in the google Sheets Extension if we join the session while the race is already active.


# v1.0.1

* Prevent a Bug where the Google API was blocked and could not start.
* Add an option to select the Google API credentials file from within the program.
* Make the program remember the connection settings and the credentials file path.

# v1.0.0

Initial Release
