package com.wakeup.ui;

import android.Manifest;
import android.app.Activity;
import android.content.DialogInterface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import com.wakeup.alarm.Reliability;
import com.wakeup.alarm.RingService;
import com.wakeup.data.MorningState;
import com.wakeup.steps.StepCounter;
import com.wakeup.ui.sheet.FixSheet;

/**
 * Asks for what the alarm needs when the app opens, one at a time, with Android's own pop-ups where
 * they exist. Each is asked once per app version, so a "no" is respected until the next update.
 */
public final class PermissionFlow {
    private static final int REQUEST = 21;
    private static final long SETTLE_MS = 1200;
    private static final int[] ORDER = {Reliability.STEPS, Reliability.NOTIFICATIONS, Reliability.BATTERY,
            Reliability.EXACT, Reliability.FULLSCREEN, Reliability.AUTOSTART};

    private final Activity activity;
    private final Runnable onChange;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean waiting;

    public PermissionFlow(Activity activity, Runnable onChange) {
        this.activity = activity;
        this.onChange = onChange;
    }

    /** Call from onResume. Coming back from a pop-up or a settings page moves on to the next one. */
    public void resume(long delayMs) {
        handler.removeCallbacks(next);
        handler.postDelayed(next, delayMs);
    }

    public void pause() {
        handler.removeCallbacks(next);
    }

    /** Call from onRequestPermissionsResult. */
    public void onResult(int request) {
        if (request != REQUEST) return;
        waiting = false;
        resume(300);
    }

    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            if (waiting || activity.isFinishing() || RingService.ringing) return;
            for (int which : ORDER) {
                if (Reliability.ok(activity, which) || MorningState.askedFor(activity, which)) continue;
                MorningState.setAskedFor(activity, which);
                ask(which);
                return;
            }
        }
    };

    private void ask(int which) {
        if (which == Reliability.STEPS) {
            waiting = true;
            activity.requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, REQUEST);
        } else if (which == Reliability.NOTIFICATIONS && Build.VERSION.SDK_INT >= 33
                && !RingService.channelExists(activity)) {
            // For an app with this target version, Android shows its pop-up when the first channel appears.
            RingService.createChannel(activity);
            resume(SETTLE_MS);
        } else if (which == Reliability.BATTERY) {
            Reliability.openSettings(activity, which); // a system pop-up, not a settings page
            resume(SETTLE_MS);
        } else {
            // Android has no pop-up for these: explain, then open the exact page.
            FixSheet sheet = new FixSheet(activity, which, onChange);
            sheet.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(DialogInterface d) {
                    resume(SETTLE_MS);
                }
            });
            sheet.show();
        }
    }
}
