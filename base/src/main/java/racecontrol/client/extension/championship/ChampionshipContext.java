/*
 * Copyright (c) 2021 Leonard Schungel
 *
 * For licensing information see the included license (LICENSE.txt)
 */
package racecontrol.client.extension.championship;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import racecontrol.client.extension.championship.ChampionshipData.PointsSystem;
import racecontrol.client.extension.championship.ChampionshipProjection.ClassProjection;
import racecontrol.client.extension.championship.ChampionshipProjection.DriverProjection;
import racecontrol.client.extension.championship.SeasonWorkbook.ResultRow;

/**
 * Talking points for the commentator: what drivers need to finish to keep or
 * take a championship place, whether a title is decided, and how the drivers
 * are doing over the season. Every statement names the car number and the
 * driver. Pure calculation without any dependency on the game connection.
 *
 * @author Leonard
 */
public class ChampionshipContext {

    public enum Kind {
        CLINCH, WHAT_IF, FORM
    }

    public static class Statement {

        public final String className;
        public final Kind kind;
        public final String text;

        Statement(String className, Kind kind, String text) {
            this.className = className;
            this.kind = kind;
            this.text = text;
        }
    }

    /**
     * How many places of the class standings get what-if statements.
     */
    private static final int WHAT_IF_PLACES = 4;

    private ChampionshipContext() {
    }

    /**
     * @param projection the live projection.
     * @param points the points system.
     * @param baseline results of the earlier rounds, without the race that is
     * running.
     * @param roundsAfter rounds that follow this race, negative if the number
     * of rounds is unknown.
     */
    public static List<Statement> compute(ChampionshipProjection.Result projection,
            PointsSystem points, List<ResultRow> baseline, int roundsAfter) {
        List<Statement> out = new ArrayList<>();
        int maxPerRace = points.pointsFor(1) + Math.max(0, points.fastestLapPoints)
                + Math.max(0, points.polePoints) + Math.max(0, points.mostOvertakesPoints);
        for (ClassProjection cls : projection.classes) {
            List<DriverProjection> live = new ArrayList<>();
            for (DriverProjection p : cls.standings) {
                if (p.inSession) {
                    live.add(p);
                }
            }
            if (live.isEmpty()) {
                continue;
            }
            clinch(out, cls, points, roundsAfter, maxPerRace);
            whatIf(out, cls, live, points);
            form(out, cls, live, baseline);
        }
        return out;
    }

    // ----------------------------------------------------------- clinch
    private static void clinch(List<Statement> out, ClassProjection cls, PointsSystem points,
            int roundsAfter, int maxPerRace) {
        if (cls.standings.size() < 2) {
            return;
        }
        DriverProjection leader = cls.standings.get(0);
        if (roundsAfter < 0) {
            return;
        }
        int reach = roundsAfter * maxPerRace;
        if (roundsAfter == 0) {
            out.add(new Statement(cls.name, Kind.CLINCH, "Final round of the season: "
                    + leader.driver.label() + " would be " + cls.name
                    + " champion if the race finished now."));
        }
        // the leader cannot be caught.
        boolean clinched = true;
        List<DriverProjection> eliminated = new ArrayList<>();
        for (int i = 1; i < cls.standings.size(); i++) {
            DriverProjection d = cls.standings.get(i);
            int gap = leader.projectedTotal - d.projectedTotal;
            if (gap > reach) {
                eliminated.add(d);
            } else {
                clinched = false;
            }
        }
        if (clinched && roundsAfter > 0) {
            out.add(new Statement(cls.name, Kind.CLINCH, leader.driver.label()
                    + " would clinch the " + cls.name + " title with " + roundsAfter
                    + (roundsAfter == 1 ? " round" : " rounds")
                    + " to spare if the race finished now: nobody can catch "
                    + (leader.projectedTotal) + " points."));
        }
        if (!eliminated.isEmpty() && !clinched) {
            // only name drivers that were still in the fight before: top five.
            for (DriverProjection d : eliminated) {
                if (d.projectedStanding <= WHAT_IF_PLACES + 1) {
                    out.add(new Statement(cls.name, Kind.CLINCH, d.driver.label()
                            + " could no longer win the " + cls.name
                            + " title if the race finished now ("
                            + (leader.projectedTotal - d.projectedTotal) + " points behind, "
                            + reach + " left to win)."));
                }
            }
        }
    }

    // ----------------------------------------------------------- what if
    private static void whatIf(List<Statement> out, ClassProjection cls,
            List<DriverProjection> live, PointsSystem points) {
        for (int i = 0; i + 1 < cls.standings.size() && i < WHAT_IF_PLACES; i++) {
            DriverProjection a = cls.standings.get(i);
            DriverProjection b = cls.standings.get(i + 1);
            if (!a.inSession || !b.inSession) {
                continue;
            }
            int aKeep = a.driver.points + a.bonusPoints;
            int bKeep = b.driver.points + b.bonusPoints;
            int aTotalNow = a.projectedTotal;
            int bTotalNow = b.projectedTotal;
            String place = "P" + (i + 1);

            // how far can A drop and stay ahead of B, if B holds his position.
            int worstOk = 0;
            for (int p = 1; p <= live.size(); p++) {
                if (aKeep + points.pointsFor(p) > bTotalNow) {
                    worstOk = p;
                }
            }
            String stay;
            if (worstOk == 0) {
                stay = a.driver.label() + " would drop behind " + b.driver.label()
                        + " in the championship even with a win if " + b.driver.label()
                        + " holds P" + b.classPosition + ".";
            } else if (worstOk >= live.size()) {
                stay = a.driver.label() + " stays ahead of " + b.driver.label()
                        + " whatever he finishes, if " + b.driver.label()
                        + " holds P" + b.classPosition + ".";
            } else {
                stay = a.driver.label() + " needs P" + worstOk + " or better to stay ahead of "
                        + b.driver.label() + " (" + place + " in the championship), if "
                        + b.driver.label() + " holds P" + b.classPosition + ".";
            }
            // "whatever he finishes" and "cannot" are only worth saying for
            // the fight for the lead.
            boolean informative = worstOk > 0 && worstOk < live.size();
            if (informative || i == 0) {
                out.add(new Statement(cls.name, Kind.WHAT_IF, stay));
            }

            // what B needs to take the place, if A holds his position.
            int bestNeeded = 0;
            for (int p = live.size(); p >= 1; p--) {
                if (bKeep + points.pointsFor(p) > aTotalNow) {
                    bestNeeded = p;
                    break;
                }
            }
            String take;
            if (bestNeeded == 0) {
                take = b.driver.label() + " cannot take " + place + " from "
                        + a.driver.label() + " if he holds P" + a.classPosition + ".";
            } else {
                take = b.driver.label() + " needs P" + bestNeeded + " or better to take "
                        + place + " from " + a.driver.label() + ", if he holds P"
                        + a.classPosition + ".";
            }
            if (bestNeeded > 0 || i == 0) {
                out.add(new Statement(cls.name, Kind.WHAT_IF, take));
            }
        }
    }

    // -------------------------------------------------------------- form
    private static void form(List<Statement> out, ClassProjection cls,
            List<DriverProjection> live, List<ResultRow> baseline) {
        int latest = 0;
        for (ResultRow r : baseline) {
            latest = Math.max(latest, r.round);
        }
        for (DriverProjection p : live) {
            if (p.projectedStanding > WHAT_IF_PLACES + 2 && p.classPosition > 3) {
                continue;
            }
            List<ResultRow> mine = new ArrayList<>();
            for (ResultRow r : baseline) {
                if (r.carNumber == p.driver.carNumber && r.classPosition > 0) {
                    mine.add(r);
                }
            }
            if (mine.isEmpty()) {
                continue;
            }
            mine.sort(Comparator.comparingInt(r -> r.round));
            String who = p.driver.label();
            int wins = 0;
            int best = Integer.MAX_VALUE;
            for (ResultRow r : mine) {
                if (r.classPosition == 1) {
                    wins++;
                }
                best = Math.min(best, r.classPosition);
            }
            // streaks count rounds in a row: no gaps, ending at the latest round.
            int podiumStreak = 0;
            int winStreak = 0;
            int expected = latest;
            for (int i = mine.size() - 1; i >= 0 && mine.get(i).round == expected
                    && mine.get(i).classPosition <= 3; i--, expected--) {
                podiumStreak++;
            }
            expected = latest;
            for (int i = mine.size() - 1; i >= 0 && mine.get(i).round == expected
                    && mine.get(i).classPosition == 1; i--, expected--) {
                winStreak++;
            }
            if (p.classPosition == 1) {
                if (wins == 0 && mine.size() >= 2) {
                    out.add(new Statement(cls.name, Kind.FORM, who
                            + " is on course for his first win of the season (best so far: P"
                            + best + ")."));
                } else if (winStreak >= 1) {
                    out.add(new Statement(cls.name, Kind.FORM, who + " is on course for "
                            + (winStreak == 1 ? "back to back wins" : (winStreak + 1) + " wins in a row")
                            + " (" + wins + (wins == 1 ? " win" : " wins") + " so far)."));
                } else {
                    out.add(new Statement(cls.name, Kind.FORM, who
                            + " is on course for win number " + (wins + 1) + " of the season."));
                }
            } else if (p.classPosition <= 3 && podiumStreak >= 2) {
                out.add(new Statement(cls.name, Kind.FORM, who + " is on the podium again: "
                        + ordinal(podiumStreak + 1) + " podium in a row."));
            }
            if (p.classPosition < best && p.classPosition > 1 && mine.size() >= 2) {
                out.add(new Statement(cls.name, Kind.FORM, who
                        + " is on course for his best result of the season: P"
                        + p.classPosition + " (previous best P" + best + ")."));
            }
            if (p.classPosition > 3 && podiumStreak >= 2) {
                out.add(new Statement(cls.name, Kind.FORM, who + " is off the podium after "
                        + podiumStreak + " in a row."));
            }
        }
    }

    private static String ordinal(int n) {
        int mod100 = n % 100;
        if (mod100 >= 11 && mod100 <= 13) {
            return n + "th";
        }
        switch (n % 10) {
            case 1:
                return n + "st";
            case 2:
                return n + "nd";
            case 3:
                return n + "rd";
            default:
                return n + "th";
        }
    }
}
