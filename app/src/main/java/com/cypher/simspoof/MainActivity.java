package com.cypher.simspoof;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.*;

import java.util.*;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private final Set<String> selected = new HashSet<>();
    private final Map<String, CheckBox> rows = new LinkedHashMap<>();
    private LinearLayout appBox;
    private EditText numberField;
    private Carrier carrier = Carrier.AIRTEL;

    @Override @SuppressWarnings("deprecation")
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);

        Switch enable = new Switch(this);
        enable.setText("Enable spoofing");
        enable.setChecked(prefs.getBoolean(Config.K_ENABLED, false));
        root.addView(enable);

        root.addView(label("Carrier to report"));
        Spinner spin = new Spinner(this);
        List<String> names = new ArrayList<>();
        for (Carrier c : Carrier.values()) names.add(c.label + "  (" + c.mccMnc + ")");
        spin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        Carrier savedCarrier = Carrier.byKey(prefs.getString(Config.K_CARRIER, "AIRTEL"));
        carrier = savedCarrier == null ? Carrier.AIRTEL : savedCarrier;
        spin.setSelection(carrier.ordinal());
        spin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                carrier = Carrier.values()[pos];
                if (numberField.getText().toString().trim().isEmpty())
                    numberField.setText(carrier.randomNumber());
            }
            public void onNothingSelected(AdapterView<?> p) {}
        });
        root.addView(spin);

        root.addView(label("Number to report"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        numberField = new EditText(this);
        numberField.setText(prefs.getString(Config.K_NUMBER, ""));
        numberField.setHint("+91XXXXXXXXXX");
        numberField.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        Button rand = new Button(this);
        rand.setText("Random");
        rand.setOnClickListener(v -> numberField.setText(carrier.randomNumber()));
        row.addView(numberField);
        row.addView(rand);
        root.addView(row);

        root.addView(label("Report this as the active SIM slot"));
        Spinner slots = new Spinner(this);
        slots.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                Arrays.asList("SIM 1", "SIM 2")));
        slots.setSelection(prefs.getInt(Config.K_SLOT, 0));
        root.addView(slots);

        root.addView(label("Apps to spoof"));
        EditText search = new EditText(this);
        search.setHint("filter...");
        root.addView(search);

        appBox = new LinearLayout(this);
        appBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(appBox);

        for (String t : prefs.getString(Config.K_TARGETS, "").split("\n"))
            if (!t.isEmpty()) selected.add(t);
        loadApps();

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {
                String q = s.toString().toLowerCase(Locale.ROOT);
                for (Map.Entry<String, CheckBox> e : rows.entrySet()) {
                    e.getValue().setVisibility(
                            e.getKey().toLowerCase(Locale.ROOT).contains(q) ? View.VISIBLE : View.GONE);
                }
            }
            public void afterTextChanged(Editable s) {}
        });

        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> {
            StringBuilder sb = new StringBuilder();
            for (String p : selected) sb.append(p).append('\n');
            prefs.edit()
                    .putBoolean(Config.K_ENABLED, enable.isChecked())
                    .putString(Config.K_CARRIER, carrier.name())
                    .putString(Config.K_NUMBER, numberField.getText().toString().trim())
                    .putInt(Config.K_SLOT, slots.getSelectedItemPosition())
                    .putString(Config.K_TARGETS, sb.toString())
                    .commit();
            Toast.makeText(this, "Saved - force-stop the target app", Toast.LENGTH_LONG).show();
        });
        root.addView(save);
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<android.content.pm.ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        List<String[]> list = new ArrayList<>();
        for (android.content.pm.ResolveInfo ri : ris) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            list.add(new String[]{pkg, ri.loadLabel(pm).toString()});
        }
        list.sort(Comparator.<String[], String>comparing(a -> a[1].toLowerCase(Locale.ROOT)));
        for (String[] e : list) {
            CheckBox cb = new CheckBox(this);
            cb.setText(e[1] + "\n" + e[0]);
            cb.setTextSize(13f);
            cb.setChecked(selected.contains(e[0]));
            cb.setOnCheckedChangeListener((v, on) -> {
                if (on) selected.add(e[0]); else selected.remove(e[0]);
            });
            rows.put(e[0], cb);
            appBox.addView(cb);
        }
    }

    private TextView label(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setPadding(0, dp(12), 0, dp(4));
        v.setTextColor(Color.DKGRAY);
        return v;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
