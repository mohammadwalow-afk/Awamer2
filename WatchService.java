package com.walow.awamer;

import android.app.*;
import android.content.*;
import android.media.AudioManager;
import android.os.*;

/** خدمة صغيرة تنتظر فتح القفل ثم تعرض شاشة الصوت فورا */
public class WatchService extends Service {
    private long last;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            try {
                if (!getSharedPreferences("s", 0).getBoolean("unlock", true)) return;
                KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                if (Intent.ACTION_SCREEN_ON.equals(i.getAction()) && km.isKeyguardLocked()) return;
                AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                if (am.getMode() != AudioManager.MODE_NORMAL) return; // لا نقاطع المكالمات
                long now = SystemClock.elapsedRealtime();
                if (now - last < 2000) return;
                last = now;
                startActivity(new Intent(c, UnlockActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            } catch (Throwable t) { }
        }
    };

    static void apply(Context c) {
        Intent i = new Intent(c, WatchService.class);
        if (!c.getSharedPreferences("s", 0).getBoolean("unlock", true)) { c.stopService(i); return; }
        Compat.startService(c, i);
    }

    @Override public void onCreate() {
        super.onCreate();
        Compat.channel(this);
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification n = Compat.builder(this).setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("الأوامر جاهز").setContentText("يظهر عند فتح القفل")
                .setContentIntent(open).setOngoing(true).build();
        try { startForeground(1, n); } catch (Throwable t) { }
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, f);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }
    @Override public void onDestroy() { try { unregisterReceiver(screen); } catch (Throwable t) { } super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
