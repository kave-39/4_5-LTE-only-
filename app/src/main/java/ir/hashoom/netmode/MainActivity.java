package ir.hashoom.netmode;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String SERVER = "https://speed.cloudflare.com";
    private static final long TEST_NANOS = 8_000_000_000L;

    private LinearLayout root;
    private TextView speedView;
    private Button speedButton;
    private volatile boolean cancelled;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(p, p, p, p);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(root);
        setContentView(scroll);

        title("حالت شبکه");
        button("انتخاب 5G / 4G / 3G / 2G", v -> confirmRadio());
        button("روش جایگزین: کد *#*#4636#*#*", v -> open(
                new Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + android.net.Uri.encode("*#*#4636#*#*")))));
        button("تنظیمات شبکه موبایل و VoLTE", v -> open(action(Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
                action(Settings.ACTION_DATA_ROAMING_SETTINGS), action(Settings.ACTION_WIRELESS_SETTINGS)));

        title("تنظیمات پیشرفته");
        button("APN (نقطه دسترسی)", v -> open(action(Settings.ACTION_APN_SETTINGS)));
        button("رومینگ داده", v -> open(action(Settings.ACTION_DATA_ROAMING_SETTINGS)));
        button("منوی تست گوشی", v -> open(component("com.android.settings", "com.android.settings.TestingSettings"),
                component("com.android.settings", "com.android.settings.Settings$TestingSettingsActivity")));

        title("تست سرعت");
        speedView = text("هر بار تست، بسته به سرعت شما، حجم قابل توجهی اینترنت مصرف می‌کند.");
        speedButton = button("شروع تست سرعت", v -> startSpeedTest());

        title("اطلاعات");
        button("سیم‌کارت و گوشی", v -> showInfo());
        button("تاریخچه اعلان‌ها", v -> open(action("android.settings.NOTIFICATION_HISTORY"),
                component("com.android.settings", "com.android.settings.Settings$NotificationStationActivity"),
                component("com.android.settings", "com.android.settings.notification.NotificationStation")));
        button("مصرف باتری", v -> open(action(Intent.ACTION_POWER_USAGE_SUMMARY),
                action(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        button("وای‌فای", v -> open(action(Settings.ACTION_WIFI_SETTINGS)));
        button("آمار استفاده از برنامه‌ها", v -> open(
                component("com.android.settings", "com.android.settings.Settings$UsageStatsActivity"),
                component("com.android.settings", "com.android.settings.UsageStatsActivity"),
                action(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
    }

    @Override
    protected void onDestroy() {
        cancelled = true;
        super.onDestroy();
    }

    private void title(String s) {
        TextView t = text(s);
        t.setTextSize(20);
        t.setPadding(0, 32, 0, 8);
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        root.addView(t);
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        root.addView(b);
        return b;
    }

    private static Intent action(String a) {
        return new Intent(a);
    }

    private static Intent component(String pkg, String cls) {
        return new Intent(Intent.ACTION_MAIN).setClassName(pkg, cls);
    }

    /** Tries each screen in order; vendors remove or lock different ones. */
    private boolean open(Intent... intents) {
        for (Intent i : intents) {
            try {
                startActivity(i);
                return true;
            } catch (RuntimeException ignored) {
                // not found or not exported on this device
            }
        }
        message("در دسترس نیست", "سازنده گوشی شما این صفحه را بسته است.");
        return false;
    }

    private void confirmRadio() {
        new AlertDialog.Builder(this)
                .setTitle("راهنما")
                .setMessage("در صفحه بعد، از فهرست Preferred network type یکی را انتخاب کنید:\n\n"
                        + "NR only = فقط 5G\nLTE only = فقط 4G\nWCDMA only = فقط 3G\nGSM only = فقط 2G\n\n"
                        + "در حالت «فقط 4G» اگر VoLTE فعال نباشد تماس نمی‌گیرید و دریافت نمی‌کنید. "
                        + "برای برگشت، گزینه‌ای مثل NR/LTE/GSM/WCDMA را انتخاب کنید.\n\n"
                        + "اگر صفحه باز نشد، در شماره‌گیر گوشی *#*#4636#*#* را بگیرید.")
                .setPositiveButton("ادامه", (d, w) -> open(
                        component("com.android.phone", "com.android.phone.settings.RadioInfo"),
                        component("com.android.settings", "com.android.settings.RadioInfo"),
                        component("com.android.settings", "com.android.settings.Settings$RadioInfoActivity"),
                        component("com.samsung.android.app.telephonyui",
                                "com.samsung.android.app.telephonyui.hiddennetworksetting.MainActivity"),
                        component("com.android.settings", "com.android.settings.TestingSettings")))
                .setNegativeButton("انصراف", null)
                .show();
    }

    private void message(String title, String body) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(body)
                .setPositiveButton("باشه", null).show();
    }

    private void showInfo() {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1);
            return;
        }
        StringBuilder s = new StringBuilder();
        s.append("گوشی: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append("\nاندروید: ").append(Build.VERSION.RELEASE);
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
            List<SubscriptionInfo> sims = ((SubscriptionManager) getSystemService(TELEPHONY_SUBSCRIPTION_SERVICE))
                    .getActiveSubscriptionInfoList();
            if (sims == null || sims.isEmpty()) {
                s.append("\n\nسیم‌کارتی پیدا نشد.");
            } else {
                for (SubscriptionInfo sim : sims) {
                    TelephonyManager t = Build.VERSION.SDK_INT >= 24
                            ? tm.createForSubscriptionId(sim.getSubscriptionId()) : tm;
                    s.append("\n\nسیم ").append(sim.getSimSlotIndex() + 1)
                            .append(": ").append(sim.getDisplayName())
                            .append("\nاپراتور: ").append(t.getNetworkOperatorName())
                            .append("\nکد شبکه: ").append(t.getNetworkOperator())
                            .append("\nکشور: ").append(t.getSimCountryIso())
                            .append("\nنوع شبکه داده: ").append(generation(t.getDataNetworkType()))
                            .append("\nرومینگ: ").append(t.isNetworkRoaming() ? "بله" : "خیر");
                    if (Build.VERSION.SDK_INT >= 28 && t.getSignalStrength() != null) {
                        s.append("\nقدرت سیگنال (۰ تا ۴): ").append(t.getSignalStrength().getLevel());
                    }
                }
            }
        } catch (RuntimeException e) {
            s.append("\n\nاطلاعات سیم‌کارت روی این گوشی قابل خواندن نیست.");
        }
        message("اطلاعات", s.toString());
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) showInfo();
    }

    private static String generation(int type) {
        switch (type) {
            case 20: return "5G";
            case 13: return "4G (LTE)";
            case 3: case 5: case 6: case 8: case 9: case 10: case 12: case 14: case 15: case 17: return "3G";
            case 1: case 2: case 4: case 7: case 11: case 16: return "2G";
            default: return "نامشخص";
        }
    }

    private void startSpeedTest() {
        speedButton.setEnabled(false);
        new Thread(() -> {
            try {
                show("در حال اندازه‌گیری پینگ…");
                long ping = Long.MAX_VALUE;
                for (int i = 0; i < 4; i++) {
                    long start = System.nanoTime();
                    download(0);
                    ping = Math.min(ping, (System.nanoTime() - start) / 1_000_000);
                }
                show("پینگ: " + ping + " ms\nدر حال تست دانلود…");
                String down = measure(false);
                show("پینگ: " + ping + " ms\nدانلود: " + down + "\nدر حال تست آپلود…");
                String up = measure(true);
                show("پینگ: " + ping + " ms\nدانلود: " + down + "\nآپلود: " + up);
            } catch (Exception e) {
                show("تست انجام نشد. اتصال اینترنت را بررسی کنید.");
            }
            runOnUiThread(() -> speedButton.setEnabled(true));
        }).start();
    }

    private void show(String s) {
        runOnUiThread(() -> speedView.setText(s));
    }

    private String measure(boolean upload) throws Exception {
        long start = System.nanoTime();
        long bytes = 0;
        while (!cancelled && System.nanoTime() - start < TEST_NANOS) {
            bytes += upload ? upload(start) : download(10_000_000, start);
        }
        double seconds = (System.nanoTime() - start) / 1e9;
        return String.format(Locale.US, "%.2f Mbps", bytes * 8 / seconds / 1e6);
    }

    private long download(int size) throws Exception {
        return download(size, System.nanoTime());
    }

    private long download(int size, long testStart) throws Exception {
        HttpURLConnection c = connect("/__down?bytes=" + size);
        long total = 0;
        byte[] buffer = new byte[16384];
        try (InputStream in = c.getInputStream()) {
            int n;
            while (!cancelled && System.nanoTime() - testStart < TEST_NANOS && (n = in.read(buffer)) != -1) {
                total += n;
            }
        } finally {
            c.disconnect();
        }
        return total;
    }

    /** Small chunks, each confirmed by the server, so slow links are not overstated. */
    private long upload(long testStart) throws Exception {
        byte[] chunk = new byte[256 * 1024];
        HttpURLConnection c = connect("/__up");
        c.setDoOutput(true);
        c.setFixedLengthStreamingMode(chunk.length);
        try {
            try (OutputStream out = c.getOutputStream()) {
                out.write(chunk);
            }
            if (c.getResponseCode() >= 300) throw new java.io.IOException("upload failed");
        } finally {
            c.disconnect();
        }
        return chunk.length;
    }

    private HttpURLConnection connect(String path) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(SERVER + path).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        c.setUseCaches(false);
        return c;
    }
}
