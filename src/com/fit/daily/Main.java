package com.fit.daily;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.os.Vibrator;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class Main extends Activity {
    private static final int BG = 0xff111114, CARD = 0xff1c1c21, DIM = 0xff8a8a93, ACC = 0xffff6a2b,
            GAIN = 0xff34d399, GOLD = 0xfffbbf24, LOSS = 0xfff87171, OFF = 0xff3a3a44, WHITE = 0xffffffff;

    private final Handler h = new Handler();
    private LinearLayout root;
    private Runnable tick;
    private boolean home = true;
    private int latest;
    private String updateUrl;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        Store.schedule(this);
        Store.refresh(this);
        route(getIntent());
        checkUpdate(false);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        route(i);
    }

    private void route(Intent i) {
        int ex = i.getIntExtra("ex", -1);
        if (ex >= 0 && ex < Game.ID.length) detail(ex);
        else home();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Store.refresh(this);
        if (home) home();
        levelUp();
    }

    @Override
    public void onBackPressed() {
        if (!home) home();
        else super.onBackPressed();
    }

    // ---------- mises à jour ----------

    private int versionCode() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private void checkUpdate(final boolean asked) {
        Updater.check(this, versionCode(), new Updater.Result() {
            public void done(int l, String url) {
                latest = l;
                updateUrl = url;
                if (asked) toast(l == 0 ? "Impossible de vérifier (pas de réseau ?)"
                        : url == null ? "Tu as la dernière version" : "Nouvelle version trouvée");
                if (url != null && home) home();
            }
        });
    }

    // ---------- accueil ----------

    private void home() {
        home = true;
        base();
        final Game g = Store.game(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        scroll.addView(list);
        root.addView(scroll);

        if (updateUrl != null) updateCard(list);
        header(list, g);
        if (g.mode() < 0) chooser(list, g);
        else {
            if (g.mode() == Game.GYM) gymDay(list, g);
            else homeDay(list, g);
            if (g.canChoose()) change(list);
        }
        week(list, g);

        TextView v = tv("Version " + versionCode() + "  ·  Vérifier les mises à jour", 12, DIM, false);
        v.setGravity(17);
        v.setPadding(0, dp(18), 0, dp(10));
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                checkUpdate(true);
            }
        });
        list.addView(v);
    }

    private void updateCard(LinearLayout list) {
        LinearLayout c = column();
        c.setBackground(rr(ACC, 20));
        c.setPadding(dp(20), dp(14), dp(20), dp(14));
        c.addView(tv("Nouvelle version disponible", 18, WHITE, true));
        c.addView(tv("Version " + latest + " · touche ici pour télécharger l'APK", 13, WHITE, false));
        c.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl)));
                } catch (Exception e) {
                    toast("Aucun navigateur trouvé");
                }
            }
        });
        addCard(list, c, 12);
    }

    private void header(LinearLayout list, Game g) {
        LinearLayout c = column();
        c.setPadding(dp(20), dp(16), dp(20), dp(16));
        c.setBackground(rr(CARD, 20));

        LinearLayout top = new LinearLayout(this);
        top.addView(tv("Niv. " + g.level() + " · " + Game.rank(g.level()), 22, ACC, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        int in = g.xp() % 200;
        top.addView(tv(in + " / 200 XP", 13, DIM, false));
        c.addView(top);
        c.addView(bar(200, in), margins(-1, dp(10), 0, 10, 0, 8));

        if (g.penalty() > 0) c.addView(tv("−" + g.penalty() + " XP : missions ratées ⚠️", 12, LOSS, false));

        int s = g.streak(false);
        String line = s > 0
                ? "🔥 " + s + " jour" + (s > 1 ? "s" : "") + " d'affilée · bonus ×"
                + String.format("%.1f", 1 + 0.1 * Math.min(10, s))
                : "Réussis ta journée pour lancer ta série 🔥";
        TextView t = tv(line + "  ·  encore " + (200 - in) + " XP pour le niveau suivant", 12, GOLD, false);
        t.setPadding(0, dp(6), 0, 0);
        c.addView(t);
        addCard(list, c, 22);
    }

    /** Première ouverture de la journée : salle ou défis ? */
    private void chooser(LinearLayout list, Game g) {
        list.addView(tv("Aujourd'hui", 14, DIM, false));
        TextView t = tv("Salle ou défis ?", 28, WHITE, true);
        t.setPadding(0, 0, 0, dp(14));
        list.addView(t);

        boolean gymOk = g.gymFree() > 0;
        LinearLayout c = row();
        LinearLayout texts = column();
        texts.addView(tv("🏋️ Salle", 22, gymOk ? WHITE : DIM, true));
        texts.addView(tv(gymOk ? "Tu choisis bras, tronc ou jambes"
                : g.gymWeek(g.today) >= Game.WEEK_MAX ? Game.WEEK_MAX + " séances faites cette semaine : repos"
                : "Aucun groupe disponible aujourd'hui",
                13, DIM, false));
        c.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        if (gymOk) {
            c.addView(pill("Choisir", ACC, WHITE));
            c.setOnClickListener(pick(Game.GYM));
        }
        addCard(list, c, 12);

        c = row();
        texts = column();
        texts.addView(tv("🎯 Défis du jour", 22, WHITE, true));
        int yesterday = g.gymGroup(Game.shift(g.today, -1));
        texts.addView(tv(yesterday >= 0
                ? "Adaptés à ta séance d'hier : pas de " + Game.GROUP[yesterday].toLowerCase()
                : "2 missions à faire à la maison", 13, DIM, false));
        c.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(pill("Choisir", ACC, WHITE));
        c.setOnClickListener(pick(Game.DAILY));
        addCard(list, c, 12);
    }

    private View.OnClickListener pick(final int mode) {
        return new View.OnClickListener() {
            public void onClick(View view) {
                Store.game(Main.this).choose(mode);
                Store.refresh(Main.this);
                home();
            }
        };
    }

    private void change(LinearLayout list) {
        TextView t = tv("↺ Changer de programme", 13, DIM, false);
        t.setGravity(17);
        t.setPadding(0, dp(14), 0, dp(4));
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                Store.game(Main.this).clearChoice();
                home();
            }
        });
        list.addView(t);
    }

    // ---------- jour de salle ----------

    private void gymDay(LinearLayout list, final Game g) {
        list.addView(tv("Salle 🏋️", 14, DIM, false));
        int done = g.gymGroup(g.today);
        if (done >= 0) {
            list.addView(tv("Séance " + Game.GROUP[done].toLowerCase() + " faite 🎉", 28, WHITE, true));
            return;
        }
        TextView t = tv("Qu'est-ce que tu bosses ?", 26, WHITE, true);
        t.setPadding(0, 0, 0, dp(14));
        list.addView(t);
        for (int i = 0; i < 3; i++) {
            final int group = i;
            final String block = g.gymBlock(i);
            LinearLayout c = row();
            LinearLayout texts = column();
            texts.addView(tv(Game.GROUP[i], 22, block == null ? WHITE : DIM, true));
            texts.addView(tv(block == null ? "Tu choisis tes exercices · " + g.gymTotal(i) + "× fait" : block,
                    13, DIM, false));
            c.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            if (block == null) {
                c.addView(pill("Choisir", ACC, WHITE));
                c.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View view) {
                        gymDetail(group);
                    }
                });
            }
            addCard(list, c, 12);
        }
    }

    private void gymDetail(final int group) {
        home = false;
        base();
        root.addView(back());
        TextView t = tv("Séance " + Game.GROUP[group].toLowerCase(), 34, WHITE, true);
        t.setPadding(0, dp(16), 0, 0);
        root.addView(t);
        root.addView(tv("Aucun exercice imposé : fais ta séance, puis valide.", 15, ACC, false));
        spacer();
        TextView ok = btn("Séance faite ✓", GAIN, BG);
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                reward(Store.game(Main.this).gymDone(group));
                home();
                levelUp();
            }
        });
        root.addView(ok, new LinearLayout.LayoutParams(-1, -2));
    }

    // ---------- jour à la maison ----------

    private void homeDay(LinearLayout list, Game g) {
        int[] missions = g.missions();
        int done = 0;
        for (int m : missions) if (g.done(m)) done++;

        list.addView(tv("Missions du jour", 14, DIM, false));
        int left = missions.length - done;
        list.addView(tv(left == 0 ? "Missions accomplies 🎉" : left + " mission" + (left > 1 ? "s" : "") + " à faire",
                28, WHITE, true));
        list.addView(bar(missions.length, done), margins(-1, dp(8), 0, 14, 0, 18));

        for (int m : missions) card(list, g, m, false);

        TextView t = tv("Bonus (optionnel, +15 XP, pas de pénalité)", 13, DIM, false);
        t.setPadding(0, dp(10), 0, dp(10));
        list.addView(t);
        for (int i = 0; i < Game.ID.length; i++)
            if (!g.isMission(i) && g.lock(i) == null) card(list, g, i, true);

        boolean title = false;
        for (int i = 0; i < Game.ID.length; i++) {
            if (g.lock(i) == null) continue;
            if (!title) {
                TextView r = tv("Au repos aujourd'hui 💤", 13, DIM, false);
                r.setPadding(0, dp(14), 0, dp(10));
                list.addView(r);
                title = true;
            }
            card(list, g, i, true);
        }
    }

    private void card(LinearLayout list, Game g, final int i, boolean bonus) {
        String lock = g.lock(i);
        boolean done = g.done(i);
        LinearLayout c = row();
        if (bonus) c.setPadding(dp(20), dp(13), dp(20), dp(13));
        LinearLayout texts = column();
        texts.addView(tv(Game.NAME[i], bonus ? 16 : 19, done || lock == null ? WHITE : DIM, true));
        String sub;
        if (lock != null) sub = lock;
        else if (done) sub = "Fait ✓  ·  " + g.total(i) + "× au total";
        else sub = (Game.TIMED[i] ? Game.GOAL[i] : g.count(i) + " / " + Game.TARGET[i])
                    + (g.total(i) > 0 ? "  ·  " + g.total(i) + "× fait" : "");
        texts.addView(tv(sub, 13, done ? GAIN : DIM, false));
        c.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        if (lock == null) {
            c.addView(pill(done ? "✓" : bonus ? "Bonus" : "Go", done ? GAIN : bonus ? OFF : ACC,
                    done ? BG : WHITE));
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View view) {
                    detail(i);
                }
            });
        }
        addCard(list, c, 12);
    }

    private void week(LinearLayout list, Game g) {
        LinearLayout c = column();
        c.setPadding(dp(20), dp(14), dp(20), dp(14));
        c.setBackground(rr(CARD, 20));
        int total = g.gymWeek(g.today);
        c.addView(tv("Salle cette semaine : " + total + " (minimum " + Game.WEEK_MIN + ", maximum " + Game.WEEK_MAX + ")",
                13, DIM, false));
        int[] n = g.weekCounts(g.today);
        String s = "";
        for (int i = 0; i < 3; i++) s += (i > 0 ? "    " : "") + Game.GROUP[i] + " " + n[i];
        c.addView(tv(s, 16, WHITE, true));
        int daysLeft = 7 - Game.dayOfWeek(g.today); // jours restants après aujourd'hui
        int missing = Game.WEEK_MIN - total;
        if (missing > 0 && g.mode() != Game.GYM) {
            int chances = daysLeft + 1;
            c.addView(tv("Il te manque " + missing + " séance" + (missing > 1 ? "s" : "") + " pour le minimum"
                    + (chances <= missing ? " : plus de repos possible !" : " (" + chances + " jours restants)"),
                    12, chances <= missing ? LOSS : GOLD, false));
        }
        list.addView(c, margins(-1, -2, 0, 14, 0, 0));
    }

    // ---------- un exercice ----------

    private void detail(int i) {
        Game g = Store.game(this);
        if (g.lock(i) != null) {
            home();
            return;
        }
        home = false;
        base();
        root.addView(back());
        TextView t = tv(Game.NAME[i], 34, WHITE, true);
        t.setPadding(0, dp(16), 0, 0);
        root.addView(t);
        boolean mission = g.isMission(i);
        root.addView(tv((Game.TIMED[i] ? "Objectif : 1 minute" : "Objectif : " + Game.TARGET[i])
                + (mission ? "  ·  🎯 mission du jour" : "  ·  bonus"), 15, mission ? ACC : DIM, false));
        if (Game.TIMED[i]) timed(i);
        else counter(i);
    }

    private void counter(final int i) {
        spacer();
        final TextView big = tv("", 96, WHITE, true);
        big.setGravity(17);
        root.addView(big, new LinearLayout.LayoutParams(-1, -2));
        final TextView sub = tv("", 16, DIM, false);
        sub.setGravity(17);
        root.addView(sub);
        spacer();

        final int target = Game.TARGET[i];
        final int[] shown = {Store.game(this).count(i)};
        final Runnable update = new Runnable() {
            public void run() {
                int n = Store.game(Main.this).count(i);
                int[] steps = {target / 4, target / 2, target * 3 / 4, target * 9 / 10};
                for (int s : steps) {
                    if (shown[0] < s && n >= s && n < target) {
                        toast(s == target / 2 ? "À mi-chemin ! 🔥"
                                : s == target * 9 / 10 ? "Plus que " + (target - s) + ", ne lâche rien !"
                                : s + " ! Continue 💪");
                        vibrate(60);
                    }
                }
                if (n >= target && shown[0] < target) {
                    big.setScaleX(1.4f);
                    big.setScaleY(1.4f);
                    big.animate().scaleX(1).scaleY(1).setDuration(400);
                }
                shown[0] = n;
                big.setText("" + n);
                big.setTextColor(n >= target ? GAIN : WHITE);
                sub.setText(n >= target ? "Bravo, c'est fait ! 🎉"
                        : n >= target * 3 / 4 ? "Dernière ligne droite, " + (target - n) + " !"
                        : n >= target / 2 ? "Plus de la moitié ! Encore " + (target - n)
                        : "Encore " + (target - n) + " — continue !");
            }
        };
        update.run();

        int[] steps = target > 20 ? new int[]{10, 20} : new int[]{5, 10};
        LinearLayout r = new LinearLayout(this);
        for (final int step : steps) {
            TextView b = btn("+" + step, CARD, WHITE);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View view) {
                    add(i, step);
                    update.run();
                }
            });
            r.addView(b, margins(0, -2, 0, 0, 10, 0));
            ((LinearLayout.LayoutParams) b.getLayoutParams()).weight = 1;
        }
        TextView minus = btn("−1", CARD, DIM);
        minus.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                add(i, -1);
                update.run();
            }
        });
        r.addView(minus, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(r, margins(-1, -2, 0, 0, 0, 12));

        TextView one = btn("+1", ACC, WHITE);
        one.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                add(i, 1);
                update.run();
                view.performHapticFeedback(1);
            }
        });
        root.addView(one, new LinearLayout.LayoutParams(-1, dp(130)));
    }

    private void add(int i, int n) {
        Game g = Store.game(this);
        reward(g.set(i, Math.max(0, Math.min(999, g.count(i) + n))));
        levelUp();
    }

    private void timed(final int i) {
        spacer();
        final TextView big = tv("", 84, WHITE, true);
        big.setGravity(17);
        root.addView(big, new LinearLayout.LayoutParams(-1, -2));
        final TextView sub = tv("", 16, DIM, false);
        sub.setGravity(17);
        root.addView(sub);
        spacer();
        final boolean done = Store.game(this).done(i);
        final TextView go = btn(done ? "Refaire" : "Démarrer", ACC, WHITE);
        root.addView(go, new LinearLayout.LayoutParams(-1, -2));
        if (done) {
            big.setText("✓");
            big.setTextColor(GAIN);
            sub.setText("Fait aujourd'hui ✓");
        } else {
            big.setText("1:00");
            sub.setText("Appuie quand tu es en position");
        }

        final long[] end = {0};
        final long[] seen = {-1};
        final boolean[] running = {false};
        tick = new Runnable() {
            public void run() {
                long left = end[0] - SystemClock.elapsedRealtime();
                if (left <= 0) {
                    running[0] = false;
                    big.setText("✓");
                    big.setTextColor(GAIN);
                    sub.setText("Terminé ! 🎉");
                    go.setText("Refaire");
                    reward(Store.game(Main.this).set(i, 60));
                    big.setScaleX(1.5f);
                    big.setScaleY(1.5f);
                    big.animate().scaleX(1).scaleY(1).setDuration(500);
                    vibrate(new long[]{0, 200, 100, 400});
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    levelUp();
                    return;
                }
                long s = (left + 999) / 1000;
                big.setText(String.format("0:%02d", s));
                if (s != seen[0]) {
                    seen[0] = s;
                    if (s <= 10) vibrate(40);
                    if (s == 30) sub.setText("Déjà la moitié ! 💪");
                    if (s == 10) sub.setText("10 secondes, tu y es presque ! 🔥");
                }
                h.postDelayed(this, 100);
            }
        };
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                if (running[0]) return;
                running[0] = true;
                end[0] = SystemClock.elapsedRealtime() + 60000;
                big.setTextColor(WHITE);
                sub.setText("Tiens bon !");
                go.setText("En cours…");
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                h.post(tick);
            }
        });
    }

    // ---------- récompenses ----------

    private void reward(Game.Gain gain) {
        if (gain != null) Toast.makeText(this, gain.text(), Toast.LENGTH_LONG).show();
        Store.refresh(this);
    }

    private void levelUp() {
        android.content.SharedPreferences p = getSharedPreferences("s", 0);
        int level = p.getInt("lvlup", 0);
        if (level <= 0) return;
        p.edit().remove("lvlup").apply();
        vibrate(new long[]{0, 100, 80, 100, 80, 300});
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("🏆 NIVEAU " + level + " !")
                .setMessage("Tu deviens " + Game.rank(level) + ".\nContinue, le prochain est tout proche.")
                .setPositiveButton("Let's go 💪", null)
                .show();
    }

    // ---------- petits outils d'affichage ----------

    @SuppressWarnings("deprecation")
    private void vibrate(long ms) {
        ((Vibrator) getSystemService("vibrator")).vibrate(ms);
    }

    @SuppressWarnings("deprecation")
    private void vibrate(long[] pattern) {
        ((Vibrator) getSystemService("vibrator")).vibrate(pattern, -1);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void base() {
        if (tick != null) h.removeCallbacks(tick);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = column();
        root.setBackgroundColor(BG);
        root.setPadding(dp(22), dp(32), dp(22), dp(22));
        setContentView(root);
    }

    private TextView back() {
        TextView t = tv("‹ Retour", 15, DIM, false);
        t.setPadding(0, 0, dp(30), dp(10));
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                home();
            }
        });
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(16);
        l.setPadding(dp(20), dp(18), dp(20), dp(18));
        l.setBackground(rr(CARD, 20));
        return l;
    }

    private TextView pill(String s, int bg, int fg) {
        TextView t = tv(s, 15, fg, true);
        t.setGravity(17);
        t.setBackground(rr(bg, 14));
        t.setPadding(dp(18), dp(10), dp(18), dp(10));
        return t;
    }

    private void addCard(LinearLayout list, View c, int bottom) {
        list.addView(c, margins(-1, -2, 0, 0, 0, bottom));
    }

    private LinearLayout.LayoutParams margins(int w, int hh, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, hh);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private ProgressBar bar(int max, int value) {
        ProgressBar p = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        p.setMax(max);
        p.setProgress(value);
        p.getProgressDrawable().setColorFilter(ACC, PorterDuff.Mode.SRC_IN);
        return p;
    }

    private void spacer() {
        root.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private TextView btn(String s, int bg, int fg) {
        TextView t = tv(s, 20, fg, true);
        t.setGravity(17);
        t.setBackground(rr(bg, 22));
        t.setPadding(0, dp(20), 0, dp(20));
        return t;
    }

    private TextView tv(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable rr(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private int dp(int v) {
        return v < 0 ? v : (int) (v * getResources().getDisplayMetrics().density);
    }
}
