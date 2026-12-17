package com.walow.awamer;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** الشاشة التي تظهر عند فتح القفل: تستمع فورا وتفتح التطبيق الذي تقوله. */
public class UnlockActivity extends Activity implements RecognitionListener {
    final List<Matcher.App> apps = new ArrayList<Matcher.App>();
    final Handler h = new Handler();
    SpeechRecognizer sr;
    TextView msg, mic;
    int tries;
    boolean launched, listening;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xDD0D0B1F);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        mic = new TextView(this);
        mic.setText("🎤"); mic.setTextSize(54); mic.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFFF5F9E, 0xFF5B3CDC});
        g.setShape(GradientDrawable.OVAL);
        mic.setBackground(g);
        mic.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { tries = 0; listen(); } });
        box.addView(mic, new LinearLayout.LayoutParams(dp(150), dp(150)));
        msg = new TextView(this);
        msg.setTextColor(Color.WHITE); msg.setTextSize(20); msg.setGravity(Gravity.CENTER);
        msg.setPadding(dp(24), dp(24), dp(24), 0);
        box.addView(msg);
        root.addView(box, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        setContentView(root);
        begin();
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); begin(); }

    void begin() {
        launched = false;
        tries = 0;
        loadApps();
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission("android.permission.RECORD_AUDIO") != PackageManager.PERMISSION_GRANTED) {
            msg.setText("أعطِ التطبيق إذن المايك أولا");
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            return;
        }
        listen();
    }

    void loadApps() {
        PackageManager pm = getPackageManager();
        android.content.SharedPreferences nicks = getSharedPreferences("nicks", 0);
        apps.clear();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            apps.add(new Matcher.App(r.loadLabel(pm).toString(), pkg, r.activityInfo.name, nicks.getString(pkg, "")));
        }
    }

    void listen() {
        if (isFinishing()) return;
        if (sr == null) {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) { msg.setText("لا توجد خدمة تعرف على الصوت (تطبيق Google)"); return; }
            sr = SpeechRecognizer.createSpeechRecognizer(this);
            sr.setRecognitionListener(this);
        }
        boolean en = getSharedPreferences("s", 0).getBoolean("english", false);
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, en ? "en-US" : "ar");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        msg.setText("قل اسم التطبيق…");
        try { listening = true; sr.startListening(i); }
        catch (Throwable t) { listening = false; msg.setText("تعذر الاستماع: " + t); }
    }

    boolean tryLaunch(List<String> heard, double min) {
        if (launched) return true;
        Matcher.App a = Matcher.find(heard, apps, min);
        if (a == null) return false;
        launched = true;
        msg.setText("▶ " + a.label);
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName(a.pkg, a.cls))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (Throwable t) { launched = false; msg.setText("تعذر فتح " + a.label); return false; }
        finish();
        return true;
    }

    public void onPartialResults(Bundle b) {
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (r != null && !r.isEmpty()) { msg.setText(r.get(0)); tryLaunch(r, .95); }
    }

    public void onResults(Bundle b) {
        listening = false;
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (r == null || r.isEmpty()) { retry("لم أسمع شيئا"); return; }
        if (tryLaunch(r, .5)) return;
        retry("لم أجد تطبيقا باسم «" + r.get(0) + "»");
    }

    public void onError(int e) {
        listening = false;
        if (launched) return;
        if (e == 9) { msg.setText("أعطِ التطبيق إذن المايك"); return; }
        retry(e == 7 || e == 6 ? "لم أسمع شيئا" : "تعذر الاستماع (" + e + ")");
    }

    void retry(String why) {
        if (launched || isFinishing()) return;
        if (++tries >= 2) {
            msg.setText(why + "\nاضغط على 🎤 للمحاولة، أو المس الخلفية للإغلاق");
            h.postDelayed(new Runnable() { public void run() { if (!launched && !listening) finish(); } }, 6000);
            return;
        }
        msg.setText(why + " — حاول مرة ثانية");
        h.postDelayed(new Runnable() { public void run() { listen(); } }, 700);
    }

    public void onReadyForSpeech(Bundle b) { }
    public void onBeginningOfSpeech() { }
    public void onRmsChanged(float v) { }
    public void onBufferReceived(byte[] b) { }
    public void onEndOfSpeech() { }
    public void onEvent(int t, Bundle b) { }

    @Override protected void onStop() { super.onStop(); if (!launched) { h.removeCallbacksAndMessages(null); finish(); } }

    @Override protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (sr != null) { try { sr.cancel(); sr.destroy(); } catch (Throwable t) { } sr = null; }
        super.onDestroy();
    }
}
