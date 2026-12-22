package com.fit.daily;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Les règles de l'appli, sans rien d'Android : testables sur le PC (voir test/GameTest.java). */
public class Game {

    /** Là où les données sont gardées. */
    public interface Kv {
        boolean flag(String k);
        int num(String k, int def);
        String str(String k);
        void put(String k, Object v);
    }

    public static final String[] ID = {"planche", "pompes", "chaise", "squats", "barre", "equilibre", "tractions"};
    public static final String[] NAME = {"Planche", "Pompes", "Chaise", "Squats", "Suspension", "Équilibre mur", "Tractions"};
    public static final String[] GOAL = {"1 min", "100", "1 min", "100", "1 min", "1 min", "20"};
    public static final boolean[] TIMED = {true, false, true, false, true, true, false};
    public static final int[] TARGET = {60, 100, 60, 100, 60, 60, 20};

    public static final int BRAS = 0, TRONC = 1, JAMBES = 2;
    public static final String[] GROUP = {"Bras", "Tronc", "Jambes"};
    /** Groupe travaillé par chaque exercice à la maison. */
    public static final int[] EX_GROUP = {TRONC, BRAS, JAMBES, JAMBES, BRAS, TRONC, BRAS};

    public static final int WEEK_MIN = 3, WEEK_MAX = 5;
    static final int GYM_XP = 60, GYM_PENALTY = 30, MISSION_PENALTY = 15;

    static final String[] RANK = {"Débutant", "Motivé", "Régulier", "Costaud", "Athlète",
            "Guerrier", "Spartiate", "Titan", "Légende", "Dieu du sport"};

    private final Kv kv;
    private final Random rnd;
    public final String today;

    public Game(Kv kv, String today, Random rnd) {
        this.kv = kv;
        this.today = today;
        this.rnd = rnd;
    }

    // ---------- dates ----------

    private static SimpleDateFormat fmt() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    }

    private static Calendar cal(String day) {
        Calendar c = Calendar.getInstance();
        try {
            c.setTime(fmt().parse(day));
        } catch (ParseException e) {
            throw new IllegalArgumentException(day);
        }
        c.set(Calendar.HOUR_OF_DAY, 12);
        return c;
    }

    public static String todayString() {
        return fmt().format(new Date());
    }

    public static String shift(String day, int n) {
        Calendar c = cal(day);
        c.add(Calendar.DAY_OF_YEAR, n);
        return fmt().format(c.getTime());
    }

    /** Jour de la semaine : 1 = lundi ... 7 = dimanche. */
    public static int dayOfWeek(String day) {
        return (cal(day).get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1;
    }

    static String monday(String day) {
        int dow = cal(day).get(Calendar.DAY_OF_WEEK);
        return shift(day, -((dow + 5) % 7));
    }

    // ---------- programme du jour : salle ou défis ----------

    public static final int GYM = 0, DAILY = 1;

    /** Programme choisi pour ce jour : GYM, DAILY, ou -1 si pas encore choisi. */
    public int dayMode(String day) {
        return kv.num("dm_" + day, -1);
    }

    public int mode() {
        return dayMode(today);
    }

    /** Du travail déjà enregistré aujourd'hui (on ne change plus de programme ensuite). */
    private boolean started() {
        if (gymGroup(today) >= 0) return true;
        for (int i = 0; i < ID.length; i++) if (count(i) > 0) return true;
        return false;
    }

    public boolean canChoose() {
        return !started();
    }

    /** Groupes libres pour la salle aujourd'hui. */
    public int gymFree() {
        int n = 0;
        for (int g = 0; g < 3; g++) if (gymBlock(g) == null) n++;
        return n;
    }

    /** Annule le choix du jour pour en refaire un (seulement si rien n'est commencé). */
    public void clearChoice() {
        if (!canChoose()) return;
        kv.put("dm_" + today, -1);
    }

    /** Choisit le programme du jour. Renvoie false si ce n'est pas possible. */
    public boolean choose(int mode) {
        if (!canChoose() || (mode == GYM && gymFree() == 0)) return false;
        kv.put("dm_" + today, mode);
        return true;
    }

    // ---------- salle ----------

    /** Groupe fait à la salle ce jour-là, ou -1. */
    public int gymGroup(String day) {
        return kv.num("gym_" + day, -1);
    }

    /** Séances de salle par groupe depuis le lundi de la semaine de ce jour, jusqu'à ce jour compris. */
    public int[] weekCounts(String day) {
        int[] n = new int[3];
        for (String d = monday(day); d.compareTo(day) <= 0; d = shift(d, 1)) {
            int g = gymGroup(d);
            if (g >= 0) n[g]++;
        }
        return n;
    }

    public int gymWeek(String day) {
        int[] n = weekCounts(day);
        return n[0] + n[1] + n[2];
    }

    /** Groupes travaillés à la maison (défi réussi) ce jour-là. */
    private boolean[] homeGroups(String day) {
        boolean[] used = new boolean[3];
        for (int i = 0; i < ID.length; i++)
            if (kv.flag("d_" + ID[i] + "_" + day)) used[EX_GROUP[i]] = true;
        return used;
    }

    /** Pourquoi ce groupe n'est pas proposé à la salle aujourd'hui (null = on peut le choisir). */
    public String gymBlock(int g) {
        if (gymWeek(today) >= WEEK_MAX) return WEEK_MAX + " séances faites cette semaine : repos";
        if (gymGroup(shift(today, -1)) == g) return "Fait hier, laisse-le récupérer";
        // Roulement sur la durée (pas seulement la semaine) : on ne passe pas devant les autres groupes.
        int[] n = {gymTotal(0), gymTotal(1), gymTotal(2)};
        int min = Math.min(n[0], Math.min(n[1], n[2]));
        if (n[g] > min) return "À ton tour de faire les autres groupes d'abord";
        if (homeGroups(shift(today, -1))[g]) {
            // On évite le groupe travaillé hier à la maison, sauf s'il ne reste rien d'autre.
            boolean[] home = homeGroups(shift(today, -1));
            for (int o = 0; o < 3; o++)
                if (o != g && n[o] == min && !home[o] && gymGroup(shift(today, -1)) != o) return "Travaillé hier à la maison";
        }
        return null;
    }

    // ---------- missions ----------

    /** Les 2 missions à la maison du jour. Aucune les jours de salle. */
    public int[] missions() {
        if (mode() != DAILY) return new int[0];
        String m = kv.str("m_" + today);
        if (m == null) {
            m = pick();
            kv.put("m_" + today, m);
        }
        String[] p = m.split(",");
        int[] out = new int[p.length];
        for (int i = 0; i < p.length; i++) out[i] = Integer.parseInt(p[i]);
        return out;
    }

    private String pick() {
        final String yesterday = shift(today, -1);
        List<Integer> all = new ArrayList<Integer>();
        for (int i = 0; i < ID.length; i++) all.add(i);
        Collections.shuffle(all, rnd);
        // Les exercices pas faits hier d'abord, puis les plus anciens.
        Collections.sort(all, new Comparator<Integer>() {
            public int compare(Integer a, Integer b) {
                int x = kv.flag("d_" + ID[a] + "_" + yesterday) ? 1 : 0;
                int y = kv.flag("d_" + ID[b] + "_" + yesterday) ? 1 : 0;
                if (x != y) return x - y;
                return last(a).compareTo(last(b));
            }
        });
        int gymYesterday = gymGroup(yesterday);
        List<Integer> ok = new ArrayList<Integer>();
        for (int i : all) if (EX_GROUP[i] != gymYesterday) ok.add(i);

        return ok.get(0) + "," + ok.get(1);
    }

    private String last(int i) {
        String s = kv.str("last_" + ID[i]);
        return s == null ? "" : s;
    }

    public boolean isMission(int i) {
        for (int m : missions()) if (m == i) return true;
        return false;
    }

    public int count(int i) {
        return kv.num(ID[i] + "_" + today, 0);
    }

    public boolean done(int i) {
        return count(i) >= TARGET[i];
    }

    public boolean missionsDone() {
        for (int i : missions()) if (!done(i)) return false;
        return true;
    }

    /** Pourquoi cet exercice à la maison est bloqué aujourd'hui (null = libre). */
    public String lock(int i) {
        if (mode() == GYM) return "Jour de salle";
        if (mode() < 0) return "Choisis d'abord ton programme";
        if (done(i)) return null;
        if (gymGroup(shift(today, -1)) == EX_GROUP[i]) return "En récupération (salle hier)";
        if (isMission(i)) return null;
        if (kv.flag("d_" + ID[i] + "_" + shift(today, -1))) return "En récupération (fait hier)";
        return null;
    }

    // ---------- progression ----------

    public static class Gain {
        public int xp, levelUp;
        public boolean crit, allDone, mission;
        public double mult = 1;

        public String text() {
            String s = (crit ? "⚡ COUP CRITIQUE ! " : "") + "+" + xp + " XP";
            if (mult > 1) s += "  (×" + String.format("%.1f", mult) + ")";
            if (allDone) s += "  · Missions accomplies 🎉";
            else if (!mission) s += "  · bonus";
            return s;
        }
    }

    /** Enregistre le compteur d'un exercice. Renvoie le gain d'XP s'il vient d'être réussi. */
    public Gain set(int i, int value) {
        if (lock(i) != null) return null;
        kv.put(ID[i] + "_" + today, value);
        if (value < TARGET[i]) return null;
        String key = "d_" + ID[i] + "_" + today;
        if (kv.flag(key)) return null;
        kv.put(key, true);
        kv.put("last_" + ID[i], today);
        kv.put("tot_" + ID[i], total(i) + 1);
        boolean mission = isMission(i);
        boolean all = mission && missionsDone();
        return reward((mission ? 20 : 15) + (all ? 30 : 0), mission, all);
    }

    /** Séance faite à la salle. */
    public Gain gymDone(int g) {
        if (mode() != GYM || gymGroup(today) >= 0 || gymBlock(g) != null) return null;
        kv.put("gym_" + today, g);
        kv.put("tot_gym_" + g, gymTotal(g) + 1);
        Gain gain = reward(GYM_XP, true, true);
        gain.allDone = false;
        return gain;
    }

    private Gain reward(int base, boolean mission, boolean all) {
        Gain g = new Gain();
        g.mission = mission;
        g.allDone = all;
        if (all) kv.put("all_" + today, true);
        g.mult = 1 + 0.1 * Math.min(10, streak(true));
        g.crit = rnd.nextDouble() < 0.25;
        g.xp = (int) Math.round((g.crit ? base * 2 : base) * g.mult);
        int before = level();
        kv.put("xp", xp() + g.xp);
        if (level() > before) {
            g.levelUp = level();
            kv.put("lvlup", level());
        }
        return g;
    }

    public int total(int i) {
        return kv.num("tot_" + ID[i], 0);
    }

    public int gymTotal(int g) {
        return kv.num("tot_gym_" + g, 0);
    }

    public int xp() {
        return kv.num("xp", 0);
    }

    public int level() {
        return xp() / 200 + 1;
    }

    public static String rank(int level) {
        return RANK[Math.min(RANK.length - 1, (level - 1) / 2)];
    }

    /** Jours d'affilée. Avec fromToday=false, un jour pas encore fini ne casse pas la série. */
    public int streak(boolean fromToday) {
        String d = today;
        if (!fromToday && !kv.flag("all_" + d)) d = shift(d, -1);
        int n = 0;
        while (kv.flag("all_" + d)) {
            n++;
            d = shift(d, -1);
        }
        return n;
    }

    public int penalty() {
        return today.equals(kv.str("pen_d")) ? kv.num("pen", 0) : 0;
    }

    /** Retire l'XP des missions et séances ratées depuis la dernière ouverture. */
    public void process() {
        String last = kv.str("last");
        if (last == null) {
            kv.put("last", today);
            if (kv.str("first") == null) kv.put("first", today);
            return;
        }
        if (last.compareTo(today) >= 0) return;
        String first = kv.str("first");
        if (first == null) {
            first = today;
            kv.put("first", first);
        }
        int xp = xp(), lost = 0;
        for (String d = last; d.compareTo(today) < 0; d = shift(d, 1)) {
            int cost = 0;
            if (gymGroup(d) >= 0) {
                cost = 0;
            } else if (dayMode(d) == GYM) {
                cost = GYM_PENALTY;
            } else {
                String m = kv.str("m_" + d);
                if (m == null) cost = 2 * MISSION_PENALTY;
                else for (String s : m.split(","))
                    if (!kv.flag("d_" + ID[Integer.parseInt(s)] + "_" + d)) cost += MISSION_PENALTY;
            }
            if (cal(d).get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && monday(d).compareTo(first) >= 0)
                cost += Math.max(0, WEEK_MIN - gymWeek(d)) * GYM_PENALTY;
            cost = Math.min(xp, cost);
            xp -= cost;
            lost += cost;
        }
        kv.put("xp", xp);
        kv.put("last", today);
        kv.put("pen", lost);
        kv.put("pen_d", today);
    }
}
