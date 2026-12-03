package com.hasat.bot;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class BotService extends AccessibilityService {
    private static final String GAME = "com.supercell.hayday";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private Button fab;
    private View menu, layer, bar;
    private volatile Thread worker;

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        fab = button("🌾", () -> {
            if (worker != null) stopBot("Bot durduruldu");
            else if (layer == null) showAccounts();
        });
        wm.addView(fab, params(-2, -2, Gravity.TOP | Gravity.END));
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() { stopBot("Servis kesildi"); }

    @Override public void onDestroy() {
        stopBot("Servis kapandı");
        closeMenu();
        endRecording();
        if (fab != null) wm.removeView(fab);
        super.onDestroy();
    }

    // ---------- Menü ----------

    private void showAccounts() {
        if (menu != null) { closeMenu(); return; }
        JSONArray all = Store.load(this);
        LinearLayout l = list();
        l.addView(button("▶ BAŞLAT (aktif hesaplar)", () -> { closeMenu(); startBot(); }));
        for (int i = 0; i < all.length(); i++) {
            int idx = i;
            l.addView(button("Kayıt: " + all.optJSONObject(i).optString("name"), () -> showRecordMenu(idx)));
        }
        l.addView(button("Kapat", this::closeMenu));
        openMenu(l);
    }

    private void showRecordMenu(int idx) {
        closeMenu();
        JSONObject a = Store.load(this).optJSONObject(idx);
        String plant = "plant" + a.optInt("crop");
        String[][] items = {
            {"switch", "Bu hesaba geçiş"}, {"harvest", "Hasat"},
            {plant, "Ekim (" + Store.CROPS[a.optInt("crop")] + ")"},
            {"sell", "Satış"}, {"follower", "Takipçi işlemi"},
            {"barnClose", "Ambar dolu penceresini kapat"}, {"penClose", "Ağıl dolu penceresini kapat"}};
        LinearLayout l = list();
        for (String[] it : items) {
            boolean done = a.optJSONObject("steps").has(it[0]);
            l.addView(button((done ? "✔ " : "○ ") + it[1], () -> { closeMenu(); record(idx, it[0]); }));
        }
        String[][] checks = {{"barn", "Ambar dolu işareti"}, {"pen", "Ağıl dolu işareti"}};
        for (String[] it : checks) {
            boolean done = a.optJSONObject("checks").has(it[0]);
            l.addView(button((done ? "✔ " : "○ ") + it[1] + " (pencere açıkken)",
                    () -> { closeMenu(); pickCheck(idx, it[0]); }));
        }
        l.addView(button("Kapat", this::closeMenu));
        openMenu(l);
    }

    // ---------- Kayıt ----------

    private void record(int idx, String key) {
        JSONArray steps = new JSONArray();
        long[] last = {SystemClock.uptimeMillis()};
        capture(g -> {
            long now = SystemClock.uptimeMillis();
            try {
                long wait = now - last[0] - g.optLong("duration");
                g.put("wait", Math.max(800, Math.min(wait, 15000)));
            } catch (JSONException e) { throw new IllegalStateException(e); }
            steps.put(g);
            // Dokunuşu oyuna ilet, sonra yeni hareket için katmanı geri getir.
            layer.setVisibility(View.GONE);
            ui.postDelayed(() -> dispatch(g, () -> ui.post(() -> {
                last[0] = SystemClock.uptimeMillis();
                if (layer != null) layer.setVisibility(View.VISIBLE);
            })), 150);
        });
        LinearLayout l = new LinearLayout(this);
        l.addView(button("💾 Kaydet", () -> {
            endRecording();
            JSONArray all = Store.load(this);
            try {
                JSONObject s = all.getJSONObject(idx).getJSONObject("steps");
                if (steps.length() == 0) s.remove(key); else s.put(key, steps);
            } catch (JSONException e) { throw new IllegalStateException(e); }
            Store.save(this, all);
            toast(steps.length() + " hareket kaydedildi");
        }));
        l.addView(button("✖ İptal", this::endRecording));
        showBar(l);
    }

    private void pickCheck(int idx, String key) {
        capture(g -> {
            JSONArray p = g.optJSONArray("points");
            int x = p.optJSONArray(0).optInt(0), y = p.optJSONArray(0).optInt(1);
            endRecording();
            fab.setVisibility(View.INVISIBLE);
            ui.postDelayed(() -> screenshot(bmp -> ui.post(() -> {
                fab.setVisibility(View.VISIBLE);
                if (bmp == null || x >= bmp.getWidth() || y >= bmp.getHeight()) {
                    toast("Ekran okunamadı, tekrar dene");
                    return;
                }
                JSONArray all = Store.load(this);
                try {
                    all.getJSONObject(idx).getJSONObject("checks")
                       .put(key, new JSONObject().put("x", x).put("y", y).put("color", bmp.getPixel(x, y)));
                } catch (JSONException e) { throw new IllegalStateException(e); }
                Store.save(this, all);
                toast("İşaret kaydedildi");
            })), 500);
        });
        LinearLayout l = new LinearLayout(this);
        l.addView(button("✖ İptal", this::endRecording));
        showBar(l);
        toast("Dolu penceresinde sabit, belirgin renkli bir noktaya dokun");
    }

    private void capture(Consumer<JSONObject> done) {
        endRecording();
        View v = new View(this);
        v.setBackgroundColor(0x22FF9800);
        JSONArray points = new JSONArray();
        long[] down = {0};
        v.setOnTouchListener((view, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                while (points.length() > 0) points.remove(0);
                down[0] = e.getEventTime();
            }
            points.put(new JSONArray().put(Math.max(0, (int) e.getRawX())).put(Math.max(0, (int) e.getRawY())));
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                try {
                    long d = Math.max(60, Math.min(e.getEventTime() - down[0], 20000));
                    done.accept(new JSONObject().put("duration", d)
                            .put("points", new JSONArray(points.toString())));
                } catch (JSONException x) { throw new IllegalStateException(x); }
            }
            return true;
        });
        layer = v;
        wm.addView(v, params(-1, -1, Gravity.TOP | Gravity.START));
        fab.setVisibility(View.INVISIBLE);
    }

    private void showBar(View v) {
        bar = v;
        wm.addView(v, params(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
    }

    private void endRecording() {
        if (layer != null) { wm.removeView(layer); layer = null; }
        if (bar != null) { wm.removeView(bar); bar = null; }
        if (fab != null) fab.setVisibility(View.VISIBLE);
    }

    // ---------- Bot ----------

    private void startBot() {
        if (worker != null) return;
        fab.setText("⏹");
        worker = new Thread(() -> {
            String reason = "Bot bitti";
            try { loop(); }
            catch (InterruptedException e) { return; }
            catch (Exception e) { reason = "Durdu: " + e.getMessage(); }
            String r = reason;
            Thread me = Thread.currentThread();
            ui.post(() -> { if (worker == me) stopBot(r); });
        });
        worker.start();
    }

    private void stopBot(String why) {
        Thread t = worker;
        worker = null;
        if (t != null) { t.interrupt(); toast(why); }
        if (fab != null) fab.setText("🌾");
    }

    private void loop() throws Exception {
        JSONArray all = Store.load(this);
        Map<Integer, Long> due = new HashMap<>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject a = all.getJSONObject(i);
            if (!a.optBoolean("active")) continue;
            validate(a);
            due.put(i, 0L);
        }
        if (due.isEmpty()) throw new Exception("Aktif hesap yok");
        if (due.size() > 1)
            for (int i : due.keySet())
                need(all.getJSONObject(i), "switch");
        int loaded = -1;
        while (!due.isEmpty()) {
            int next = -1;
            for (int i : due.keySet()) if (next < 0 || due.get(i) < due.get(next)) next = i;
            long wait = due.get(next) - SystemClock.elapsedRealtime();
            if (wait > 0) Thread.sleep(wait);
            JSONObject a = all.getJSONObject(next);
            if (due.size() > 1 && loaded != next) {
                play(a, "switch");
                Thread.sleep(15000); // çiftliğin yüklenmesi
            }
            loaded = next;
            if (runAccount(a)) {
                long min = Math.max(1, a.optLong("minutes", 2));
                due.put(next, SystemClock.elapsedRealtime() + min * 60_000 + 5000);
            } else {
                due.remove(next);
            }
        }
    }

    private void validate(JSONObject a) throws Exception {
        need(a, "harvest");
        need(a, "plant" + a.optInt("crop"));
        if (a.optBoolean("follower")) need(a, "follower");
        if (a.optInt("sale") != 0) need(a, "sell");
        for (String k : new String[]{"barn", "pen"}) {
            if (!a.optBoolean(k + "Check")) continue;
            if (!a.getJSONObject("checks").has(k))
                throw new Exception(a.optString("name") + ": dolu işareti eksik (" + k + ")");
            need(a, k + "Close");
            if (a.optInt(k + "Action") == 0) need(a, "sell");
        }
    }

    private void need(JSONObject a, String key) throws Exception {
        if (!a.getJSONObject("steps").has(key))
            throw new Exception(a.optString("name") + ": kayıt eksik (" + key + ")");
    }

    /** false dönerse hesap sıradan çıkarılır. */
    private boolean runAccount(JSONObject a) throws Exception {
        play(a, "harvest");
        int r = checkStorage(a);
        if (r == 2) return false;
        if (r == 0) {
            play(a, "plant" + a.optInt("crop"));
            if (checkStorage(a) == 2) return false;
        }
        if (a.optInt("sale") == 1) play(a, "sell");
        if (a.optBoolean("follower")) play(a, "follower");
        return true;
    }

    /** 0: devam, 1: ekimi atla, 2: hesabı durdur */
    private int checkStorage(JSONObject a) throws Exception {
        int result = 0;
        for (String k : new String[]{"barn", "pen"}) {
            if (!a.optBoolean(k + "Check") || !isShown(a.getJSONObject("checks").getJSONObject(k))) continue;
            play(a, k + "Close");
            int action = a.optInt(k + "Action");
            if (action == 0) {
                play(a, "sell");
            } else {
                result = Math.max(result, action);
            }
        }
        return result;
    }

    private boolean isShown(JSONObject c) throws Exception {
        Thread.sleep(1500);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Bitmap> ref = new AtomicReference<>();
        ui.post(() -> {
            fab.setVisibility(View.INVISIBLE);
            ui.postDelayed(() -> screenshot(b -> {
                ref.set(b);
                ui.post(() -> fab.setVisibility(View.VISIBLE));
                latch.countDown();
            }), 200);
        });
        if (!latch.await(5, TimeUnit.SECONDS) || ref.get() == null) throw new Exception("Ekran okunamadı");
        Bitmap b = ref.get();
        int x = c.getInt("x"), y = c.getInt("y"), want = c.getInt("color");
        if (x >= b.getWidth() || y >= b.getHeight()) throw new Exception("Çözünürlük değişmiş, yeniden kaydet");
        int got = b.getPixel(x, y);
        return Math.abs(Color.red(got) - Color.red(want)) < 20
                && Math.abs(Color.green(got) - Color.green(want)) < 20
                && Math.abs(Color.blue(got) - Color.blue(want)) < 20;
    }

    private void play(JSONObject a, String key) throws Exception {
        JSONArray steps = a.getJSONObject("steps").getJSONArray(key);
        for (int i = 0; i < steps.length(); i++) {
            JSONObject g = steps.getJSONObject(i);
            Thread.sleep(g.optLong("wait", 1000));
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && root.getPackageName() != null && !GAME.contentEquals(root.getPackageName()))
                throw new Exception("Hay Day ekranda değil");
            CountDownLatch latch = new CountDownLatch(1);
            ui.post(() -> {
                if (worker != null) dispatch(g, latch::countDown);
            });
            if (!latch.await(g.optLong("duration") + 5000, TimeUnit.MILLISECONDS))
                throw new Exception("Dokunma gönderilemedi");
        }
    }

    private void dispatch(JSONObject g, Runnable after) {
        JSONArray p = g.optJSONArray("points");
        Path path = new Path();
        path.moveTo(p.optJSONArray(0).optInt(0), p.optJSONArray(0).optInt(1));
        for (int i = 1; i < p.length(); i++)
            path.lineTo(p.optJSONArray(i).optInt(0), p.optJSONArray(i).optInt(1));
        GestureDescription d = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, g.optLong("duration", 60)))
                .build();
        boolean ok = dispatchGesture(d, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription x) { after.run(); }
            @Override public void onCancelled(GestureDescription x) { after.run(); }
        }, null);
        if (!ok) after.run();
    }

    private void screenshot(Consumer<Bitmap> done) {
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult r) {
                Bitmap hw = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
                Bitmap copy = hw == null ? null : hw.copy(Bitmap.Config.ARGB_8888, false);
                r.getHardwareBuffer().close();
                done.accept(copy);
            }
            @Override public void onFailure(int code) { done.accept(null); }
        });
    }

    // ---------- Yardımcılar ----------

    private WindowManager.LayoutParams params(int w, int h, int gravity) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = gravity;
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        return p;
    }

    private Button button(String s, Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        return b;
    }

    private LinearLayout list() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackgroundColor(0xEEFFFFFF);
        return l;
    }

    private void openMenu(View content) {
        closeMenu();
        ScrollView s = new ScrollView(this);
        s.addView(content);
        menu = s;
        wm.addView(s, params(-2, -2, Gravity.CENTER));
    }

    private void closeMenu() {
        if (menu != null) { wm.removeView(menu); menu = null; }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
