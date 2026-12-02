import java.util.*;
import racecontrol.client.extension.analysis.*;
import racecontrol.client.extension.analysis.RaceAnalysis.*;
import racecontrol.client.extension.analysis.OvertakeFeed.*;

public class AnalysisTest {
    static int fails = 0;
    static void check(boolean ok, String m) { if (!ok) { fails++; System.out.println("FAIL: " + m); } else System.out.println("ok: " + m); }
    public static void main(String[] a) {
        RaceAnalysis r = new RaceAnalysis();
        // closing 0.8 s per lap from 5.0s
        r.lapCompleted(1, 2, 107000, true, 2, 5000);
        check(r.predict(1, 20, 1000).status == Status.NONE, "one sample: none");
        r.lapCompleted(1, 3, 106000, true, 2, 4200);
        r.lapCompleted(1, 4, 106000, true, 2, 3400);
        Prediction p = r.predict(1, 20, 1000);
        check(p.status == Status.CLOSING && Math.abs(p.closingRate - 0.8) < 1e-9, "closing 0.8/lap");
        check(p.catchLap == 4 + 3, "catch lap 7 (2.4s/0.8=3 laps), got " + p.catchLap);
        check(r.predict(1, 2, 1000).status == Status.NO_CATCH, "no catch with 2 laps left");
        check(r.pace(1) == 106333, "pace avg " + r.pace(1));
        r.lapCompleted(1, 5, 106000, true, 2, 900);
        check(r.predict(1, 20, 1000).status == Status.IN_RANGE, "in range");
        // pit lap clears
        r.lapCompleted(1, 6, 130000, false, 2, 20000);
        check(r.predict(1, 20, 1000).status == Status.NONE, "unclean lap resets");
        check(r.pace(1) == 106000, "pace ignores unclean lap " + r.pace(1));
        // losing
        RaceAnalysis l = new RaceAnalysis();
        l.lapCompleted(2, 2, 108000, true, 3, 2000); l.lapCompleted(2, 3, 108000, true, 3, 2600); l.lapCompleted(2, 4, 108000, true, 3, 3200);
        check(l.predict(2, 20, 1000).status == Status.LOSING, "losing");
        // erratic
        RaceAnalysis e = new RaceAnalysis();
        e.lapCompleted(3, 2, 1, true, 3, 9000); e.lapCompleted(3, 3, 1, true, 3, 8900); e.lapCompleted(3, 4, 1, true, 3, 6000);
        check(e.predict(3, 20, 1000).status == Status.NONE, "erratic -> none");
        // different car ahead resets
        RaceAnalysis c = new RaceAnalysis();
        c.lapCompleted(4, 2, 1, true, 3, 9000); c.lapCompleted(4, 3, 1, true, 3, 8000); c.lapCompleted(4, 4, 1, true, 5, 7000);
        check(c.predict(4, 20, 1000).status == Status.NONE, "car ahead changed -> none");

        // overtakes
        OvertakeFeed f = new OvertakeFeed();
        check(f.update(order(1,2,3)).isEmpty(), "init");
        check(f.update(order(1,3,2)).isEmpty(), "first sight pending");
        List<Overtake> o = f.update(order(1,3,2));
        check(o.size() == 1 && o.get(0).passerId == 3 && o.get(0).passedId == 2 && o.get(0).position == 2, "3 passes 2 for P2");
        check(f.update(order(1,3,2)).isEmpty(), "no repeat");
        // flicker is ignored
        f.update(order(3,1,2)); f.update(order(1,3,2));
        check(f.update(order(1,3,2)).isEmpty(), "flicker ignored");
        // pit pass ignored
        List<CarState> s1 = new ArrayList<>(List.of(new CarState(1,1,false,5), new CarState(3,2,false,5), new CarState(2,3,false,5)));
        f.update(s1);
        List<CarState> s2 = new ArrayList<>(List.of(new CarState(1,1,false,5), new CarState(2,2,false,5), new CarState(3,3,true,5)));
        f.update(s2); 
        check(f.update(s2).isEmpty(), "pit stop position change ignored");
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
    }
    static List<CarState> order(int... ids) { List<CarState> l = new ArrayList<>(); for (int i = 0; i < ids.length; i++) l.add(new CarState(ids[i], i+1, false, 5)); return l; }
}
