package com.freemytv.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.List;

public class MainActivity extends Activity {

    private WebView web;
    private boolean longFired = false;   // OK/Center long-press already dispatched?

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setBackgroundColor(0xFF000000);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) js("window.onLauncherResume && onLauncherResume()");
    }

    private void hideBars() {
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    private void js(final String code) {
        if (web != null) {
            web.post(new Runnable() {
                public void run() {
                    web.evaluateJavascript(code, null);
                }
            });
        }
    }

    // Intercept remote keys here (before the WebView can swallow them).
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        int action = event.getAction();
        switch (code) {
            // D-pad arrows: act on DOWN (so auto-repeat works while held).
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (action == KeyEvent.ACTION_DOWN) {
                    switch (code) {
                        case KeyEvent.KEYCODE_DPAD_LEFT:  js("window.navKey&&navKey('left')");  break;
                        case KeyEvent.KEYCODE_DPAD_RIGHT: js("window.navKey&&navKey('right')"); break;
                        case KeyEvent.KEYCODE_DPAD_UP:    js("window.navKey&&navKey('up')");    break;
                        case KeyEvent.KEYCODE_DPAD_DOWN:  js("window.navKey&&navKey('down')");  break;
                    }
                }
                return true;
            // OK/Center: short press = open, long press (hold) = rearrange.
            // Long press is detected from the system long-press flag, from key
            // auto-repeat while held, or from the press duration on release -
            // so it works both on a real remote and via `input keyevent`.
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (action == KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) longFired = false;
                    boolean lp = (event.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0
                               || event.getRepeatCount() >= 1;
                    if (lp && !longFired) { longFired = true; js("window.navKey&&navKey('longpress')"); }
                } else if (action == KeyEvent.ACTION_UP) {
                    if (!longFired) {
                        long held = event.getEventTime() - event.getDownTime();
                        js(held >= 450 ? "window.navKey&&navKey('longpress')"
                                       : "window.navKey&&navKey('enter')");
                    }
                    longFired = false;
                }
                return true;
            // Back: let the page handle it (close picker / cancel move); never leaves launcher.
            case KeyEvent.KEYCODE_BACK:
                if (action == KeyEvent.ACTION_DOWN) js("window.navKey&&navKey('back')");
                return true;
            default:
                return super.dispatchKeyEvent(event);
        }
    }

    public class Bridge {

        @JavascriptInterface
        public String listApps() {
            PackageManager pm = getPackageManager();
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> apps = pm.queryIntentActivities(i, 0);
            JSONArray arr = new JSONArray();
            String self = getPackageName();
            for (ResolveInfo ri : apps) {
                String pkg = ri.activityInfo.packageName;
                if (pkg == null) continue;
                if (pkg.equals(self)) continue;
                // Hide other launchers / home screens so we don't offer a way out.
                if (pkg.equals("com.tvlauncher")) continue;
                if (pkg.equals("com.swe.dgbluancher")) continue;
                if (pkg.contains("dreams") || pkg.endsWith(".daydream")) continue;
                try {
                    boolean sys = false;
                    try {
                        sys = (ri.activityInfo.applicationInfo.flags
                                & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0;
                    } catch (Exception ignore) { }
                    JSONObject o = new JSONObject();
                    o.put("pkg", pkg);
                    o.put("label", ri.loadLabel(pm).toString());
                    o.put("sys", sys);
                    arr.put(o);
                } catch (Exception ex) {
                    // skip
                }
            }
            return arr.toString();
        }

        @JavascriptInterface
        public String getIcon(String pkg) {
            try {
                PackageManager pm = getPackageManager();
                Drawable d = pm.getApplicationIcon(pkg);
                int w = d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() : 108;
                int h = d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() : 108;
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                d.setBounds(0, 0, w, h);
                d.draw(c);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.PNG, 100, bos);
                return "data:image/png;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
            } catch (Exception ex) {
                return "";
            }
        }

        @JavascriptInterface
        public String getLabel(String pkg) {
            try {
                PackageManager pm = getPackageManager();
                android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                return pm.getApplicationLabel(ai).toString();
            } catch (Exception ex) {
                return "";
            }
        }

        @JavascriptInterface
        public void launchApp(String pkg) {
            try {
                PackageManager pm = getPackageManager();
                Intent i = pm.getLaunchIntentForPackage(pkg);
                if (i == null) i = pm.getLeanbackLaunchIntentForPackage(pkg);
                if (i == null) {
                    // Fallback: some apps (e.g. certain TV apps) don't advertise a
                    // LAUNCHER/LEANBACK category but still have a MAIN activity.
                    Intent main = new Intent(Intent.ACTION_MAIN);
                    main.setPackage(pkg);
                    List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
                    if (ris != null && !ris.isEmpty()) {
                        i = new Intent(Intent.ACTION_MAIN);
                        i.setClassName(pkg, ris.get(0).activityInfo.name);
                    }
                }
                if (i != null) {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }
            } catch (Exception ex) {
                // ignore
            }
        }

        @JavascriptInterface
        public void openSettings() {
            // Prefer the proper Android TV settings panel (the clean "normal OS"
            // Settings: Network, Accounts, Apps, Device Preferences, ...). Some
            // boxes resolve the generic ACTION_SETTINGS to a phone-style settings
            // app instead, so launch the TV one explicitly when it exists.
            try {
                Intent tv = new Intent(Intent.ACTION_MAIN);
                tv.setClassName("com.android.tv.settings", "com.android.tv.settings.MainSettings");
                tv.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (getPackageManager().resolveActivity(tv, 0) != null) {
                    startActivity(tv);
                    return;
                }
            } catch (Exception ignore) { }
            // Fallback: whatever the system treats as the default Settings.
            try {
                Intent i = new Intent(Settings.ACTION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception ex) {
                // ignore
            }
        }

        // Close background apps and free RAM. Returns MB of RAM freed (>=0).
        // A normal app can only clear OTHER apps' BACKGROUND processes (not the
        // foreground app or persistent system services) - that's the standard
        // "task killer / RAM boost" behaviour and needs no root.
        @JavascriptInterface
        public int cleanRam() {
            try {
                ActivityManager am =
                        (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo before = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(before);

                String self = getPackageName();
                PackageManager pm = getPackageManager();
                List<android.content.pm.ApplicationInfo> apps =
                        pm.getInstalledApplications(0);
                for (android.content.pm.ApplicationInfo ai : apps) {
                    String pkg = ai.packageName;
                    if (pkg == null || pkg.equals(self)) continue;
                    try { am.killBackgroundProcesses(pkg); } catch (Exception ignore) { }
                }

                try { Thread.sleep(400); } catch (InterruptedException ignore) { }

                ActivityManager.MemoryInfo after = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(after);
                long freed = (after.availMem - before.availMem) / (1024L * 1024L);
                if (freed < 0) freed = 0;
                return (int) freed;
            } catch (Exception ex) {
                return 0;
            }
        }
    }
}
