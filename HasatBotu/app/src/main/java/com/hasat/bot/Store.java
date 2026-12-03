package com.hasat.bot;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Hesap profillerini JSON olarak saklar. */
final class Store {
    static final String[] CROPS = {"Buğday", "Mısır", "Havuç", "Soya", "Şeker kamışı"};
    static final int[] MINUTES = {2, 5, 10, 20, 30};
    static final String[] FULL_ACTIONS = {"Sat, sonra devam et", "Ekimi atla", "Bu hesabı durdur"};
    static final String[] SALES = {"Her turda satış yapma", "Her turda sat"};

    static JSONArray load(Context c) {
        try {
            return new JSONArray(c.getSharedPreferences("bot", 0).getString("accounts", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    static void save(Context c, JSONArray a) {
        c.getSharedPreferences("bot", 0).edit().putString("accounts", a.toString()).apply();
    }

    static JSONObject newAccount(int no) {
        JSONObject o = new JSONObject();
        try {
            o.put("name", "Hesap " + no).put("active", true).put("crop", 0).put("minutes", MINUTES[0])
             .put("sale", 0).put("barnCheck", true).put("barnAction", 0)
             .put("penCheck", false).put("penAction", 1).put("follower", false)
             .put("steps", new JSONObject()).put("checks", new JSONObject());
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }
}
