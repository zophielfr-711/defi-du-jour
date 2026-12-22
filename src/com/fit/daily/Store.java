package com.fit.daily;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.util.Random;

/** Sauvegarde sur le téléphone, rappels et notifications. */
final class Store {
    private static final int GYM_NOTIF = 50;
    private static final int UPDATE = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    static Game game(Context c) {
        final SharedPreferences p = c.getSharedPreferences("s", 0);
        return new Game(new Game.Kv() {
            public boolean flag(String k) { return p.getBoolean(k, false); }
            public int num(String k, int def) { return p.getInt(k, def); }
            public String str(String k) { return p.getString(k, null); }
            public void put(String k, Object v) {
                SharedPreferences.Editor e = p.edit();
                if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
                else if (v instanceof Integer) e.putInt(k, (Integer) v);
                else e.putString(k, (String) v);
                e.apply();
            }
        }, Game.todayString(), new Random());
    }

    static void refresh(Context c) {
        Game g = game(c);
        g.process();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("rappel", "Rappels", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
        int streak = g.streak(false);
        String atStake = streak > 0 ? "🔥 Ta série de " + streak + " j est en jeu" : "Pas encore fait aujourd'hui";

        for (int i = 0; i < Game.ID.length; i++) {
            if (g.done(i) || !g.isMission(i)) {
                nm.cancel(i);
                continue;
            }
            Intent open = new Intent(c, Main.class).putExtra("ex", i);
            Intent ok = new Intent(c, Rcv.class).setAction("com.fit.daily.DONE").putExtra("ex", i);
            Notification.Builder b = builder(c)
                    .setContentTitle("Mission : " + Game.NAME[i] + " · " + Game.GOAL[i])
                    .setContentText(Game.TIMED[i] ? atStake : g.count(i) + " / " + Game.TARGET[i])
                    .setContentIntent(PendingIntent.getActivity(c, i, open, UPDATE))
                    .addAction(0, "Fait ✓", PendingIntent.getBroadcast(c, i + 100, ok, UPDATE));
            nm.notify(i, b.build());
        }

        if (g.mode() < 0 || (g.mode() == Game.GYM && g.gymGroup(g.today) < 0)) {
            Intent open = new Intent(c, Main.class);
            nm.notify(GYM_NOTIF, builder(c)
                    .setContentTitle(g.mode() < 0 ? "Salle ou défis aujourd'hui ?" : "Salle aujourd'hui : bras, tronc ou jambes ?")
                    .setContentText(atStake)
                    .setContentIntent(PendingIntent.getActivity(c, GYM_NOTIF, open, UPDATE))
                    .build());
        } else {
            nm.cancel(GYM_NOTIF);
        }
    }

    @SuppressWarnings("deprecation")
    private static Notification.Builder builder(Context c) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, "rappel")
                : new Notification.Builder(c).setPriority(Notification.PRIORITY_LOW);
        return b.setSmallIcon(android.R.drawable.ic_popup_reminder).setOngoing(true).setOnlyAlertOnce(true);
    }

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent tick = new Intent(c, Rcv.class).setAction("com.fit.daily.TICK");
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 3600000L, 3600000L,
                PendingIntent.getBroadcast(c, 0, tick, UPDATE));
    }
}
