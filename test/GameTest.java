import com.fit.daily.Game;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Simule des semaines entières et vérifie les règles salle / maison. */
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
        check(!Game.isGymDay("2026-12-19"), "pas de salle avant le début");
        check(Game.isGymDay("2026-12-21") && Game.isGymDay("2026-12-23") && Game.isGymDay("2026-12-25"), "lun mer ven");
        check(!Game.isGymDay("2026-12-22") && !Game.isGymDay("2026-12-26"), "autres jours");

        for (int seed = 0; seed < 500; seed++) {
            data.clear();
            Random r = new Random(seed);
            // 6 semaines : on fait toutes les missions, tous les bonus permis et toutes les séances.
            String day = "2026-12-14";
            for (int n = 0; n < 56; n++, day = Game.shift(day, 1)) {
                Game g = new Game(kv, day, r);
                g.process();
                check(g.penalty() == 0, "aucune pénalité quand tout est fait " + day);
                if (Game.isGymDay(day)) {
                    check(g.missions().length == 0, "pas de mission les jours de salle " + day);
                    for (int i = 0; i < 7; i++) check(g.set(i, 100) == null, "pas d'exercice maison " + day);
                    int free = 0, pick = -1;
                    for (int i = 0; i < 3; i++) if (g.gymBlock(i) == null) { free++; if (pick < 0 || r.nextBoolean()) pick = i; }
                    check(free >= 1, "au moins un groupe à choisir " + day + " seed " + seed);
                    check(g.gymDone(pick) != null, "séance validée " + day);
                    check(g.gymDone(pick) == null, "une seule séance par jour");
                } else {
                    int[] m = g.missions();
                    check(m.length == 2 && m[0] != m[1], "2 missions " + day);
                    int yesterday = g.gymGroup(Game.shift(day, -1));
                    for (int i : m) {
                        check(Game.EX_GROUP[i] != yesterday, "pas le groupe de la salle d'hier " + day);
                        check(g.lock(i) == null, "mission faisable " + day);
                        g.set(i, Game.TARGET[i]);
                    }
                    for (int i = 0; i < 7; i++) if (g.lock(i) == null) g.set(i, Game.TARGET[i]);
                }
            }
            check(data.containsKey("tot_gym_0") && data.containsKey("tot_gym_1") && data.containsKey("tot_gym_2"), "les 3 groupes");
            // Chaque semaine de salle : 3 groupes différents.
            for (String monday = "2026-12-21"; monday.compareTo("2027-02-01") < 0; monday = Game.shift(monday, 7)) {
                boolean[] w = new Game(kv, Game.shift(monday, 6), r).doneThisWeek(Game.shift(monday, 6));
                check(w[0] && w[1] && w[2], "3 groupes la semaine du " + monday + " seed " + seed);
            }
        }

        // Exemple de Simon : squats le dimanche, pas de jambes le lundi.
        data.clear();
        data.put("d_squats_2026-12-27", true);
        Game mon = new Game(kv, "2026-12-28", new Random(1));
        check("Travaillé hier à la maison".equals(mon.gymBlock(Game.JAMBES)), "jambes bloquées");
        check(mon.gymBlock(Game.BRAS) == null && mon.gymBlock(Game.TRONC) == null, "bras et tronc libres");

        // Mode « défis du jour » : des missions tous les jours, jamais de salle.
        data.clear();
        Game d = new Game(kv, "2026-12-21", new Random(1));
        check(d.gym("2026-12-21") && d.missions().length == 0, "salle par défaut le lundi");
        d.setMode(Game.MODE_DAILY);
        check(!d.gym("2026-12-21") && d.missions().length == 2, "défis le lundi en mode défis");
        d.setMode(Game.MODE_GYM);
        check(d.gym("2026-12-21") && d.missions().length == 0, "retour en mode salle");

        // Séance ratée : -30 XP.
        data.clear();
        data.put("xp", 100);
        data.put("last", "2026-12-28");
        Game tue = new Game(kv, "2026-12-29", new Random(1));
        tue.process();
        check(tue.xp() == 70 && tue.penalty() == 30, "pénalité séance");
        System.out.println("OK : toutes les règles sont respectées");
    }
}
