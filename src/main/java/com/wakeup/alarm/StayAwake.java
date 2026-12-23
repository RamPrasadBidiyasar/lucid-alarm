package com.wakeup.alarm;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import com.wakeup.R;
import com.wakeup.data.MorningState;
import com.wakeup.data.PlanStore;
import com.wakeup.model.Plan;
import com.wakeup.steps.StepCounter;
import com.wakeup.ui.screen.MainActivity;
import com.wakeup.ui.screen.StayAwakeActivity;
import com.wakeup.util.Fmt;
import java.util.Calendar;

/**
 * Two checks after you confirm you are awake, about 5 and 15 minutes later. Each needs a short walk
 * within two minutes, or the rings resume. A second alarm enforces the deadline, so it works even if the
 * prompt screen never opens.
 */
public final class StayAwake {
    public static final String ACTION_PROMPT = "com.wakeup.STAY_PROMPT";
    public static final String ACTION_DEADLINE = "com.wakeup.STAY_DEADLINE";
    public static final long WINDOW_MS = 2 * 60 * 1000L;
    private static final long EXTRA_MS = 30 * 1000L;
    /** Wait before each check, counted from the confirmation and then from the previous check. */
    private static final long[] DELAYS_MS = {5 * 60 * 1000L, 10 * 60 * 1000L};

    private static final int REQ_PROMPT = 3;
    private static final int REQ_DEADLINE = 4;
    private static final int NOTIF_ID = 8;
    private static final String CHANNEL = "check";

    private StayAwake() {}

    public static boolean isPending(Context c) {
        return MorningState.stayPromptAt(c) > 0;
    }

    /** @param round 1 for the first check */
    public static void schedule(Context c, int round) {
        long prompt = System.currentTimeMillis() + DELAYS_MS[round - 1];
        MorningState.setStayPending(c, round, prompt, prompt + WINDOW_MS);
        rearm(c);
    }

    /** Sets the pending check's alarms again at their saved times, after a restart or a clock change. */
    public static void rearm(Context c) {
        long prompt = MorningState.stayPromptAt(c);
        long deadline = MorningState.stayDeadline(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, prompt, receiver(c, REQ_PROMPT, ACTION_PROMPT));
        armDeadline(c, deadline);
    }

    private static void armDeadline(Context c, long deadline) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.setAlarmClock(new AlarmManager.AlarmClockInfo(deadline, show),
                receiver(c, REQ_DEADLINE, ACTION_DEADLINE));
    }

    public static boolean isDue(Context c) {
        return isPending(c) && System.currentTimeMillis() >= MorningState.stayPromptAt(c);
    }

    /** You walked: move on to the next check, or finish after the last one. */
    public static void passed(Context c) {
        if (!isPending(c)) return;
        int round = MorningState.stayRound(c);
        cancel(c);
        if (round < DELAYS_MS.length) schedule(c, round + 1);
    }

    /** Stops the checks: the last one passed, or the day ended some other way. */
    public static void cancel(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(receiver(c, REQ_PROMPT, ACTION_PROMPT));
        am.cancel(receiver(c, REQ_DEADLINE, ACTION_DEADLINE));
        MorningState.clearStayPending(c);
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTIF_ID);
    }

    /** Time is up. Someone still walking gets a little longer instead of a siren. */
    public static void deadlineReached(Context c) {
        if (!isPending(c)) return;
        if (StepCounter.walkingNow()) {
            long deadline = System.currentTimeMillis() + EXTRA_MS;
            MorningState.setStayPending(c, MorningState.stayRound(c), MorningState.stayPromptAt(c), deadline);
            armDeadline(c, deadline);
        } else {
            resume(c);
        }
    }

    /** You did not answer in time: the day is not confirmed any more, so the rings come back. */
    public static void resume(Context c) {
        if (!isPending(c)) return;
        cancel(c);
        MorningState.clearConfirmed(c);
        long now = System.currentTimeMillis();
        MorningState.setResult(c, "Back to sleep at " + Fmt.time(now) + ". Rings resumed.");
        Scheduler.scheduleNext(c);
        Plan p = planInWindow(c, now);
        if (p == null) {
            String lastId = MorningState.lastPlanId(c);
            if (lastId != null && lastId.length() > 0) {
                p = PlanStore.get(c, lastId);
            }
        }
        if (p == null) {
            for (Plan item : PlanStore.all(c)) {
                if (item.enabled) {
                    p = item;
                    break;
                }
            }
        }
        if (p == null) p = new Plan();
        Intent svc = new Intent(c, RingService.class).setAction(RingService.ACTION_START);
        svc.putExtra(Scheduler.EXTRA_PLAN, p.id);
        svc.putExtra(Scheduler.EXTRA_TIME, now);
        svc.putExtra(Scheduler.EXTRA_TEST, false);
        c.startForegroundService(svc);
    }

    /** Called by the receiver when the prompt is due. Shows over the lock screen. */
    public static void postPrompt(Context c) {
        if (!isPending(c)) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Stay-awake check", NotificationManager.IMPORTANCE_HIGH);
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, 1,
                new Intent(c, StayAwakeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_ring)
                .setContentTitle("Still up?")
                .setContentText("Walk " + StepCounter.CHECK + " steps within 2 minutes or the rings start again.")
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setTimeoutAfter(WINDOW_MS)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .build();
        nm.notify(NOTIF_ID, n);
    }

    private static Plan planInWindow(Context c, long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        int dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        for (Plan p : PlanStore.all(c)) {
            if (p.enabled && p.runsOn(dow) && minute >= p.startMin && minute <= p.stopMin) return p;
        }
        return null;
    }

    private static PendingIntent receiver(Context c, int req, String action) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
