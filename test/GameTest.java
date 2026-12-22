import com.fit.daily.Game;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Simule des semaines entières, avec un choix salle / défis chaque jour, et vérifie les règles. */
public class GameTest {
    static final Map<String, Object> data = new HashMap<String, Object>();
    static final Game.Kv kv = new Game.Kv() {
        public boolean flag(String k) { return data.containsKey(k) && (Boolean) data.get(k); }
        public int num(String k, int d) { return data.containsKey(k) ? (Integer) data.get(k) : d; }
        public String str(String k) { return (String) data.get(k); }
        public void put(String k, Object v) { data.put(k, v); }
    };

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        int gymDays = 0, dailyDays = 0;
        for (int seed = 0; seed < 500; seed++) {
            data.clear();
            Random r = new Random(seed);
            String day = "2026-12-14"; // un lundi
            for (int n = 0; n < 56; n++, day = Game.shift(day, 1)) {
                Game g = new Game(kv, day, r);
                g.process();
                check(g.penalty() == 0, "aucune pénalité quand tout est fait " + day + " seed " + seed);
                check(g.mode() < 0 && g.missions().length == 0, "rien avant le choix " + day);
                for (int i = 0; i < 7; i++) check(g.lock(i) != null && g.set(i, 100) == null, "bloqué avant le choix");

                if (r.nextInt(3) == 0 && g.gymFree() > 0) {
                    check(g.choose(Game.GYM), "choisir la salle " + day);
                    gymDays++;
                    check(g.missions().length == 0, "pas de mission les jours de salle " + day);
                    for (int i = 0; i < 7; i++) check(g.set(i, 100) == null, "pas d'exercice maison " + day);
                    int pick = -1;
                    for (int i = 0; i < 3; i++) if (g.gymBlock(i) == null && (pick < 0 || r.nextBoolean())) pick = i;
                    check(g.gymDone(pick) != null, "séance validée " + day);
                    check(g.gymDone(pick) == null, "une seule séance par jour");
                    check(!g.canChoose(), "plus de changement après la séance");
                } else {
                    check(g.choose(Game.DAILY), "choisir les défis " + day);
                    dailyDays++;
                    int[] m = g.missions();
                    check(m.length == 2 && m[0] != m[1], "2 missions " + day);
                    int yesterday = g.gymGroup(Game.shift(day, -1));
                    for (int i : m) {
                        check(Game.EX_GROUP[i] != yesterday, "pas le groupe de la salle d'hier " + day + " seed " + seed);
                        check(g.lock(i) == null, "mission faisable " + day);
                        g.set(i, Game.TARGET[i]);
                    }
                    for (int i = 0; i < 7; i++) if (g.lock(i) == null) g.set(i, Game.TARGET[i]);
                }
            }
            // Jamais deux fois le même groupe dans la même semaine (lundi à dimanche).
            for (String monday = "2026-12-14"; monday.compareTo("2027-02-08") < 0; monday = Game.shift(monday, 7)) {
                int[] count = new int[3];
                for (int k = 0; k < 7; k++) {
                    int grp = new Game(kv, monday, r).gymGroup(Game.shift(monday, k));
                    if (grp >= 0) count[grp]++;
                }
                for (int c : count) check(c <= 1, "deux fois le même groupe, semaine du " + monday + " seed " + seed);
            }
        }
        check(gymDays > 1000 && dailyDays > 1000, "les deux programmes sont utilisés");

        // Exemple de Simon : séance jambes le dimanche, donc pas de squats ni de chaise le lundi.
        for (int seed = 0; seed < 200; seed++) {
            data.clear();
            data.put("gym_2026-12-20", Game.JAMBES);
            Game mon = new Game(kv, "2026-12-21", new Random(seed));
            mon.choose(Game.DAILY);
            for (int i : mon.missions())
                check(Game.EX_GROUP[i] != Game.JAMBES, "pas de jambes le lendemain d'une séance jambes");
            check(mon.lock(3) != null && mon.lock(2) != null, "squats et chaise au repos");
        }

        // Séance de salle choisie mais ratée : -30 XP.
        data.clear();
        data.put("xp", 100);
        data.put("last", "2026-12-21");
        data.put("dm_2026-12-21", Game.GYM);
        Game tue = new Game(kv, "2026-12-22", new Random(1));
        tue.process();
        check(tue.xp() == 70 && tue.penalty() == 30, "pénalité séance");

        // Jour sans aucun choix : -30 XP, comme deux missions ratées.
        data.clear();
        data.put("xp", 100);
        data.put("last", "2026-12-21");
        new Game(kv, "2026-12-22", new Random(1)).process();
        check(data.get("xp").equals(70), "pénalité jour sans choix");

        // Données de la version précédente : séance faite sans choix enregistré = pas de pénalité.
        data.clear();
        data.put("xp", 100);
        data.put("last", "2026-12-21");
        data.put("gym_2026-12-21", Game.BRAS);
        new Game(kv, "2026-12-22", new Random(1)).process();
        check(data.get("xp").equals(100), "ancienne séance respectée");
        System.out.println("OK : toutes les règles sont respectées");
    }
}
