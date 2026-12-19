package com.fit.daily;

import android.app.Activity;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** Regarde sur GitHub s'il existe une version plus récente (tag « vN » de la dernière Release). */
final class Updater {
    static final String REPO = "zophielfr-711/defi-du-jour";

    interface Result {
        /** latest = 0 si la vérification a échoué ; url = null s'il n'y a rien de neuf. */
        void done(int latest, String url);
    }

    static void check(final Activity a, final int current, final Result result) {
        new Thread(new Runnable() {
            public void run() {
                int latest = 0;
                String url = null;
                try {
                    HttpURLConnection c = (HttpURLConnection)
                            new URL("https://api.github.com/repos/" + REPO + "/releases/latest").openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    c.setRequestProperty("User-Agent", "defi-du-jour");
                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                    StringBuilder s = new StringBuilder();
                    for (String line; (line = r.readLine()) != null; ) s.append(line);
                    r.close();
                    JSONObject j = new JSONObject(s.toString());
                    latest = Integer.parseInt(j.getString("tag_name").replace("v", ""));
                    JSONArray assets = j.getJSONArray("assets");
                    for (int i = 0; i < assets.length() && latest > current; i++) {
                        String u = assets.getJSONObject(i).getString("browser_download_url");
                        if (u.startsWith("https://github.com/" + REPO + "/") && u.endsWith(".apk")) url = u;
                    }
                } catch (Exception e) {
                    latest = 0;
                }
                final int l = latest;
                final String u = url;
                a.runOnUiThread(new Runnable() {
                    public void run() {
                        result.done(l, u);
                    }
                });
            }
        }).start();
    }
}
