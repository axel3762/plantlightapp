package com.a33.plantlight;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.Locale;

/**
 * Plant Light: reads the ambient light sensor, estimates PPFD from lux,
 * and adds it up into a Daily Light Integral (DLI) while logging.
 */
public class MainActivity extends Activity implements SensorEventListener {

    // Light sources: name, description, umol/m2/s per lux (approximate).
    private static final String[] SOURCE_NAMES = {
            "Sunlight / window", "LED grow light", "Fluorescent tube", "HPS lamp"};
    private static final double[] SOURCE_FACTORS = {0.0185, 0.017, 0.0135, 0.013};

    // Plants: name, min DLI, good-upper DLI (mol/m2/day). Rough guides.
    private static final String[] PLANT_NAMES = {
            "(no plant)", "Fern / low-light", "Houseplant", "Microgreens", "Spinach",
            "Herbs", "Basil", "Lettuce", "Strawberry", "Tomato", "Pepper"};
    private static final double[] PLANT_MIN = {0, 4, 4, 10, 12, 14, 16, 15, 17, 20, 20};
    private static final double[] PLANT_MAX = {0, 6, 10, 16, 18, 20, 18, 17, 25, 30, 30};

    private static final long TICK_MS = 1000;
    private static final int GRAPH_EVERY_TICKS = 5;   // one graph point per 5 s

    private SensorManager sensorManager;
    private Sensor lightSensor;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private float lux = 0f;
    private boolean haveReading = false;

    private boolean logging = false;
    private long logStart, logEnd, lastTick;
    private double dli, peakPpfd, ppfdSum;
    private long samples;
    private int tickCount;

    private int sourceIndex = 0, plantIndex = 0;

    private TextView luxText, ppfdText, levelText, statsText, verdictText, statusText;
    private GraphView graph;
    private Button startButton;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("plantlight", MODE_PRIVATE);
        sourceIndex = prefs.getInt("source", 0);
        plantIndex = prefs.getInt("plant", 0);

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        lightSensor = sensorManager != null ? sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT) : null;

        setContentView(buildUi());

        if (lightSensor == null) {
            statusText.setText("No light sensor found on this device.");
            startButton.setEnabled(false);
        } else {
            statusText.setText("Sensor: " + lightSensor.getName()
                    + "\nLay the phone screen-up at leaf height, top of the screen uncovered.");
        }
        handler.post(tick);
    }

    // ---------------------------------------------------------------- UI

    private View buildUi() {
        int pad = dp(18);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.rgb(16, 24, 20));

        TextView title = text("Plant Light", 26, Color.rgb(168, 230, 176), true);
        root.addView(title);

        luxText = text("-- lux", 44, Color.WHITE, true);
        luxText.setPadding(0, dp(12), 0, 0);
        root.addView(luxText);

        ppfdText = text("~-- PPFD (µmol/m²/s)", 20, Color.rgb(246, 199, 68), false);
        root.addView(ppfdText);

        levelText = text("", 16, Color.LTGRAY, false);
        root.addView(levelText);

        graph = new GraphView(this);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(150));
        gp.topMargin = dp(12);
        root.addView(graph, gp);
        root.addView(text("PPFD, last 10 minutes", 12, Color.GRAY, false));

        root.addView(label("Light source"));
        Spinner sourceSpinner = spinner(SOURCE_NAMES, sourceIndex);
        sourceSpinner.setOnItemSelectedListener(new SimpleSelect() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                sourceIndex = pos;
                prefs.edit().putInt("source", pos).apply();
                refresh();
            }
        });
        root.addView(sourceSpinner);

        root.addView(label("Plant"));
        Spinner plantSpinner = spinner(PLANT_NAMES, plantIndex);
        plantSpinner.setOnItemSelectedListener(new SimpleSelect() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                plantIndex = pos;
                prefs.edit().putInt("plant", pos).apply();
                refresh();
            }
        });
        root.addView(plantSpinner);

        startButton = new Button(this);
        startButton.setText("Start day log");
        startButton.setAllCaps(false);
        startButton.setTextSize(18);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(16);
        startButton.setOnClickListener(v -> {
            if (logging) stopLogging(); else startLogging();
        });
        root.addView(startButton, bp);

        statsText = text("", 16, Color.WHITE, false);
        statsText.setPadding(0, dp(12), 0, 0);
        root.addView(statsText);

        verdictText = text("", 18, Color.WHITE, true);
        verdictText.setPadding(0, dp(6), 0, 0);
        root.addView(verdictText);

        statusText = text("", 13, Color.GRAY, false);
        statusText.setPadding(0, dp(18), 0, 0);
        root.addView(statusText);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(16, 24, 20));
        scroll.addView(root);
        return scroll;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView label(String s) {
        TextView t = text(s, 14, Color.rgb(123, 211, 137), true);
        t.setPadding(0, dp(14), 0, dp(2));
        return t;
    }

    private Spinner spinner(String[] items, int selected) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(Math.min(selected, items.length - 1));
        return s;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------- logging

    private void startLogging() {
        logging = true;
        logStart = lastTick = SystemClock.elapsedRealtime();
        dli = peakPpfd = ppfdSum = 0;
        samples = 0;
        startButton.setText("Stop day log");
        // Keep running: screen stays on, dimmed to the minimum so it does not light the sensor.
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = 0.01f;
        getWindow().setAttributes(lp);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refresh();
    }

    private void stopLogging() {
        logging = false;
        logEnd = SystemClock.elapsedRealtime();
        startButton.setText("Start day log");
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(lp);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refresh();
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.elapsedRealtime();
            double ppfd = lux * SOURCE_FACTORS[sourceIndex];
            if (logging && haveReading) {
                double dt = Math.min((now - lastTick) / 1000.0, 10.0);
                dli += ppfd * dt / 1_000_000.0;
                peakPpfd = Math.max(peakPpfd, ppfd);
                ppfdSum += ppfd;
                samples++;
            }
            lastTick = now;
            if (haveReading && (tickCount++ % GRAPH_EVERY_TICKS == 0)) {
                graph.add((float) ppfd);
            }
            refresh();
            handler.postDelayed(this, TICK_MS);
        }
    };

    // ----------------------------------------------------------- display

    private void refresh() {
        if (luxText == null) return;
        double ppfd = lux * SOURCE_FACTORS[sourceIndex];
        if (haveReading) {
            luxText.setText(String.format(Locale.US, "%,.0f lux", lux));
            ppfdText.setText(String.format(Locale.US, "~%.0f PPFD (µmol/m²/s)", ppfd));
            levelText.setText(level(ppfd));
        }

        if (logging || samples > 0) {
            double hours = ((logging ? SystemClock.elapsedRealtime() : logEnd) - logStart) / 3_600_000.0;
            double avg = samples > 0 ? ppfdSum / samples : 0;
            statsText.setText(String.format(Locale.US,
                    "%s  %.2f h\nDLI so far   %.2f mol/m²/day\nAverage ~%.0f PPFD   Peak ~%.0f PPFD",
                    logging ? "Logging" : "Last log", hours, dli, avg, peakPpfd));
            verdictText.setText(verdict(hours));
        } else {
            statsText.setText("Tap Start in the morning and Stop after dark to measure the day's total light (DLI).");
            verdictText.setText("");
        }
    }

    private String level(double ppfd) {
        if (ppfd < 10) return "Dark: too little for any plant";
        if (ppfd < 50) return "Low: OK only for low-light foliage plants";
        if (ppfd < 150) return "Medium: most houseplants are happy";
        if (ppfd < 400) return "Bright: good for herbs and leafy greens";
        if (ppfd < 1000) return "Very bright: fruiting plants thrive";
        return "Direct sun";
    }

    private String verdict(double hours) {
        if (plantIndex == 0) return "";
        double lo = PLANT_MIN[plantIndex], hi = PLANT_MAX[plantIndex];
        String name = PLANT_NAMES[plantIndex];
        String range = String.format(Locale.US, "%.0f-%.0f", lo, hi);
        String out;
        if (dli < lo) {
            out = (logging ? "So far below " : "Too low for ") + name + " (needs " + range + ")";
            verdictText.setTextColor(logging ? Color.LTGRAY : Color.rgb(239, 108, 98));
        } else if (dli <= hi) {
            out = "Good for " + name + " (target " + range + ")";
            verdictText.setTextColor(Color.rgb(123, 211, 137));
        } else {
            out = "Plenty for " + name + " (target " + range + ")";
            verdictText.setTextColor(Color.rgb(246, 199, 68));
        }
        if (!logging && hours < 20) {
            out += "\nOnly " + String.format(Locale.US, "%.1f", hours)
                    + " h logged: log from morning to dark for the real daily total.";
        }
        return out;
    }

    // ------------------------------------------------------------ sensor

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_LIGHT && event.values.length > 0) {
            lux = event.values[0];
            haveReading = true;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    @Override
    protected void onResume() {
        super.onResume();
        if (lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Keep listening while a day log is running.
        if (!logging && lightSensor != null) sensorManager.unregisterListener(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(tick);
        if (lightSensor != null) sensorManager.unregisterListener(this);
    }

    /** Spinner listener with an empty onNothingSelected. */
    private abstract static class SimpleSelect implements AdapterView.OnItemSelectedListener {
        @Override public void onNothingSelected(AdapterView<?> parent) { }
    }
}
