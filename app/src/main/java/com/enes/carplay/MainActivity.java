// SPDX-License-Identifier: GPL-3.0-only
package com.enes.carplay;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Landscape start screen: checks the phone, then opens the separately installed DiPlay app. */
public final class MainActivity extends Activity {
    private static final String AUTO_START = "auto_start";
    private static final int COUNTDOWN_SECONDS = 3;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private LinearLayout checks;
    private TextView summary;
    private Button start;
    private DiPlay.State diPlay = DiPlay.State.MISSING;
    private String diPlayVersion = "";
    private int missing;
    private int countdown;
    private boolean autoStartPending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(buildScreen());
        // Only a fresh launch counts down, so coming back from DiPlay never throws the driver out again.
        autoStartPending = state == null && prefs.getBoolean(AUTO_START, false);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
        if (autoStartPending && missing == 0) {
            countdown = COUNTDOWN_SECONDS;
            tick();
        }
        autoStartPending = false;
    }

    @Override protected void onPause() {
        stopCountdown();
        super.onPause();
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        refresh();
    }

    // ---- Checks ----

    private void refresh() {
        checks.removeAllViews();
        missing = 0;
        readDiPlay();
        addDiPlay();
        addBluetooth();
        addWifi();
        addBattery();
        summary.setText(missing == 0 ? getString(R.string.summary_ready)
                : getString(R.string.summary_missing, missing));
        updateStartButton();
    }

    private void readDiPlay() {
        boolean installed = false;
        String cert = null;
        diPlayVersion = "";
        try {
            PackageInfo info = getPackageManager()
                    .getPackageInfo(DiPlay.PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES);
            installed = true;
            diPlayVersion = info.versionName == null ? "?" : info.versionName;
            Signature[] signers = info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
            if (signers != null && signers.length == 1) cert = sha256(signers[0].toByteArray());
        } catch (PackageManager.NameNotFoundException ignored) {
            // Not installed.
        }
        diPlay = DiPlay.state(installed, cert, diPlayVersion);
    }

    private void addDiPlay() {
        String text;
        switch (diPlay) {
            case OK: text = getString(R.string.diplay_ok, diPlayVersion); break;
            case OLD: text = getString(R.string.diplay_old, diPlayVersion); break;
            case FOREIGN: text = getString(R.string.diplay_foreign); break;
            default: text = getString(R.string.diplay_missing);
        }
        addCheck(R.string.c_diplay, text, diPlay == DiPlay.State.OK, v -> openDiPlayReleases());
    }

    @SuppressLint("MissingPermission")
    private void addBluetooth() {
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        boolean on = adapter != null && adapter.isEnabled();
        View.OnClickListener settings = v -> open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        addCheck(R.string.c_bt, getString(on ? R.string.on : R.string.off_tap), on, settings);
        if (!on) return;

        if (Build.VERSION.SDK_INT >= 31
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            addCheck(R.string.c_phone, getString(R.string.phone_perm), false,
                    v -> requestPermissions(new String[] {Manifest.permission.BLUETOOTH_CONNECT}, 1));
            return;
        }
        List<String> phones = new ArrayList<>();
        for (BluetoothDevice device : adapter.getBondedDevices()) {
            BluetoothClass type = device.getBluetoothClass();
            if (type != null && type.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE) {
                phones.add(device.getName() == null ? "?" : device.getName());
            }
        }
        addCheck(R.string.c_phone, phones.isEmpty() ? getString(R.string.phone_none)
                : getString(R.string.phone_ok, String.join(", ", phones)), !phones.isEmpty(), settings);
    }

    private void addWifi() {
        WifiManager wifi = getApplicationContext().getSystemService(WifiManager.class);
        boolean on = wifi != null && wifi.isWifiEnabled();
        boolean direct = getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT);
        int text = !on ? R.string.off_tap : !direct ? R.string.wifi_nop2p
                : !wifi.is5GHzBandSupported() ? R.string.wifi_no5 : R.string.wifi_ok;
        addCheck(R.string.c_wifi, getString(text), on, v -> open(new Intent(Settings.ACTION_WIFI_SETTINGS)));
    }

    private void addBattery() {
        if (diPlay == DiPlay.State.MISSING) {
            addCheck(R.string.c_battery, getString(R.string.battery_na), false, v -> openDiPlayReleases());
            return;
        }
        boolean free = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(DiPlay.PACKAGE);
        addCheck(R.string.c_battery, getString(free ? R.string.battery_ok : R.string.battery_bad), free,
                v -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", DiPlay.PACKAGE, null))));
    }

    // ---- Actions ----

    private void onStartTapped() {
        if (countdown > 0) stopCountdown();
        else if (diPlay == DiPlay.State.OK) launchDiPlay();
        else openDiPlayReleases();
    }

    private void launchDiPlay() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(DiPlay.PACKAGE);
        if (intent == null) openDiPlayReleases(); else open(intent);
    }

    private void openDiPlayReleases() { open(new Intent(Intent.ACTION_VIEW, Uri.parse(DiPlay.RELEASES))); }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.cannot_open, Toast.LENGTH_LONG).show();
        }
    }

    private void tick() {
        updateStartButton();
        handler.postDelayed(() -> {
            if (--countdown > 0) { tick(); return; }
            updateStartButton();
            launchDiPlay();
        }, 1000);
    }

    private void stopCountdown() {
        handler.removeCallbacksAndMessages(null);
        countdown = 0;
        updateStartButton();
    }

    private void updateStartButton() {
        start.setText(countdown > 0 ? getString(R.string.cancel_auto, countdown)
                : getString(diPlay == DiPlay.State.OK ? R.string.start : R.string.install_diplay));
    }

    private void showText(int title, String text) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(text)
                .setPositiveButton(R.string.close, null).show();
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    // ---- Views ----

    private View buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(getColor(R.color.bg));
        int edge = dp(20);
        root.setPadding(edge, edge, edge, edge);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(edge + insets.getSystemWindowInsetLeft(), edge + insets.getSystemWindowInsetTop(),
                    edge + insets.getSystemWindowInsetRight(), edge + insets.getSystemWindowInsetBottom());
            return insets;
        });

        LinearLayout left = column();
        left.setGravity(Gravity.CENTER_VERTICAL);
        left.addView(text(getString(R.string.app_name), 20, R.color.accent, true));
        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("HH:mm");
        clock.setTextSize(60);
        clock.setTextColor(getColor(R.color.text));
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        left.addView(clock);
        summary = text("", 15, R.color.muted, false);
        left.addView(summary);

        start = new Button(this);
        start.setAllCaps(false);
        start.setTextSize(20);
        start.setTypeface(Typeface.DEFAULT_BOLD);
        start.setTextColor(getColor(R.color.bg));
        start.setBackground(rounded(R.color.accent, 18));
        start.setOnClickListener(v -> onStartTapped());
        left.addView(start, margins(ViewGroup.LayoutParams.MATCH_PARENT, dp(68), 16));

        Switch auto = new Switch(this);
        auto.setText(R.string.auto_start);
        auto.setTextSize(15);
        auto.setTextColor(getColor(R.color.text));
        auto.setMinHeight(dp(48));
        auto.setChecked(prefs.getBoolean(AUTO_START, false));
        auto.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(AUTO_START, on).apply());
        left.addView(auto, margins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 8));

        LinearLayout links = new LinearLayout(this);
        links.addView(link(R.string.guide, v -> showText(R.string.guide, getString(R.string.guide_text))));
        links.addView(link(R.string.about, v -> showText(R.string.about,
                getString(R.string.about_text, versionName()))));
        left.addView(links);

        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setFillViewport(true);
        leftScroll.addView(left);
        checks = column();
        ScrollView rightScroll = new ScrollView(this);
        rightScroll.addView(checks);

        root.addView(leftScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f);
        right.setMarginStart(dp(28));
        root.addView(rightScroll, right);
        return root;
    }

    private void addCheck(int title, String detail, boolean ok, View.OnClickListener action) {
        if (!ok) missing++;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        row.setMinimumHeight(dp(60));
        row.setBackground(rounded(R.color.card, 14));
        row.setOnClickListener(action);

        TextView mark = text(ok ? "✓" : "!", 22, ok ? R.color.accent : R.color.warn, true);
        mark.setGravity(Gravity.CENTER);
        row.addView(mark, new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout words = column();
        words.addView(text(getString(title), 16, R.color.text, true));
        words.addView(text(detail, 14, R.color.muted, false));
        LinearLayout.LayoutParams fill = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        fill.setMarginStart(dp(12));
        row.addView(words, fill);
        checks.addView(row, margins(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                checks.getChildCount() == 0 ? 0 : 8));
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(getColor(color));
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private TextView link(int label, View.OnClickListener action) {
        TextView view = text(getString(label), 15, R.color.accent, false);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(48));
        view.setPadding(0, 0, dp(24), 0);
        view.setOnClickListener(action);
        return view;
    }

    private LinearLayout.LayoutParams margins(int width, int height, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.topMargin = dp(top);
        return params;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(getColor(color));
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private static String sha256(byte[] data) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) {
                hex.append(String.format(Locale.ROOT, "%02x", b));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
