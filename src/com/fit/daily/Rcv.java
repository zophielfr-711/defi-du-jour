package com.fit.daily;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Rappel toutes les heures, redémarrage du téléphone, bouton « Fait » des notifications. */
public class Rcv extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if ("com.fit.daily.DONE".equals(i.getAction())) {
            int ex = i.getIntExtra("ex", 0);
            Store.game(c).set(ex, Game.TARGET[ex]);
        } else {
            Store.schedule(c);
        }
        Store.refresh(c);
    }
}
