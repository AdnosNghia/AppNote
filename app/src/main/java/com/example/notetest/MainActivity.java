package com.example.notetest;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.io.StringWriter;
import java.io.PrintWriter;
import java.io.FileOutputStream;
import java.io.IOException;

public class MainActivity extends AppCompatActivity {

    private RecyclerView recyclerViewNotes;
    private RecyclerView recyclerViewTasks;

    private RecyclerView rvMindmaps;
    private java.util.List<DataHelper.MindMap> mindmaps;
    private MindMapAdapter mindAdapter;

    private ArrayList<Note> noteList;
    private NotesAdapter notesAdapter;

    private ArrayList<Task> taskList;
    private TasksAdapter tasksAdapter;

    private DataHelper dh;

    private FloatingActionButton fabAdd;
    private EditText etSearch;
    private LinearLayout layoutDeleteAction;
    private TextView tvDeleteConfirm;
    private TextView tvDeleteCancel;
    private View tabNotes;
    private View tabTasks;
    private View bottomNavigation;
    private LinearLayout notesContainer;
    private MaterialButton btnSort;
    private ImageView ivSettings;
    private ImageView ivFolder;

    private boolean isTaskMode = false;
    private boolean isSortedByName = false;
    private String currentQuery = "";

    private static final int REQ_EDIT_NOTE = 101;
    private static final int REQ_OPEN_SETTINGS = 202;
    private static final String PREFS_NAME = "NoteAppPrefs";
    private String currentFolderFilter = null; // null or "All" or folder name

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // apply saved theme before super.onCreate to ensure theme is applied
        applySavedTheme();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        final java.lang.Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                StringWriter sw = new StringWriter();
                PrintWriter pw = new PrintWriter(sw);
                throwable.printStackTrace(pw);
                String trace = sw.toString();
                try {
                    java.io.File f = new java.io.File(getFilesDir(), "crash_log.txt");
                    FileOutputStream fos = new FileOutputStream(f, true);
                    try {
                        fos.write(trace.getBytes("UTF-8"));
                        fos.write('\n');
                    } finally {
                        if (fos != null) try { fos.close(); } catch (java.io.IOException ignored) {}
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Ứng dụng gặp lỗi: " + throwable.getClass().getSimpleName() + ", đã ghi crash_log.txt", Toast.LENGTH_LONG).show());
            } catch (Exception ex) {
            } finally {
                if (previousHandler != null) previousHandler.uncaughtException(thread, throwable);
                else android.os.Process.killProcess(android.os.Process.myPid());
            }
        });

        dh = new DataHelper(this);
        String currentUser = dh.getCurrentUser();

        recyclerViewNotes = findViewById(R.id.recyclerViewNotes);
        recyclerViewTasks = findViewById(R.id.recyclerViewTasks);
        fabAdd = findViewById(R.id.fabAdd);
        etSearch = findViewById(R.id.etSearch);
        notesContainer = findViewById(R.id.notesContainer);
        btnSort = findViewById(R.id.btnSort);
        layoutDeleteAction = findViewById(R.id.layoutDeleteAction);
        tvDeleteConfirm = findViewById(R.id.tvDeleteConfirm);
        tvDeleteCancel = findViewById(R.id.tvDeleteCancel);
        tabNotes = findViewById(R.id.tabNotes);
        tabTasks = findViewById(R.id.tabTasks);
        bottomNavigation = findViewById(R.id.bottomNavigation);
        ivSettings = findViewById(R.id.ivSettings);
        ivFolder = findViewById(R.id.ivFolder);
        // dynamic lookup for ivSort to avoid static layout id analyzer issues
        int sortResId = getResources().getIdentifier("ivSort", "id", getPackageName());
        ImageView ivSortLocal = sortResId != 0 ? findViewById(sortResId) : null;

        if (ivFolder != null) {
            ivFolder.setOnClickListener(v -> {
                Intent it = new Intent(MainActivity.this, FolderListActivity.class);
                startActivityForResult(it, 303);
            });
        }

        if (ivSortLocal != null) {
            ivSortLocal.setOnClickListener(v -> {
                // show same sort popup as previous btnSort behavior
                androidx.appcompat.widget.PopupMenu pm = new androidx.appcompat.widget.PopupMenu(MainActivity.this, ivSortLocal);
                pm.getMenu().add(0, 1, 0, "A-Z");
                pm.getMenu().add(0, 2, 1, "Mới nhất");
                pm.setOnMenuItemClickListener(item -> {
                    int id = item.getItemId();
                    String sortKey = id == 1 ? "name" : "modified";
                    isSortedByName = ("name".equals(sortKey));
                    applySortingPreference(sortKey);
                    applyFilter(currentQuery);
                    if (recyclerViewNotes != null) recyclerViewNotes.smoothScrollToPosition(0);
                    if (recyclerViewTasks != null) recyclerViewTasks.smoothScrollToPosition(0);
                    if (rvMindmaps != null) rvMindmaps.smoothScrollToPosition(0);
                    Toast.makeText(MainActivity.this, isSortedByName ? "Đã sắp xếp A-Z" : "Đã sắp xếp theo Thời gian", Toast.LENGTH_SHORT).show();
                    return true;
                });
                pm.show();
            });
        }

        noteList = new ArrayList<>();
        notesAdapter = new NotesAdapter(this, new ArrayList<>(), new NotesAdapter.OnNoteAction() {
            @Override
            public void onNoteClick(Note n) {
                Intent intent = new Intent(MainActivity.this, NoteEditorActivity.class);
                intent.putExtra("note_data", n);
                startActivityForResult(intent, REQ_EDIT_NOTE);
            }

            @Override
            public void onSelectionModeChange(boolean isSelectionMode) {
                layoutDeleteAction.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
                fabAdd.setVisibility(isSelectionMode ? View.GONE : View.VISIBLE);
                bottomNavigation.setVisibility(isSelectionMode ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onDeleteCountChange(int count) {
                if (count > 0) tvDeleteConfirm.setText("Xóa (" + count + ")");
                else tvDeleteConfirm.setText("Xóa");
            }
        });

        taskList = new ArrayList<>();
        tasksAdapter = new TasksAdapter(this, new ArrayList<>(), new TasksAdapter.OnTaskAction() {
            @Override
            public void onTaskClick(Task t) {
                int idx = findTaskPositionById(t.getId());
                if (idx != -1) {
                    taskList.set(idx, t);
                    if (t.isCompleted()) {
                        NotificationHelper.cancelTaskReminder(MainActivity.this, t.getId());
                    } else {
                        if (t.getScheduledTime() > System.currentTimeMillis()) {
                            logScheduleAttempt(t.getId(), t.getContent(), t.getScheduledTime());
                            requestNotificationPermissionIfNeeded();
                            NotificationHelper.scheduleTaskReminder(MainActivity.this, t.getId(), t.getContent(), t.getScheduledTime());
                        }
                    }
                    String cur = dh.getCurrentUser();
                    if (cur != null) dh.saveTasks(cur, taskList);
                }
            }

            @Override
            public void onSelectionModeChange(boolean isSelectionMode) {
                layoutDeleteAction.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
                fabAdd.setVisibility(isSelectionMode ? View.GONE : View.VISIBLE);
                bottomNavigation.setVisibility(isSelectionMode ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onDeleteCountChange(int count) {
                if (count > 0) tvDeleteConfirm.setText("Xóa (" + count + ")");
                else tvDeleteConfirm.setText("Xóa");
            }
        });

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String layoutPref = prefs.getString("pref_layout_mode", "grid");
        applyLayoutPreference(layoutPref);
        recyclerViewNotes.setAdapter(notesAdapter);

        recyclerViewTasks.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewTasks.setAdapter(tasksAdapter);

        if (btnSort != null) {
            btnSort.setOnClickListener(v -> {
                isSortedByName = !isSortedByName;
                String sortKey = isSortedByName ? "name" : "created";
                applySortingPreference(sortKey);
                applyFilter(currentQuery);
                if (recyclerViewNotes != null) recyclerViewNotes.smoothScrollToPosition(0);
                if (recyclerViewTasks != null) recyclerViewTasks.smoothScrollToPosition(0);
                if (rvMindmaps != null) rvMindmaps.smoothScrollToPosition(0);
                Toast.makeText(MainActivity.this, isSortedByName ? "Đã sắp xếp A-Z" : "Đã sắp xếp theo Thời gian", Toast.LENGTH_SHORT).show();
            });
        }

        View tabMindmaps = findViewById(R.id.tabMindmaps);
        if (tabMindmaps != null) tabMindmaps.setOnClickListener(v -> switchToMindmaps());

        rvMindmaps = findViewById(R.id.recyclerViewMindmaps);
        ImageButton btnCreateMindmap = findViewById(R.id.btnCreateMindmap);
        mindmaps = new java.util.ArrayList<>();
        mindAdapter = new MindMapAdapter(mindmaps, m -> {
             String cur = dh.getCurrentUser();
             if (cur != null) dh.saveMindMap(cur, m.data == null ? "{}" : (m.data.get("json") == null ? "{}" : m.data.get("json").toString()));
             Intent it = new Intent(MainActivity.this, SmartDiagram.class);
             it.putExtra("mindmap_id", m.id);
             startActivity(it);
        }, (m,pos) -> {
             new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this)
                     .setTitle("Xóa sơ đồ")
                     .setMessage("Bạn có chắc muốn xóa sơ đồ này không?")
                     .setPositiveButton("Xóa", (d,w) -> {
                        if (pos >=0 && pos < mindmaps.size()) {
                            mindmaps.remove(pos);
                            if (rvMindmaps.getAdapter() != null) rvMindmaps.getAdapter().notifyDataSetChanged();
                            String cur = dh.getCurrentUser(); if (cur != null) dh.saveMindMaps(cur, mindmaps);
                        }
                     })
                     .setNegativeButton("Hủy", null)
                     .show();
         });
         if (rvMindmaps != null) {
             rvMindmaps.setLayoutManager(new LinearLayoutManager(this));
             rvMindmaps.setAdapter(mindAdapter);
         }
         String cu = dh.getCurrentUser();
         if (cu != null) {
            mindmaps.clear(); mindmaps.addAll(dh.loadMindMaps(cu)); if (rvMindmaps != null && rvMindmaps.getAdapter() != null) rvMindmaps.getAdapter().notifyDataSetChanged();
         }
         if (btnCreateMindmap != null) btnCreateMindmap.setOnClickListener(v -> {
             String cur = dh.getCurrentUser(); if (cur == null) { Toast.makeText(this, "No user", Toast.LENGTH_SHORT).show(); return; }
             DataHelper.MindMap m = new DataHelper.MindMap(); m.title = "Untitled";
             Map<String,Object> data = new java.util.HashMap<>();
             try { org.json.JSONObject root = new org.json.JSONObject(); root.put("id", m.id); root.put("text","Enter topic"); root.put("children", new org.json.JSONArray()); data.put("json", root.toString()); } catch (Exception e) { data.put("json","{}"); }
             m.data = data; mindmaps.add(0,m); if (rvMindmaps != null && rvMindmaps.getAdapter() != null) rvMindmaps.getAdapter().notifyDataSetChanged(); if (cur != null) dh.saveMindMaps(cur, mindmaps);
             long saved = dh.saveMindMapEntry(cur, m.id, m.title, (String)m.data.get("json"));
             Intent it = new Intent(MainActivity.this, SmartDiagram.class); it.putExtra("mindmap_id", saved>0?saved:m.id); startActivity(it);
         });

        fabAdd.setOnClickListener(v -> {
            if (!isTaskMode) {
                Intent intent = new Intent(MainActivity.this, NoteEditorActivity.class);
                // pass the current folder as default for new notes (null means no folder)
                if (currentFolderFilter != null) intent.putExtra("default_folder", currentFolderFilter);
                startActivityForResult(intent, REQ_EDIT_NOTE);
            } else {
                showAddTaskDialog();
            }
        });

        tabNotes.setOnClickListener(v -> switchToNotes());
        tabTasks.setOnClickListener(v -> switchToTasks());

        ivSettings.setOnClickListener(v -> {
            String cur = dh.getCurrentUser();
            if (cur != null) {
                dh.saveNotes(cur, noteList);
                dh.saveTasks(cur, taskList);
            }
            Intent intent = new Intent(MainActivity.this, SettingActivity.class);
            startActivityForResult(intent, REQ_OPEN_SETTINGS);
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                currentQuery = s == null ? "" : s.toString();
                applyFilter(currentQuery);
            }
        });

        tvDeleteConfirm.setOnClickListener(v -> {
            if (notesAdapter != null && notesAdapter.isSelectionMode()) {
                List<Note> selected = notesAdapter.getSelectedNotes();
                if (selected == null || selected.isEmpty()) return;

                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Xóa ghi chú")
                        .setMessage("Bạn có chắc chắn muốn xóa những ghi chú đã chọn không?")
                        .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                for (Note n : selected) {
                                    int pos = findNotePositionById(n.getId());
                                    if (pos != -1) noteList.remove(pos);
                                }
                                notesAdapter.setSelectionMode(false);
                                layoutDeleteAction.setVisibility(View.GONE);
                                bottomNavigation.setVisibility(View.VISIBLE);
                                fabAdd.setVisibility(View.VISIBLE);
                                applyFilter(currentQuery);
                                Toast.makeText(MainActivity.this, "Đã xóa các ghi chú đã chọn", Toast.LENGTH_SHORT).show();
                                String cur = dh.getCurrentUser();
                                if (cur != null) dh.saveNotes(cur, noteList);
                            }
                        })
                        .setNegativeButton("Hủy", null)
                        .show();

            } else if (tasksAdapter != null && tasksAdapter.isSelectionMode()) {
                List<Task> selected = tasksAdapter.getSelectedTasks();
                if (selected == null || selected.isEmpty()) return;

                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Xóa nhiệm vụ")
                        .setMessage("Bạn có chắc chắn muốn xóa những nhiệm vụ đã chọn không?")
                        .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                for (Task t : selected) {
                                    int pos = findTaskPositionById(t.getId());
                                    if (pos != -1) {
                                        NotificationHelper.cancelTaskReminder(MainActivity.this, t.getId());
                                        taskList.remove(pos);
                                    }
                                }
                                tasksAdapter.setSelectionMode(false);
                                layoutDeleteAction.setVisibility(View.GONE);
                                bottomNavigation.setVisibility(View.VISIBLE);
                                fabAdd.setVisibility(View.VISIBLE);
                                applyFilter(currentQuery);
                                Toast.makeText(MainActivity.this, "Đã xóa các nhiệm vụ đã chọn", Toast.LENGTH_SHORT).show();
                                String cur2 = dh.getCurrentUser();
                                if (cur2 != null) dh.saveTasks(cur2, taskList);
                            }
                        })
                        .setNegativeButton("Hủy", null)
                        .show();
            }
        });

        tvDeleteCancel.setOnClickListener(v -> {
            if (notesAdapter != null && notesAdapter.isSelectionMode()) {
                notesAdapter.setSelectionMode(false);
            }
            if (tasksAdapter != null && tasksAdapter.isSelectionMode()) {
                tasksAdapter.setSelectionMode(false);
            }
            layoutDeleteAction.setVisibility(View.GONE);
            bottomNavigation.setVisibility(View.VISIBLE);
            fabAdd.setVisibility(View.VISIBLE);
        });

        // load folder chips dynamically
        loadFolderChips();

        switchToNotes();

        if (currentUser != null) {
            List<Note> saved = dh.loadNotes(currentUser);
            if (saved != null) {
                noteList.clear();
                noteList.addAll(saved);
            }
            List<Task> savedTasks = dh.loadTasks(currentUser);
            if (savedTasks != null) {
                taskList.clear();
                taskList.addAll(savedTasks);
            }
            applyFilter(currentQuery);
        }

        if (getIntent() != null && getIntent().getBooleanExtra("open_mindmaps", false)) {
            switchToMindmaps();
        }
    }

    private void showAddTaskDialog() {
        final EditText input = new EditText(this);
        input.setHint("Nhiệm vụ mới");
        final long[] scheduled = new long[]{0L};

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        container.setPadding(24,16,24,16);
        container.addView(input);

        final android.widget.Button btnPick = new android.widget.Button(this);
        btnPick.setText("Chọn thời gian (Không có)");
        btnPick.setAllCaps(false);
        container.addView(btnPick);

        btnPick.setOnClickListener(v -> {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            int y = cal.get(java.util.Calendar.YEAR);
            int m = cal.get(java.util.Calendar.MONTH);
            int d = cal.get(java.util.Calendar.DAY_OF_MONTH);
            android.app.DatePickerDialog dp = new android.app.DatePickerDialog(MainActivity.this, (view, year, month, dayOfMonth) -> {
                java.util.Calendar chosen = java.util.Calendar.getInstance();
                chosen.set(java.util.Calendar.YEAR, year);
                chosen.set(java.util.Calendar.MONTH, month);
                chosen.set(java.util.Calendar.DAY_OF_MONTH, dayOfMonth);
                int hour = chosen.get(java.util.Calendar.HOUR_OF_DAY);
                int minute = chosen.get(java.util.Calendar.MINUTE);
                android.app.TimePickerDialog tp = new android.app.TimePickerDialog(MainActivity.this, (timeView, hourOfDay, minuteOfHour) -> {
                    chosen.set(java.util.Calendar.HOUR_OF_DAY, hourOfDay);
                    chosen.set(java.util.Calendar.MINUTE, minuteOfHour);
                    chosen.set(java.util.Calendar.SECOND, 0);
                    scheduled[0] = chosen.getTimeInMillis();
                    java.text.DateFormat df = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
                    btnPick.setText("Nhắc: " + df.format(new java.util.Date(scheduled[0])));
                }, hour, minute, true);
                tp.show();
            }, y, m, d);
            dp.show();
        });

        new AlertDialog.Builder(this)
                .setTitle("Thêm nhiệm vụ")
                .setView(container)
                .setPositiveButton("Thêm", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            String content = input.getText().toString().trim();
                            if (!content.isEmpty()) {
                                Task t = new Task(content);
                                t.setScheduledTime(scheduled[0]);
                                taskList.add(0, t);
                                applyFilter(currentQuery);
                                String curUser = dh.getCurrentUser();
                                if ( curUser != null) dh.saveTasks(curUser, taskList);

                                if (t.getScheduledTime() > System.currentTimeMillis()) {
                                    try {
                                        logScheduleAttempt(t.getId(), t.getContent(), t.getScheduledTime());
                                        requestNotificationPermissionIfNeeded();
                                        NotificationHelper.scheduleTaskReminder(MainActivity.this, t.getId(), t.getContent(), t.getScheduledTime());
                                    } catch (Exception ex) {
                                        ex.printStackTrace();
                                        Toast.makeText(MainActivity.this, "Lỗi khi đặt nhắc: " + ex.getMessage(), Toast.LENGTH_LONG).show();
                                    }
                                }
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                            String msg = e.getClass().getSimpleName() + ": " + e.getMessage();
                            Toast.makeText(MainActivity.this, "Lỗi khi thêm nhiệm vụ: " + msg, Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private static final int REQ_POST_NOTIF = 501;
    private void requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIF);
            }
        }
    }

    private void loadFolderChips() {
        try {
            LinearLayout container = findViewById(R.id.folderChipContainer);
            if (container == null) return;
            container.removeAllViews();

            // Add the original 'All' chip (keep existing view if present)
            MaterialButton chipAll = findViewById(R.id.chipAll);
            if (chipAll == null) {
                chipAll = (MaterialButton) getLayoutInflater().inflate(R.layout.view_folder_chip, container, false);
                chipAll.setId(R.id.chipAll);
                chipAll.setText("Tất cả");
            }
            chipAll.setOnClickListener(v -> {
                currentFolderFilter = null; // show all
                applyFilter(currentQuery);
            });
            container.addView(chipAll);

            // add stored folders as chips (use same style as original)
            String curUser = dh.getCurrentUser();
            java.util.List<String> folders = dh.loadFolders(curUser);
            if (folders == null) folders = new java.util.ArrayList<>();
            for (String f : folders) {
                if (f == null) continue;
                String name = f;
                if ("All".equalsIgnoreCase(name)) continue; // skip duplicate All

                MaterialButton c = (MaterialButton) getLayoutInflater().inflate(R.layout.view_folder_chip, container, false);
                c.setText(name);
                c.setTag(name);
                c.setOnClickListener(v -> {
                    String folderName = (String) v.getTag();
                    currentFolderFilter = folderName;
                    applyFilter(currentQuery);
                });
                container.addView(c);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private int dpToPx(int dp) {
        float scale = getResources().getDisplayMetrics().density;
        return (int) (dp * scale + 0.5f);
    }

    private void applyFilter(String query) {
        String q = query == null ? "" : query.toLowerCase().trim();

        if (!isTaskMode) {
            List<Note> filtered = new ArrayList<>();
            for (Note n : noteList) {
                // filter by folder first
                if (currentFolderFilter != null && !currentFolderFilter.equalsIgnoreCase("All")) {
                    String nf = n.getFolder();
                    String display = nf == null ? "" : nf;
                    if (!display.equals(currentFolderFilter)) continue;
                }

                if (q.isEmpty()) {
                    filtered.add(n);
                } else {
                    String title = n.getTitle() == null ? "" : n.getTitle();
                    if (title.toLowerCase().contains(q)) filtered.add(n);
                }
            }
            notesAdapter.filterList(filtered);
        } else {
            List<Task> filtered = new ArrayList<>();
            if (q.isEmpty()) filtered.addAll(taskList);
            else {
                for (Task t : taskList) {
                    String content = t.getContent() == null ? "" : t.getContent();
                    if (content.toLowerCase().contains(q)) filtered.add(t);
                }
            }
            tasksAdapter.updateTasks(filtered);
        }
    }

    private void switchToNotes() {
        isTaskMode = false;
        if (notesContainer != null) notesContainer.setVisibility(View.VISIBLE);
         recyclerViewTasks.setVisibility(View.GONE);
         View mindmapContainer = findViewById(R.id.mindmapContainer);
         if (mindmapContainer != null) mindmapContainer.setVisibility(View.GONE);
         tasksAdapter.setSelectionMode(false);
         findViewById(R.id.tvMainTitle).setVisibility(View.VISIBLE);
         ((TextView)findViewById(R.id.tvMainTitle)).setText("Ghi chú");
         etSearch.setHint("Tìm kiếm ghi chú");
         layoutDeleteAction.setVisibility(View.GONE);
         fabAdd.setVisibility(View.VISIBLE);
         bottomNavigation.setVisibility(View.VISIBLE);
         applyFilter(currentQuery);
    }

    private void switchToTasks() {
        isTaskMode = true;
        if (notesContainer != null) notesContainer.setVisibility(View.GONE);
         recyclerViewTasks.setVisibility(View.VISIBLE);
         View mindmapContainer = findViewById(R.id.mindmapContainer);
         if (mindmapContainer != null) mindmapContainer.setVisibility(View.GONE);
         notesAdapter.setSelectionMode(false);
         ((TextView)findViewById(R.id.tvMainTitle)).setText("Nhiệm vụ");
         etSearch.setHint("Tìm kiếm nhiệm vụ");
         layoutDeleteAction.setVisibility(View.GONE);
         fabAdd.setVisibility(View.VISIBLE);
         bottomNavigation.setVisibility(View.VISIBLE);
         applyFilter(currentQuery);
    }

    private void switchToMindmaps() {
        View mindmapContainer = findViewById(R.id.mindmapContainer);
        if (mindmapContainer != null) mindmapContainer.setVisibility(View.VISIBLE);
        if (notesContainer != null) notesContainer.setVisibility(View.GONE);
        if (recyclerViewTasks != null) recyclerViewTasks.setVisibility(View.GONE);
        ((TextView)findViewById(R.id.tvMainTitle)).setText("Sơ đồ");
        etSearch.setHint("");
        layoutDeleteAction.setVisibility(View.GONE);
        fabAdd.setVisibility(View.GONE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_EDIT_NOTE) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra("note_result")) {
                Note returned = (Note) data.getSerializableExtra("note_result");
                if (returned != null) {
                    int existingIndex = findNotePositionById(returned.getId());
                    if (existingIndex != -1) {
                        noteList.set(existingIndex, returned);
                        if (existingIndex != 0) {
                            Note moved = noteList.remove(existingIndex);
                            noteList.add(0, moved);
                        }
                        Toast.makeText(this, "Ghi chú đã được cập nhật", Toast.LENGTH_SHORT).show();
                    } else {
                        noteList.add(0, returned);
                        Toast.makeText(this, "Ghi chú mới đã được tạo", Toast.LENGTH_SHORT).show();
                    }
                    if (isSortedByName) {
                        Collections.sort(noteList, new Comparator<Note>() {
                            @Override
                            public int compare(Note o1, Note o2) {
                                String t1 = o1.getTitle() == null ? "" : o1.getTitle();
                                String t2 = o2.getTitle() == null ? "" : o2.getTitle();
                                return t1.compareToIgnoreCase(t2);
                            }
                        });
                    } else {
                        Collections.sort(noteList, (n1, n2) -> Long.compare(n2.getId(), n1.getId()));
                    }
                    applyFilter(currentQuery);
                    String curUser = dh.getCurrentUser();
                    if( curUser != null) dh.saveNotes(curUser, noteList);
                }
            } else if (resultCode == NoteEditorActivity.RESULT_DELETE && data != null && data.hasExtra("note_data")) {
                Note deleted = (Note) data.getSerializableExtra("note_data");
                if (deleted != null) {
                    int pos = findNotePositionById(deleted.getId());
                    if (pos != -1) {
                        noteList.remove(pos);
                        applyFilter(currentQuery);
                        Toast.makeText(this, "Ghi chú đã được xóa", Toast.LENGTH_SHORT).show();
                        String curUser = dh.getCurrentUser();
                        if (curUser != null) dh.saveNotes(curUser, noteList);
                    }
                }
            }
        }

        if (requestCode == REQ_OPEN_SETTINGS) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra("action")) {
                String action = data.getStringExtra("action");
                if ("LOGOUT".equals(action)) {
                    DataHelper dh = new DataHelper(this);
                    String cur = dh.getCurrentUser();
                    if (cur != null) {
                        dh.saveNotes(cur, noteList);
                        dh.saveTasks(cur, taskList);
                        dh.clearCurrentUser();
                    }

                    Intent it = new Intent(MainActivity.this, SecurityActivity.class);
                    it.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(it);

                } else if ("FONT_CHANGED".equals(action)) {
                    String fontKey = data.getStringExtra("font");
                    if (fontKey == null) fontKey = "medium";
                    if (notesAdapter != null) notesAdapter.setFontKey(fontKey);

                } else if ("SORT_CHANGED".equals(action)) {
                    String sortKey = data.getStringExtra("sort");
                    if (sortKey == null) sortKey = "created";
                    applySortingPreference(sortKey);
                    applyFilter(currentQuery);
                } else if ("LAYOUT_CHANGED".equals(action)) {
                    String layoutKey = data.getStringExtra("layout");
                    if (layoutKey == null) layoutKey = "grid";
                    applyLayoutPreference(layoutKey);
                 } else if ("THEME_CHANGED".equals(action)) {
                    // recreate activity to apply theme change
                    recreate();
                 }
             }
         }

        // Handle folder selection
        if (requestCode == 303) {
            if (resultCode == RESULT_OK && data != null && data.hasExtra("selected_folder")) {
                String folder = data.getStringExtra("selected_folder");
                if (folder != null) {
                    // apply folder filter and refresh chips
                    currentFolderFilter = folder.equalsIgnoreCase("All") ? null : folder;
                    Toast.makeText(this, "Chọn thư mục: " + folder, Toast.LENGTH_SHORT).show();
                    applyFilter(currentQuery);
                }
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String font = prefs.getString("pref_font_size", "medium");
        String sortBy = prefs.getString("pref_sort_by", "created");
        String layoutPref2 = prefs.getString("pref_layout_mode", "grid");

        if (notesAdapter != null) notesAdapter.setFontKey(font);

        applySortingPreference(sortBy);

        applyLayoutPreference(layoutPref2);

        // reload folder chips to pick up changes
        loadFolderChips();

        applyFilter(currentQuery);

        String curUser = dh.getCurrentUser();
        if (curUser != null && mindmaps != null && mindAdapter != null && rvMindmaps != null) {
            mindmaps.clear();
            mindmaps.addAll(dh.loadMindMaps(curUser));
            if (rvMindmaps.getAdapter() != null) rvMindmaps.getAdapter().notifyDataSetChanged();
        }

        if (curUser != null) {
            List<Task> savedTasks = dh.loadTasks(curUser);
            if (savedTasks != null) {
                for (Task t : savedTasks) {
                    if (t.getScheduledTime() > System.currentTimeMillis()) {
                        logScheduleAttempt(t.getId(), t.getContent(), t.getScheduledTime());
                        NotificationHelper.scheduleTaskReminder(this, t.getId(), t.getContent(), t.getScheduledTime());
                    }
                }
            }
        }
    }

    private void logScheduleAttempt(long taskId, String content, long whenMillis) {
        try {
            java.io.File f = new java.io.File(getFilesDir(), "schedule_attempts.txt");
            java.io.FileOutputStream fos = new java.io.FileOutputStream(f, true);
            try {
                String line = new Date() + " | SDK=" + android.os.Build.VERSION.SDK_INT + " | taskId=" + taskId + " | when=" + whenMillis + " | content=" + (content==null?"":content) + "\n";
                fos.write(line.getBytes("UTF-8"));
            } finally {
                try { fos.close(); } catch (IOException ignored) {}
            }
        } catch (Exception ignored) {}
    }

    private void applySortingPreference(String sortBy) {
        if (noteList == null) return;

        if ("modified".equals(sortBy)) {
            final SimpleDateFormat df = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
            Collections.sort(noteList, new Comparator<Note>() {
                @Override
                public int compare(Note o1, Note o2) {
                    try {
                        Date d1 = df.parse(o1.getTimestamp());
                        Date d2 = df.parse(o2.getTimestamp());
                        if (d1 == null || d2 == null) return Long.compare(o2.getId(), o1.getId());
                        return d2.compareTo(d1);
                    } catch (ParseException | NullPointerException e) {
                        return Long.compare(o2.getId(), o1.getId());
                    }
                }
            });
        } else if ("created".equals(sortBy)) {
            Collections.sort(noteList, (n1, n2) -> Long.compare(n2.getId(), n1.getId()));
        } else if ("name".equals(sortBy)) {
            Collections.sort(noteList, (n1, n2) -> safeCompare(n1.getTitle(), n2.getTitle()));
        }

        // Sort tasks if present
        if (taskList != null) {
            if ("name".equals(sortBy)) {
                Collections.sort(taskList, (t1, t2) -> safeCompare(t1.getContent(), t2.getContent()));
            } else {
                // default to newest first using id
                Collections.sort(taskList, (t1, t2) -> Long.compare(t2.getId(), t1.getId()));
            }
        }

        // Sort mindmaps if present
        if (mindmaps != null) {
            if ("name".equals(sortBy)) {
                Collections.sort(mindmaps, (m1, m2) -> safeCompare(m1.title, m2.title));
            } else {
                Collections.sort(mindmaps, (m1, m2) -> Long.compare(m2.id, m1.id));
            }
        }

        // Notify adapters
        if (notesAdapter != null) notesAdapter.notifyDataSetChanged();
        if (tasksAdapter != null) tasksAdapter.notifyDataSetChanged();
        if (mindAdapter != null) mindAdapter.notifyDataSetChanged();
    }

    // helper for null-safe, case-insensitive string compare
    private int safeCompare(String a, String b) {
        String sa = a == null ? "" : a;
        String sb = b == null ? "" : b;
        return sa.compareToIgnoreCase(sb);
    }

    private void applyLayoutPreference(String layoutPref) {
        if (recyclerViewNotes == null) return;
        if ("list".equals(layoutPref)) {
            LinearLayoutManager lm = new LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false);
            recyclerViewNotes.setLayoutManager(lm);
        } else {
            StaggeredGridLayoutManager sgm = new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL);
            recyclerViewNotes.setLayoutManager(sgm);
        }
        if (notesAdapter != null) notesAdapter.notifyDataSetChanged();
    }

    private int findNotePositionById(long id) {
        for (int i = 0; i < noteList.size(); i++) if (noteList.get(i).getId() == id) return i;
        return -1;
    }

    private int findTaskPositionById(long id) {
        for (int i = 0; i < taskList.size(); i++) if (taskList.get(i).getId() == id) return i;
        return -1;
    }

    private void applySavedTheme() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String theme = prefs.getString("pref_theme", "dark");
        switch (theme) {
            case "dark":
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case "light":
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
        }
    }
}

