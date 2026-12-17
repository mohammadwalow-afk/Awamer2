package com.walow.awamer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** الإعدادات: الأذونات، تفعيل الظهور عند فتح القفل، وأسماء مستعارة للتطبيقات. */
public class MainActivity extends Activity {
    LinearLayout col, list;
    TextView status;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    Button btn(String t, View.OnClickListener l) {
        Button b = new Button(this); b.setText(t); b.setOnClickListener(l); return b;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String crash = getSharedPreferences("crash", 0).getString("t", null);
        if (crash != null) {
            getSharedPreferences("crash", 0).edit().remove("t").commit();
            new AlertDialog.Builder(this).setTitle("حدث خطأ سابق").setMessage(crash)
                .setPositiveButton("متابعة", null).show();
        }
        try { build(); } catch (Throwable t) {
            TextView v = new TextView(this); v.setText("خطأ: " + t); setContentView(v);
        }
    }

    @Override protected void onResume() { super.onResume(); try { refresh(); } catch (Throwable t) { } }

    void build() {
        ScrollView sv = new ScrollView(this);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(16), dp(16), dp(16));
        sv.addView(col);
        TextView t = new TextView(this); t.setText("🎤 الأوامر  v1"); t.setTextSize(24); col.addView(t);
        status = new TextView(this); status.setTextSize(15); status.setPadding(0, dp(8), 0, dp(8)); col.addView(status);

        col.addView(btn("1) إذن المايك والإشعارات", new View.OnClickListener() { public void onClick(View v) {
            if (Build.VERSION.SDK_INT >= 23)
                requestPermissions(new String[]{"android.permission.RECORD_AUDIO", "android.permission.POST_NOTIFICATIONS"}, 1);
        }}));
        col.addView(btn("2) السماح بالظهور فوق التطبيقات (مهم)", new View.OnClickListener() { public void onClick(View v) {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (Throwable e) { }
        }}));
        col.addView(btn("3) بطارية: غير مقيّد", new View.OnClickListener() { public void onClick(View v) {
            try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); }
            catch (Throwable e) { try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Throwable x) { } }
        }}));

        final SharedPreferences sp = getSharedPreferences("s", 0);
        CheckBox cu = new CheckBox(this); cu.setText("يظهر فور فتح القفل");
        cu.setChecked(sp.getBoolean("unlock", true));
        cu.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { public void onCheckedChanged(CompoundButton c, boolean on) {
            sp.edit().putBoolean("unlock", on).commit(); WatchService.apply(MainActivity.this); }});
        col.addView(cu);
        CheckBox ce = new CheckBox(this); ce.setText("English");
        ce.setChecked(sp.getBoolean("english", false));
        ce.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { public void onCheckedChanged(CompoundButton c, boolean on) {
            sp.edit().putBoolean("english", on).commit(); }});
        col.addView(ce);
        col.addView(btn("جرّب الآن", new View.OnClickListener() { public void onClick(View v) {
            startActivity(new Intent(MainActivity.this, UnlockActivity.class)); }}));

        TextView h = new TextView(this); h.setText("\nاضغط مطولا على تطبيق لتسميته باسم تقوله (مثلا: كلود)"); col.addView(h);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); col.addView(list);
        setContentView(sv);
        WatchService.apply(this);
    }

    boolean has(String p) { return Build.VERSION.SDK_INT < 23 || checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    void refresh() {
        boolean ov = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        status.setText((has("android.permission.RECORD_AUDIO") ? "✅" : "❌") + " المايك   "
                + (ov ? "✅" : "❌") + " الظهور فوق التطبيقات");
        list.removeAllViews();
        final PackageManager pm = getPackageManager();
        final SharedPreferences nicks = getSharedPreferences("nicks", 0);
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> rs = pm.queryIntentActivities(main, 0);
        Collections.sort(rs, new ResolveInfo.DisplayNameComparator(pm));
        for (final ResolveInfo r : rs) {
            final String pkg = r.activityInfo.packageName;
            final String label = r.loadLabel(pm).toString();
            final TextView tv = new TextView(this);
            tv.setTextSize(17); tv.setPadding(0, dp(10), 0, dp(10));
            String n = nicks.getString(pkg, "");
            tv.setText(label + (n.length() > 0 ? "  ←  " + n : ""));
            tv.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                try { startActivity(pm.getLaunchIntentForPackage(pkg)); } catch (Throwable e) { } }});
            tv.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) {
                final EditText et = new EditText(MainActivity.this); et.setText(nicks.getString(pkg, ""));
                new AlertDialog.Builder(MainActivity.this).setTitle("اسم تقوله لـ " + label).setView(et)
                    .setPositiveButton("حفظ", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                        nicks.edit().putString(pkg, et.getText().toString().trim()).commit(); refresh(); }})
                    .setNegativeButton("إلغاء", null).show();
                return true; }});
            list.addView(tv);
        }
    }
}
