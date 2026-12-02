import java.io.File;
import java.util.*;
import racecontrol.client.extension.championship.*;
import racecontrol.client.extension.championship.ChampionshipData.*;
import racecontrol.client.extension.championship.SeasonWorkbook.*;

public class WorkbookTest {
    static int fails = 0;
    static void check(boolean ok, String m) { if (!ok) { fails++; System.out.println("FAIL: " + m); } else System.out.println("ok: " + m); }
    public static void main(String[] a) throws Exception {
        PointsSystem ps = ChampionshipData.loadPointsSystem(new File("data/Points.xlsx"));
        ClassStandings pro = ChampionshipData.loadStandings(new File("data/standings_sos3_pro.csv"), "Pro");
        ClassStandings am = ChampionshipData.loadStandings(new File("data/standings_sos3_amateur.csv"), "Amateur");
        SeasonWorkbook wb = SeasonWorkbook.fromLegacy(ps, List.of(pro, am));
        File f = new File("out/season_test.xlsx");
        wb.save(f);
        SeasonWorkbook back = SeasonWorkbook.load(f);
        check(back.drivers.size() == pro.drivers.size() + am.drivers.size(), "driver count " + back.drivers.size());
        check(back.positionPoints.equals(ps.positionPoints) && back.fastestLapPoints == ps.fastestLapPoints && back.polePoints == ps.polePoints && back.mostOvertakesPoints == ps.mostOvertakesPoints, "points system round trip");
        check(back.drivers.get(0).name.equals("Phan Thiên Nam") && back.drivers.get(0).shortName.equals("NAM"), "name split: " + back.drivers.get(0).name + "/" + back.drivers.get(0).shortName);
        // totals and order equal the original files
        List<ClassStandings> st = back.toStandings();
        for (ClassStandings orig : List.of(pro, am)) {
            ClassStandings n = st.stream().filter(c -> c.name.equals(orig.name)).findFirst().get();
            boolean same = n.drivers.size() == orig.drivers.size();
            for (int i = 0; same && i < n.drivers.size(); i++) {
                Driver x = n.drivers.get(i), y = orig.drivers.get(i);
                if (x.carNumber != y.carNumber || x.points != y.points) { same = false; System.out.println("  mismatch " + i + ": " + x.carNumber + "/" + x.points + " vs " + y.carNumber + "/" + y.points); }
            }
            check(same, orig.name + " standings identical to the old file");
        }
        // save a race round
        List<ResultRow> rows = new ArrayList<>();
        ResultRow r = new ResultRow(); r.round = back.lastRound() + 1; r.track = "Monza"; r.carNumber = 9; r.className = "Pro"; r.classPosition = 1; r.points = 25; r.bonusPoints = 1; r.bonuses = "P"; r.status = "Finished";
        rows.add(r);
        int before = back.total(back.find(9));
        back.setRound(r.round, rows, List.of(List.of("Round summary"), List.of("Winner", "#9 Test")));
        check(back.total(back.find(9)) == before + 26, "total grows by 26");
        back.find(9).notes = "Fast in the wet, nervous at starts \"quoted\" & <tag>";
        back.save(f);
        SeasonWorkbook b2 = SeasonWorkbook.load(f);
        check(b2.find(9).notes.equals(back.find(9).notes), "notes with special characters survive");
        check(b2.lastRound() == r.round && b2.summaries.containsKey("Round " + r.round + " summary"), "round + summary kept: " + b2.summaries.keySet());
        check(b2.results.stream().anyMatch(x -> x.round == r.round && x.carNumber == 9 && x.bonuses.equals("P") && x.track.equals("Monza")), "round row kept");
        // replacing a round does not duplicate
        b2.setRound(r.round, rows, null);
        check(b2.results.stream().filter(x -> x.round == r.round).count() == 1, "replace round");
        // template loads
        File t = new File("out/template_test.xlsx");
        SeasonWorkbook.template().save(t);
        SeasonWorkbook tl = SeasonWorkbook.load(t);
        check(tl.drivers.size() == 3 && tl.totalRounds == 8 && !tl.positionPoints.isEmpty(), "template loads");
        // projection still works with workbook data + positions
        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
    }
}
