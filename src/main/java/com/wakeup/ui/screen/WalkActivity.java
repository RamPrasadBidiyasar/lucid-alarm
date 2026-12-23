package com.wakeup.ui.screen;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.wakeup.alarm.Awake;
import com.wakeup.alarm.RingService;
import com.wakeup.alarm.Scheduler;
import com.wakeup.data.MorningState;
import com.wakeup.data.PlanStore;
import com.wakeup.model.Plan;
import com.wakeup.steps.StepCounter;
import com.wakeup.steps.WalkProgress;
import com.wakeup.ui.BaseActivity;
import com.wakeup.ui.UI;
import com.wakeup.ui.widget.IconView;

/**
 * Confirm you are awake by walking. A ringing siren goes quiet while you walk and comes back a few
 * seconds after you stop. There is no way to finish this screen without moving.
 */
public class WalkActivity extends BaseActivity implements StepCounter.Listener {
    private StepCounter counter;
    private TextView count, message;
    private View fill;
    private FrameLayout track;
    private boolean quietAllowed = true;
    private boolean done;
    private int before; // steps from just before an interruption
    private final Handler handler = new Handler(Looper.getMainLooper());

    /** The right confirm screen for a routine. */
    public static Intent confirmIntent(Context c, String planId) {
        Plan p = planId == null ? null : PlanStore.get(c, planId);
        boolean walk = p == null || Plan.CONFIRM_WALK.equals(p.confirm);
        return new Intent(c, walk ? WalkActivity.class : ScanActivity.class).putExtra("planId", planId);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setupLockscreen();
        String planId = getIntent().getStringExtra("planId");
        Plan plan = planId == null ? null : PlanStore.get(this, planId);
        if (plan != null) quietAllowed = plan.quiet;
        counter = new StepCounter(this, this);

        LinearLayout root = column();
        root.addView(appBar("Confirm awake", IconView.CHEV_L, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        }));

        LinearLayout top = column();
        top.setPadding(dp(24), dp(24), dp(24), 0);
        TextView h = UI.text(this, "Get up and walk", 40, UI.T1, UI.LIGHT);
        top.addView(h);
        TextView sub = UI.text(this, "Take the phone with you. Go and wash your face.", 16, UI.T2, UI.REG);
        sub.setPadding(0, dp(8), 0, 0);
        top.addView(sub);
        root.addView(top);

        LinearLayout mid = column();
        mid.setGravity(Gravity.CENTER);
        mid.setPadding(dp(24), 0, dp(24), 0);
        count = UI.text(this, "0", 120, UI.T1, UI.LIGHT);
        count.setGravity(Gravity.CENTER);
        mid.addView(count, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView of = UI.text(this, "of " + StepCounter.CONFIRM + " steps", 20, UI.T2, UI.REG);
        of.setGravity(Gravity.CENTER);
        mid.addView(of, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        track = new FrameLayout(this);
        track.setBackground(UI.rr(this, UI.LINE, 2));
        fill = new View(this);
        fill.setBackground(UI.rr(this, UI.AMBER, 2));
        track.addView(fill, new FrameLayout.LayoutParams(0, dp(4)));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        tl.topMargin = dp(32);
        mid.addView(track, tl);
        message = UI.text(this, "The first few steps can take a moment to show.", 14, UI.T3, UI.MED);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, dp(16), 0, 0);
        mid.addView(message, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(mid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = column();
        bottom.setPadding(dp(24), 0, dp(24), dp(24));
        bottom.addView(UI.hairline(this));
        int remaining = Scheduler.remainingToday(this);
        TextView scope = UI.text(this, remaining > 0
                ? "Cancels " + remaining + (remaining == 1 ? " remaining ring today" : " remaining rings today")
                : "Finishes this morning", 16, UI.T1, UI.BOLD);
        scope.setPadding(0, dp(16), 0, dp(4));
        bottom.addView(scope);
        bottom.addView(UI.text(this, "A new ring will not reset your steps.", 14, UI.T2, UI.REG));
        if (!counter.works()) {
            message.setText("This phone has no motion sensor, so steps cannot be counted.");
            TextView up = UI.primary(this, "I'm up", 64);
            up.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    success();
                }
            });
            LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ul.topMargin = dp(16);
            bottom.addView(up, ul);
        }
        root.addView(bottom);
        show(root, UI.BG, false);
        if (!RingService.test) before = Math.min(MorningState.walkSteps(this), StepCounter.CONFIRM - 1);
        if (before > 0) showSteps(before);
    }

    private void showSteps(final int shown) {
        count.setText(String.valueOf(shown));
        track.post(new Runnable() {
            @Override
            public void run() {
                fill.getLayoutParams().width = track.getWidth() * shown / StepCounter.CONFIRM;
                fill.requestLayout();
            }
        });
    }

    /** A ring can start while this screen is open, so the hint follows what you hear. */
    private final Runnable hint = new Runnable() {
        @Override
        public void run() {
            if (RingService.ringing && counter.works()) {
                message.setText(!quietAllowed ? "Finish the walk to stop the sound."
                        : StepCounter.walkingNow() ? "Keep walking. The sound returns if you stop."
                        : "Walk to quiet the sound. Your steps are kept.");
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    public void onSteps(int total) {
        if (done) return;
        int steps = Math.min(before + total, StepCounter.CONFIRM);
        showSteps(steps);
        if (!RingService.test) MorningState.setWalkSteps(this, steps);
        message.setText(quietAllowed && RingService.ringing ? "Keep walking. The sound returns if you stop." : "Keep walking");
        if (quietAllowed && RingService.ringing) RingService.startQuiet(this, WalkProgress.WALKING_MS);
        if (steps >= StepCounter.CONFIRM) success();
    }

    private void success() {
        if (done) return;
        done = true;
        if (!RingService.test) MorningState.setWalkSteps(this, 0);
        UI.haptic(count, UI.H_CONFIRM);
        Awake.confirm(this, "steps");
        startActivity(new Intent(this, ClearedActivity.class));
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        counter.start();
        RingService.screenBusy = true;
        handler.post(hint);
    }

    @Override
    protected void onPause() {
        counter.stop();
        RingService.screenBusy = false;
        handler.removeCallbacks(hint);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        // While it rings, back leads to the ring screen, where the emergency stop is.
        if (RingService.ringing) startActivity(new Intent(this, RingActivity.class));
        finish();
    }
}
