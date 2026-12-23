package com.wakeup.steps;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;

/**
 * Counts steps while a screen is open. Uses the phone's own step sensor when it is allowed, and
 * the motion sensor otherwise, so a missing permission can never leave you stuck.
 */
public final class StepCounter implements SensorEventListener {
    /** Steps that cancel the rest of the morning, and steps for each later check. */
    public static final int CONFIRM = 40, CHECK = 15;

    /** If the step sensor stays silent this long while you clearly walk, stop relying on it. */
    private static final int SENSOR_SILENT_AFTER = 60;

    public interface Listener {
        void onSteps(int total);
    }

    private final SensorManager sensors;
    private final Sensor detector, motion;
    private final Listener listener;
    private final StepRhythm rhythm = new StepRhythm();
    private int sensed, felt, total;
    private static volatile long lastStepAt;

    /** When the last step was counted on any screen, or 0. */
    public static long lastStepAt() {
        return lastStepAt;
    }

    public static boolean walkingNow() {
        return WalkProgress.walking(lastStepAt, System.currentTimeMillis());
    }

    public StepCounter(Context c, Listener listener) {
        this.listener = listener;
        sensors = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        detector = allowed(c) ? sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) : null;
        motion = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
    }

    /** Before Android 10 no permission is needed. */
    public static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 29
                || c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }

    /** False only on a phone with no motion sensors at all. */
    public boolean works() {
        return detector != null || motion != null;
    }

    public void start() {
        if (detector != null) sensors.registerListener(this, detector, SensorManager.SENSOR_DELAY_FASTEST);
        if (motion != null) sensors.registerListener(this, motion, SensorManager.SENSOR_DELAY_GAME);
    }

    public void stop() {
        sensors.unregisterListener(this);
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_STEP_DETECTOR) {
            sensed++;
        } else {
            float x = e.values[0], y = e.values[1], z = e.values[2];
            felt = rhythm.add(Math.sqrt(x * x + y * y + z * z), e.timestamp / 1000000L);
        }
        boolean trustMotion = detector == null || (sensed == 0 && felt >= SENSOR_SILENT_AFTER);
        int now = trustMotion ? felt : sensed;
        if (now > total) {
            total = now;
            lastStepAt = System.currentTimeMillis();
            listener.onSteps(total);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
