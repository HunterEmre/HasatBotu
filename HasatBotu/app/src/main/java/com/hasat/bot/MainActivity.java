package com.hasat.bot;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private JSONArray accounts;
    private int current = 0;
    private LinearLayout root;

    @Override protected void onResume() {
        super.onResume();
        accounts = Store.load(this);
        if (accounts.length() == 0) {
            accounts.put(Store.newAccount(1));
            Store.save(this, accounts);
        }
        draw();
    }

    private void draw() {
        current = Math.max(0, Math.min(current, accounts.length() - 1));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        title("🌾 Hasat Botu");
        button("1) Erişilebilirlik iznini aç", () ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        String[] names = new String[accounts.length()];
        for (int i = 0; i < names.length; i++) names[i] = accounts.optJSONObject(i).optString("name");
        title("Hesap");
        spinner(names, current, i -> { if (i != current) { current = i; draw(); } });
        button("Yeni hesap ekle", () -> {
            accounts.put(Store.newAccount(accounts.length() + 1));
            current = accounts.length() - 1;
            persist();
            draw();
        });
        button("Bu hesabı sil", () -> new AlertDialog.Builder(this)
                .setMessage("Hesap ve kayıtlı hareketleri silinsin mi?")
                .setPositiveButton("Sil", (d, w) -> { accounts.remove(current); persist(); onResume(); })
                .setNegativeButton("Vazgeç", null).show());

        JSONObject a = accounts.optJSONObject(current);
        text(a, "name", "Hesap adı", false);
        check(a, "active", "Hesap aktif");

        title("Ekilecek ürün");
        spinner(Store.CROPS, a.optInt("crop"), i -> {
            if (i != a.optInt("crop")) {
                put(a, "crop", i);
                put(a, "minutes", Store.MINUTES[i]);
                draw();
            }
        });
        text(a, "minutes", "Büyüme süresi (dakika)", true);

        title("Satış tipi");
        spinner(Store.SALES, a.optInt("sale"), i -> put(a, "sale", i));

        title("Ambar");
        check(a, "barnCheck", "Ambar dolu kontrolü");
        spinner(Store.FULL_ACTIONS, a.optInt("barnAction"), i -> put(a, "barnAction", i));
        title("Ağıl");
        check(a, "penCheck", "Ağıl dolu kontrolü");
        spinner(Store.FULL_ACTIONS, a.optInt("penAction"), i -> put(a, "penAction", i));
        title("Takipçi");
        check(a, "follower", "Takipçi işlemini çalıştır");

        title("Oyunun içinde");
        TextView help = new TextView(this);
        help.setText("İzni açınca ekranda 🌾 düğmesi çıkar. Hay Day'i aç, 🌾 > hesabı seç > hareketleri kaydet > Başlat.");
        root.addView(help);
    }

    private void persist() { Store.save(this, accounts); }

    private void put(JSONObject o, String k, Object v) {
        try { o.put(k, v); } catch (JSONException e) { throw new IllegalStateException(e); }
        persist();
    }

    private void title(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(18);
        t.setPadding(0, 24, 0, 8);
        root.addView(t);
    }

    private void button(String s, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setOnClickListener(v -> r.run());
        root.addView(b);
    }

    private void check(JSONObject o, String key, String label) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setChecked(o.optBoolean(key));
        c.setOnCheckedChangeListener((v, on) -> put(o, key, on));
        root.addView(c);
    }

    private void text(JSONObject o, String key, String label, boolean number) {
        title(label);
        EditText e = new EditText(this);
        e.setSingleLine();
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(o.optString(key));
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { put(o, key, s.toString()); }
        });
        root.addView(e);
    }

    private void spinner(String[] items, int selected, Consumer<Integer> onPick) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        s.setSelection(selected);
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { onPick.accept(pos); }
            public void onNothingSelected(AdapterView<?> p) {}
        });
        root.addView(s);
    }
}
