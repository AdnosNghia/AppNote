package com.example.notetest;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class SettingActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_EMAIL = "KEY_EMAIL";
    private static final String KEY_PASSWORD = "KEY_PASSWORD";

    private ImageView btnBack;
    private ImageView ivFontDrop;
    private TextView tvFontValue;
    private ImageView ivSortDrop;
    private TextView tvSortValue;
    private TextView tvAccountName;
    private LinearLayout layoutLogout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_setting);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        btnBack = findViewById(R.id.rmtsjpk742go);
        tvAccountName = findViewById(R.id.rvv9nblktouj);
        ivFontDrop = findViewById(R.id.r1zowgt3s57h);
        tvFontValue = findViewById(R.id.r2dba7w15wgv);
        ivSortDrop = findViewById(R.id.r4fhxazmcrmf);
        tvSortValue = findViewById(R.id.rvy37pywsdo8);
        layoutLogout = findViewById(R.id.rcppzzumr5l7);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String fontPref = prefs.getString("pref_font_size", "medium");
        String layoutPref = prefs.getString("pref_layout_mode", "grid");
        tvFontValue.setText(labelForFontPref(fontPref));
        tvSortValue.setText(labelForLayoutPref(layoutPref));

        // load theme pref (default dark) and update label if view exists
        String themePref = prefs.getString("pref_theme", "dark");
        int themeValueId = getResources().getIdentifier("rtv_theme_value", "id", getPackageName());
        if (themeValueId != 0) {
            View tvTheme = findViewById(themeValueId);
            if (tvTheme instanceof TextView) ((TextView) tvTheme).setText("dark".equals(themePref) ? "Tối" : "Sáng");
        }

        DataHelper dh = new DataHelper(this);
        String currentUserEmail = dh.getCurrentUser();
        String displayName = null;
        if (currentUserEmail != null && !currentUserEmail.isEmpty()) {
            String nameFromDb = dh.getUserNameFromDb(currentUserEmail);
            if (nameFromDb != null && !nameFromDb.isEmpty()) displayName = nameFromDb;
            else displayName = currentUserEmail;
        }
        if (displayName != null) tvAccountName.setText(displayName);

        btnBack.setOnClickListener(v -> finish());

        ivFontDrop.setOnClickListener(v -> showFontDialog());

        ivSortDrop.setOnClickListener(v -> showDisplayDialog());

        layoutLogout.setOnClickListener(v -> {
            Intent result = new Intent();
            result.putExtra("action", "LOGOUT");
            setResult(RESULT_OK, result);
            finish();
        });

        // theme dropdown click -> show dialog (attach listeners if the views exist)
        int themeDropdownId = getResources().getIdentifier("riv_theme_dropdown", "id", getPackageName());
        if (themeDropdownId != 0) {
            View v = findViewById(themeDropdownId);
            if (v != null) v.setOnClickListener(x -> showThemeDialog());
        }
        if (themeValueId != 0) {
            View v = findViewById(themeValueId);
            if (v != null) v.setOnClickListener(x -> showThemeDialog());
        }
    }

    private String labelForFontPref(String p) {
        switch (p) {
            case "small": return "Nhỏ";
            case "large": return "Lớn";
            default: return "Vừa";
        }
    }

    private String labelForLayoutPref(String p) {
        if ("list".equals(p)) return "Danh sách";
        return "Ô lưới";
    }

    private void showFontDialog() {
        final String[] labels = new String[]{"Nhỏ", "Vừa", "Lớn"};
        final String[] keys = new String[]{"small", "medium", "large"};
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String current = prefs.getString("pref_font_size", "medium");
        int currentIndex = 1;
        for (int i=0;i<keys.length;i++) if (keys[i].equals(current)) currentIndex = i;

        new AlertDialog.Builder(this)
                .setTitle("Chọn kích thước")
                .setSingleChoiceItems(labels, currentIndex, (dialog, which) -> {
                    prefs.edit().putString("pref_font_size", keys[which]).apply();
                    tvFontValue.setText(labels[which]);
                    Intent res = new Intent();
                    res.putExtra("action", "FONT_CHANGED");
                    res.putExtra("font", keys[which]);
                    setResult(RESULT_OK, res);
                    dialog.dismiss();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showDisplayDialog() {
        final String[] labels = new String[]{"Ô lưới", "Danh sách"};
        final String[] keys = new String[]{"grid", "list"};
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String current = prefs.getString("pref_layout_mode", "grid");
        int currentIndex = "list".equals(current) ? 1 : 0;

        new AlertDialog.Builder(this)
                .setTitle("Chọn hiển thị")
                .setSingleChoiceItems(labels, currentIndex, (dialog, which) -> {
                    prefs.edit().putString("pref_layout_mode", keys[which]).apply();
                    tvSortValue.setText(labels[which]);
                    Intent res = new Intent();
                    res.putExtra("action", "LAYOUT_CHANGED");
                    res.putExtra("layout", keys[which]);
                    setResult(RESULT_OK, res);
                    dialog.dismiss();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    // new theme dialog
    private void showThemeDialog() {
        final String[] labels = new String[]{"Sáng", "Tối"};
        final String[] keys = new String[]{"light", "dark"};
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String current = prefs.getString("pref_theme", "dark");
        int currentIndex = "dark".equals(current) ? 1 : 0;

        new AlertDialog.Builder(this)
                .setTitle("Chọn giao diện")
                .setSingleChoiceItems(labels, currentIndex, (dialog, which) -> {
                    prefs.edit().putString("pref_theme", keys[which]).apply();
                    // apply immediately
                    if ("dark".equals(keys[which])) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                    else AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);

                    // update label if exists
                    int themeValueId = getResources().getIdentifier("rtv_theme_value", "id", getPackageName());
                    if (themeValueId != 0) {
                        View tvTheme = findViewById(themeValueId);
                        if (tvTheme instanceof TextView) ((TextView) tvTheme).setText(labels[which]);
                    }

                    Intent res = new Intent();
                    res.putExtra("action", "THEME_CHANGED");
                    res.putExtra("theme", keys[which]);
                    setResult(RESULT_OK, res);
                    dialog.dismiss();
                    // recreate activity to apply theme to this activity
                    recreate();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            DataHelper dh2 = new DataHelper(this);
            String cur = dh2.getCurrentUser();
            String name = null;
            if (cur != null && !cur.isEmpty()) {
                String n = dh2.getUserNameFromDb(cur);
                name = (n != null && !n.isEmpty()) ? n : cur;
            }
            if (tvAccountName != null && name != null) tvAccountName.setText(name);
        } catch (Exception ignored) {}
    }
}