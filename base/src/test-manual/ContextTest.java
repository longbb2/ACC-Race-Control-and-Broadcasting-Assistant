import java.util.*;
import racecontrol.client.extension.championship.*;
import racecontrol.client.extension.championship.ChampionshipData.*;
import racecontrol.client.extension.championship.ChampionshipProjection.*;
import racecontrol.client.extension.championship.SeasonWorkbook.*;

public class ContextTest {
    static int fails = 0;
    static void check(boolean ok, String m) { if (!ok) { fails++; System.out.println("FAIL: " + m); } else System.out.println("ok: " + m); }
    static boolean has(List<ChampionshipContext.Statement> l, String frag) { return l.stream().anyMatch(s -> s.text.contains(frag)); }
    public static void main(String[] a) throws Exception {
        SeasonWorkbook wb = SeasonWorkbook.template();
        wb.drivers.clear();
        String[][] d = {{"9","Nam"},{"18","Huy"},{"26","Hung"}};
        for (String[] x : d) { Entry e = new Entry(); e.carNumber = Integer.parseInt(x[0]); e.name = x[1]; e.className = "Pro"; wb.drivers.add(e); }
        wb.totalRounds = 4;
        // rounds 1-2: Nam won both, Huy 2nd, Hung 3rd
        int[][] res = {{1,9,1},{1,18,2},{1,26,3},{2,9,1},{2,18,2},{2,26,3}};
        PointsSystem ps = wb.pointsSystem();
        for (int[] r : res) { ResultRow x = new ResultRow(); x.round = r[0]; x.carNumber = r[1]; x.className = "Pro"; x.classPosition = r[2]; x.points = ps.pointsFor(r[2]); wb.results.add(x); }
        List<ClassStandings> st = wb.toStandings();
        // live: Nam P2, Huy P1, Hung P3
        List<LiveCar> cars = List.of(new LiveCar(18, 1, 2, false), new LiveCar(9, 2, 1, false), new LiveCar(26, 3, 3, false));
        Options o = new Options(); o.fastestLapBonus = false; o.poleBonus = false; o.mostOvertakesBonus = false;
        var proj = ChampionshipProjection.compute(ps, st, cars, o);
        for (var c : proj.classes) for (var p : c.standings) System.out.println("  proj " + p.driver.label() + " base " + p.driver.points + " total " + p.projectedTotal + " standing " + p.projectedStanding);
        var ctx = ChampionshipContext.compute(proj, ps, wb.results, 2);
        ctx.forEach(s -> System.out.println("  [" + s.kind + "] " + s.text));
        check(has(ctx, "#9 Nam stays ahead of #18 Huy"), "what-if for the leader");
        check(has(ctx, "to take P1 from #9 Nam") || has(ctx, "cannot take P1 from #9 Nam"), "what-if for the chaser");
        check(has(ctx, "podium again") || has(ctx, "on course"), "form statement present");
        // clinch: 1 round left after this, huge lead
        wb.results.clear();
        ResultRow x = new ResultRow(); x.round = 1; x.carNumber = 9; x.className = "Pro"; x.classPosition = 1; x.points = 25; wb.results.add(x);
        wb.find(9).adjustment = 100;
        st = wb.toStandings();
        proj = ChampionshipProjection.compute(ps, st, cars, o);
        ctx = ChampionshipContext.compute(proj, ps, wb.results, 1);
        ctx.forEach(s -> System.out.println("  [" + s.kind + "] " + s.text));
        check(has(ctx, "would clinch the Pro title"), "clinch alert");
        ctx = ChampionshipContext.compute(proj, ps, wb.results, -1);
        check(ctx.stream().noneMatch(s -> s.kind == ChampionshipContext.Kind.CLINCH), "no clinch if rounds unknown");
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
    }
}
