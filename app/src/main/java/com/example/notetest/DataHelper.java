package com.example.notetest;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DataHelper {
    private static final String TAG = "DataHelper";
    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_CURRENT_USER = "KEY_CURRENT_USER";
    private static final String KEY_SETTINGS = "KEY_SETTINGS";
    private static final String KEY_USER_PROFILES = "KEY_USER_PROFILES";

    private static final String DB_NAME = "notetest.db";
    private static final int DB_VERSION = 3;
    private static final String TABLE_USERS = "users";
    private static final String COL_USER_ID = "id";
    private static final String COL_USER_NAME = "name";
    private static final String COL_USER_EMAIL = "email";
    private static final String COL_USER_PASS = "password_hash";

    private static final String TABLE_NOTES = "notes";
    private static final String COL_NOTE_ID = "id";
    private static final String COL_NOTE_USER_EMAIL = "user_email";
    private static final String COL_NOTE_TITLE = "title";
    private static final String COL_NOTE_CONTENT = "content";
    private static final String COL_NOTE_TIMESTAMP = "timestamp";
    private static final String COL_NOTE_AUDIO = "audio_paths";
    private static final String COL_NOTE_FOLDER = "folder_name";

    private static final String TABLE_MINDMAPS = "mindmaps";
    private static final String COL_MINDMAP_ID = "id";
    private static final String COL_MINDMAP_USER = "user_email";
    private static final String COL_MINDMAP_TITLE = "title";
    private static final String COL_MINDMAP_JSON = "json";

    // New: tasks table + columns
    private static final String TABLE_TASKS = "tasks";
    private static final String COL_TASK_ID = "id";
    private static final String COL_TASK_USER = "user_email";
    private static final String COL_TASK_CONTENT = "content";
    private static final String COL_TASK_COMPLETED = "is_completed";
    private static final String COL_TASK_SCHEDULED = "scheduled_time";

    private final Context context;
    private final SharedPreferences prefs;
    private final DBInner dbInner;

    public DataHelper(Context ctx) {
        this.context = ctx.getApplicationContext();
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.dbInner = new DBInner(this.context);
        // Ensure folder column exists for existing databases (defensive migration)
        ensureFolderColumnExists();
    }

    // Defensive check: make sure notes table has folder_name column; if not, add it.
    private void ensureFolderColumnExists() {
        try {
            SQLiteDatabase db = dbInner.getReadableDatabase();
            Cursor c = db.rawQuery("PRAGMA table_info(" + TABLE_NOTES + ")", null);
            boolean hasFolder = false;
            if (c != null) {
                while (c.moveToNext()) {
                    String name = c.getString(c.getColumnIndexOrThrow("name"));
                    if (COL_NOTE_FOLDER.equals(name)) { hasFolder = true; break; }
                }
                c.close();
            }
            if (!hasFolder) {
                try {
                    db.execSQL("ALTER TABLE " + TABLE_NOTES + " ADD COLUMN " + COL_NOTE_FOLDER + " TEXT");
                    Log.d(TAG, "Added missing column '" + COL_NOTE_FOLDER + "' to notes table");
                } catch (Exception e) {
                    Log.w(TAG, "Failed to add folder column during ensure check", e);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "ensureFolderColumnExists check failed", e);
        }
    }

    private static class DBInner extends SQLiteOpenHelper {
        DBInner(Context c) { super(c, DB_NAME, null, DB_VERSION); }
        @Override
        public void onCreate(SQLiteDatabase db) {
            String createUsers = "CREATE TABLE " + TABLE_USERS + " ("
                    + COL_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + COL_USER_NAME + " TEXT,"
                    + COL_USER_EMAIL + " TEXT UNIQUE,"
                    + COL_USER_PASS + " TEXT" + ");";
            db.execSQL(createUsers);

            String createNotes = "CREATE TABLE " + TABLE_NOTES + " ("
                    + COL_NOTE_ID + " INTEGER PRIMARY KEY,"
                    + COL_NOTE_USER_EMAIL + " TEXT,"
                    + COL_NOTE_TITLE + " TEXT,"
                    + COL_NOTE_CONTENT + " TEXT,"
                    + COL_NOTE_TIMESTAMP + " TEXT,"
                    + COL_NOTE_AUDIO + " TEXT,"
                    + COL_NOTE_FOLDER + " TEXT" + ");";
            db.execSQL(createNotes);

            String createMindmaps = "CREATE TABLE " + TABLE_MINDMAPS + " ("
                    + COL_MINDMAP_ID + " INTEGER PRIMARY KEY,"
                    + COL_MINDMAP_USER + " TEXT,"
                    + COL_MINDMAP_TITLE + " TEXT,"
                    + COL_MINDMAP_JSON + " TEXT" + ");";
            db.execSQL(createMindmaps);

            // Create tasks table (new behavior: persist tasks in SQLite)
            String createTasks = "CREATE TABLE IF NOT EXISTS " + TABLE_TASKS + " ("
                    + COL_TASK_ID + " INTEGER PRIMARY KEY,"
                    + COL_TASK_USER + " TEXT,"
                    + COL_TASK_CONTENT + " TEXT,"
                    + COL_TASK_COMPLETED + " INTEGER,"
                    + COL_TASK_SCHEDULED + " INTEGER" + ");";
            db.execSQL(createTasks);
        }
        @Override
        public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
            if (oldV < 2) {
                String createNotes = "CREATE TABLE IF NOT EXISTS " + TABLE_NOTES + " ("
                        + COL_NOTE_ID + " INTEGER PRIMARY KEY,"
                        + COL_NOTE_USER_EMAIL + " TEXT,"
                        + COL_NOTE_TITLE + " TEXT,"
                        + COL_NOTE_CONTENT + " TEXT,"
                        + COL_NOTE_TIMESTAMP + " TEXT,"
                        + COL_NOTE_AUDIO + " TEXT" + ");";
                db.execSQL(createNotes);
            }
            if (oldV < 3) {
                String createMindmaps = "CREATE TABLE IF NOT EXISTS " + TABLE_MINDMAPS + " ("
                        + COL_MINDMAP_ID + " INTEGER PRIMARY KEY,"
                        + COL_MINDMAP_USER + " TEXT,"
                        + COL_MINDMAP_TITLE + " TEXT,"
                        + COL_MINDMAP_JSON + " TEXT" + ");";
                db.execSQL(createMindmaps);

                // Ensure tasks table exists on upgrades (safe to run multiple times)
                String createTasks = "CREATE TABLE IF NOT EXISTS " + TABLE_TASKS + " ("
                        + COL_TASK_ID + " INTEGER PRIMARY KEY,"
                        + COL_TASK_USER + " TEXT,"
                        + COL_TASK_CONTENT + " TEXT,"
                        + COL_TASK_COMPLETED + " INTEGER,"
                        + COL_TASK_SCHEDULED + " INTEGER" + ");";
                db.execSQL(createTasks);
            }

            // Ensure older databases get the folder_name column if it didn't exist previously.
            // Use ALTER TABLE wrapped in try/catch because some older DBs may already have it.
            try {
                db.execSQL("ALTER TABLE " + TABLE_NOTES + " ADD COLUMN " + COL_NOTE_FOLDER + " TEXT");
            } catch (Exception ignored) {
                // column already exists or other issue - ignore to keep upgrade safe
            }
        }
    }

    private String hashPassword(String password) {
        if (password == null) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(password.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            Log.e(TAG, "hash error", e);
            return null;
        }
    }

    public boolean addUserToDb(String name, String email, String password) {
        if (email == null || password == null) return false;
        if (userExistsInDb(email)) return false;
        String hash = hashPassword(password);
        if (hash == null) return false;
        SQLiteDatabase db = dbInner.getWritableDatabase();
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put(COL_USER_NAME, name == null ? "" : name);
        cv.put(COL_USER_EMAIL, email);
        cv.put(COL_USER_PASS, hash);
        long id = db.insert(TABLE_USERS, null, cv);
        return id != -1;
    }

    public boolean userExistsInDb(String email) {
        if (email == null) return false;
        SQLiteDatabase db = dbInner.getReadableDatabase();
        Cursor c = db.query(TABLE_USERS, new String[]{COL_USER_ID}, COL_USER_EMAIL + "=?", new String[]{email}, null, null, null);
        boolean exists = false;
        if (c != null) {
            exists = c.getCount() > 0;
            c.close();
        }
        return exists;
    }

    public boolean authenticateDb(String email, String password) {
        if (email == null || password == null) return false;
        SQLiteDatabase db = dbInner.getReadableDatabase();
        Cursor c = db.query(TABLE_USERS, new String[]{COL_USER_PASS}, COL_USER_EMAIL + "=?", new String[]{email}, null, null, null);
        if (c == null) return false;
        if (!c.moveToFirst()) { c.close(); return false; }
        String stored = c.getString(0); c.close();
        String hash = hashPassword(password); if (hash == null) return false;
        return stored.equals(hash);
    }

    public String getUserNameFromDb(String email) {
        if (email == null) return null;
        SQLiteDatabase db = dbInner.getReadableDatabase();
        Cursor c = db.query(TABLE_USERS, new String[]{COL_USER_NAME}, COL_USER_EMAIL + "=?", new String[]{email}, null, null, null);
        if (c == null) return null;
        if (!c.moveToFirst()) { c.close(); return null; }
        String name = c.getString(0); c.close(); return name;
    }

    public boolean updatePasswordInDb(String email, String newPassword) {
        if (email == null || newPassword == null) return false;
        if (!userExistsInDb(email)) return false;
        String hash = hashPassword(newPassword); if (hash == null) return false;
        SQLiteDatabase db = dbInner.getWritableDatabase();
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put(COL_USER_PASS, hash);
        int rows = db.update(TABLE_USERS, cv, COL_USER_EMAIL + "=?", new String[]{email});
        return rows > 0;
    }

    public boolean hasAnyUserInDb() {
        SQLiteDatabase db = dbInner.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_USERS, null);
        boolean any = false;
        if (c != null) {
            if (c.moveToFirst()) any = c.getInt(0) > 0;
            c.close();
        }
        return any;
    }

    public void setCurrentUser(String email) {
        prefs.edit().putString(KEY_CURRENT_USER, email).apply();
    }

    public String getCurrentUser() {
        return prefs.getString(KEY_CURRENT_USER, null);
    }

    public void clearCurrentUser() {
        prefs.edit().remove(KEY_CURRENT_USER).apply();
    }

    private File getUserDir(String email) {
        if (email == null) email = "anonymous";
        String safe = email.replaceAll("[^A-Za-z0-9]", "_");
        File dir = new File(context.getFilesDir(), "user_data_" + safe);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private synchronized void writeStringToFile(File f, String json) {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(f))) {
            bw.write(json == null ? "" : json);
            bw.flush();
        } catch (IOException e) {
            Log.e(TAG, "writeStringToFile error: " + e.getMessage(), e);
        }
    }

    private synchronized String readStringFromFile(File f) {
        if (!f.exists()) return null;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (IOException e) {
            Log.e(TAG, "readStringFromFile error: " + e.getMessage(), e);
            return null;
        }
    }

    private File notesFileFor(String email) { return new File(getUserDir(email), "notes.json"); }

    private android.content.ContentValues noteToContentValues(Note n, String userEmail) {
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put(COL_NOTE_ID, n.getId());
        cv.put(COL_NOTE_USER_EMAIL, userEmail);
        cv.put(COL_NOTE_TITLE, n.getTitle());
        cv.put(COL_NOTE_CONTENT, n.getContent());
        cv.put(COL_NOTE_TIMESTAMP, n.getTimestamp());
        JSONArray a = new JSONArray();
        List<String> ap = n.getAudioPaths();
        if (ap != null) {
            for (String p : ap) a.put(p);
        }
        cv.put(COL_NOTE_AUDIO, a.toString());
        cv.put(COL_NOTE_FOLDER, n.getFolder());
        return cv;
    }

    public List<Note> loadNotes(String email) {
        List<Note> out = new ArrayList<>();
        if (email == null) return out;
        SQLiteDatabase db = dbInner.getReadableDatabase();
        Cursor c = db.query(TABLE_NOTES, new String[]{COL_NOTE_ID, COL_NOTE_TITLE, COL_NOTE_CONTENT, COL_NOTE_TIMESTAMP, COL_NOTE_AUDIO, COL_NOTE_FOLDER}, COL_NOTE_USER_EMAIL + "=?", new String[]{email}, null, null, COL_NOTE_ID + " DESC");
        if (c != null) {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String title = c.getString(1);
                String content = c.getString(2);
                String timestamp = c.getString(3);
                String audioJson = c.getString(4);
                String folderName = null;
                try { folderName = c.getString(5); } catch (Exception ignored) {}
                Note n = new Note(title == null ? "" : title, content == null ? "" : content, timestamp == null ? "" : timestamp);
                n.setId(id);
                if (folderName != null && !folderName.isEmpty()) n.setFolder(folderName);
                if (audioJson != null && !audioJson.isEmpty()) {
                    try {
                        JSONArray arr = new JSONArray(audioJson);
                        List<String> paths = new ArrayList<>();
                        for (int i=0;i<arr.length();i++) paths.add(arr.optString(i));
                        n.setAudioPaths(paths);
                    } catch (JSONException e) {
                        Log.e(TAG, "loadNotes parse audio JSON error: " + e.getMessage(), e);
                    }
                }
                out.add(n);
            }
            c.close();
        }

        if (out.isEmpty()) {
            String s = readStringFromFile(notesFileFor(email));
            if (s != null && !s.isEmpty()) {
                try {
                    JSONArray arr = new JSONArray(s);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        String title = o.optString("title", "");
                        String content = o.optString("content", "");
                        String timestamp = o.optString("timestamp", "");
                        Note n = new Note(title, content, timestamp);
                        long id = o.optLong("id", -1);
                        if (id != -1) n.setId(id);
                        JSONArray ap = o.optJSONArray("audioPaths");
                        if (ap != null) {
                            List<String> paths = new ArrayList<>();
                            for (int j=0;j<ap.length();j++) paths.add(ap.optString(j, null));
                            n.setAudioPaths(paths);
                        }
                        // backward compatible: folder in JSON
                        String folderName = o.optString("folder", null);
                        if (folderName != null && !folderName.isEmpty()) n.setFolder(folderName);
                        out.add(n);
                    }
                    if (!out.isEmpty()) saveNotes(email, out);
                } catch (JSONException e) {
                    Log.e(TAG, "loadNotes fallback JSON error: " + e.getMessage(), e);
                }
            }
        }
        return out;
    }

    public void saveNotes(String email, List<Note> notes) {
        if (email == null) return;
        SQLiteDatabase db = dbInner.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_NOTES, COL_NOTE_USER_EMAIL + "=?", new String[]{email});

            if (notes != null) {
                for (Note n : notes) {
                    android.content.ContentValues cv = noteToContentValues(n, email);
                    db.insertWithOnConflict(TABLE_NOTES, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                }
            }
            db.setTransactionSuccessful();
        } catch (Exception e) {
            Log.e(TAG, "saveNotes DB error: " + e.getMessage(), e);
        } finally {
            db.endTransaction();
        }

        try {
            JSONArray arr = new JSONArray();
            if (notes != null) {
                for (Note n : notes) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("id", n.getId());
                        o.put("title", n.getTitle());
                        o.put("content", n.getContent());
                        o.put("timestamp", n.getTimestamp());
                        List<String> ap = n.getAudioPaths();
                        if (ap != null) {
                            JSONArray aap = new JSONArray();
                            for (String p : ap) aap.put(p);
                            o.put("audioPaths", aap);
                        } else {
                            o.put("audioPaths", new JSONArray());
                        }
                        o.put("folder", n.getFolder() == null ? JSONObject.NULL : n.getFolder());
                    } catch (JSONException e) {
                        Log.e(TAG, "saveNotes JSON build error (backup): " + e.getMessage(), e);
                    }
                    arr.put(o);
                }
            }
            writeStringToFile(notesFileFor(email), arr.toString());
        } catch (Exception ignored) {}
    }

    // Store list of folder names per user
    private File foldersFileFor(String email) { return new File(getUserDir(email), "folders.json"); }

    public List<String> loadFolders(String email) {
        List<String> out = new ArrayList<>();
        if (email == null) return out;
        File f = foldersFileFor(email);
        String s = readStringFromFile(f);
        if (s != null && !s.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(s);
                for (int i=0;i<arr.length();i++) {
                    String v = arr.optString(i, null);
                    if (v != null && !v.isEmpty()) out.add(v);
                }
            } catch (Exception e) { Log.e(TAG, "loadFolders parse error", e); }
        }
        return out;
    }

    public void saveFolders(String email, List<String> folders) {
        if (email == null) return;
        try {
            JSONArray arr = new JSONArray();
            if (folders != null) {
                for (String f : folders) arr.put(f == null ? JSONObject.NULL : f);
            }
            writeStringToFile(foldersFileFor(email), arr.toString());
        } catch (Exception e) { Log.e(TAG, "saveFolders error", e); }
    }

    private File tasksFileFor(String email) { return new File(getUserDir(email), "tasks.json"); }

    private File mindMapFileFor(String email) { return new File(getUserDir(email), "mindmap.json"); }

    public String loadMindMap(String email) {
        File f = mindMapFileFor(email);
        String s = readStringFromFile(f);
        return s == null ? null : s;
    }

    public void saveMindMap(String email, String json) {
        if (email == null) return;
        File f = mindMapFileFor(email);
        writeStringToFile(f, json == null ? "" : json);
    }

    // New helper: convert Task to ContentValues for DB storage
    private android.content.ContentValues taskToContentValues(Task t, String userEmail) {
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put(COL_TASK_ID, t.getId());
        cv.put(COL_TASK_USER, userEmail);
        cv.put(COL_TASK_CONTENT, t.getContent());
        cv.put(COL_TASK_COMPLETED, t.isCompleted() ? 1 : 0);
        cv.put(COL_TASK_SCHEDULED, t.getScheduledTime());
        return cv;
    }

    public List<Task> loadTasks(String email) {
        List<Task> out = new ArrayList<>();
        if (email == null) return out;

        // Try loading from SQLite DB first
        try {
            SQLiteDatabase db = dbInner.getReadableDatabase();
            Cursor c = db.query(TABLE_TASKS, new String[]{COL_TASK_ID, COL_TASK_CONTENT, COL_TASK_COMPLETED, COL_TASK_SCHEDULED}, COL_TASK_USER + "=?", new String[]{email}, null, null, COL_TASK_ID + " DESC");
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    String content = c.getString(1);
                    boolean completed = c.getInt(2) == 1;
                    long sched = c.getLong(3);
                    Task t = new Task(content == null ? "" : content);
                    t.setId(id);
                    t.setCompleted(completed);
                    t.setScheduledTime(sched);
                    out.add(t);
                }
                c.close();
            }
        } catch (Exception e) {
            Log.e(TAG, "loadTasks DB error: " + e.getMessage(), e);
        }

        // If DB had no tasks, fall back to the file-based backup (and migrate to DB)
        if (out.isEmpty()) {
            String s = readStringFromFile(tasksFileFor(email));
            if (s == null || s.isEmpty()) return out;
            try {
                JSONArray arr = new JSONArray(s);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String content = o.optString("content", "");
                    Task t = new Task(content == null ? "" : content);
                    long id = o.optLong("id", -1);
                    if (id != -1) t.setId(id);
                    t.setCompleted(o.optBoolean("isCompleted", false));
                    long sched = o.optLong("scheduledTime", 0L);
                    t.setScheduledTime(sched);
                    out.add(t);
                }
                if (!out.isEmpty()) saveTasks(email, out); // migrate to DB
            } catch (JSONException e) {
                Log.e(TAG, "loadTasks JSON error: " + e.getMessage(), e);
            }
        }

        return out;
    }

    public void saveTasks(String email, List<Task> tasks) {
        if (email == null) return;

        // Persist to SQLite DB
        try {
            SQLiteDatabase db = dbInner.getWritableDatabase();
            db.beginTransaction();
            try {
                db.delete(TABLE_TASKS, COL_TASK_USER + "=?", new String[]{email});
                if (tasks != null) {
                    for (Task t : tasks) {
                        android.content.ContentValues cv = taskToContentValues(t, email);
                        db.insertWithOnConflict(TABLE_TASKS, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                    }
                }
                db.setTransactionSuccessful();
            } catch (Exception e) {
                Log.e(TAG, "saveTasks DB error: " + e.getMessage(), e);
            } finally {
                db.endTransaction();
            }
        } catch (Exception e) {
            Log.e(TAG, "saveTasks DB open error: " + e.getMessage(), e);
        }

        // Still write the JSON backup file (keeps previous behavior and offline inspectability)
        JSONArray arr = new JSONArray();
        if (tasks != null) {
            for (Task t : tasks) {
                JSONObject o = new JSONObject();
                try {
                    o.put("id", t.getId());
                    o.put("content", t.getContent());
                    o.put("isCompleted", t.isCompleted());
                    o.put("scheduledTime", t.getScheduledTime());
                } catch (JSONException e) {
                    Log.e(TAG, "saveTasks JSON build error: " + e.getMessage(), e);
                }
                arr.put(o);
            }
        }
        writeStringToFile(tasksFileFor(email), arr.toString());
    }

    public static class Drawing {
        public long id = System.currentTimeMillis();
        public String title;
        public String imageBase64;
    }

    private File drawingsFileFor(String email) { return new File(getUserDir(email), "drawings.json"); }

    public List<Drawing> loadDrawings(String email) {
        String s = readStringFromFile(drawingsFileFor(email));
        List<Drawing> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(s);
            for (int i=0;i<arr.length();i++){
                JSONObject o = arr.optJSONObject(i);
                if (o==null) continue;
                Drawing d = new Drawing();
                d.id = o.optLong("id", d.id);
                d.title = o.optString("title", "");
                d.imageBase64 = o.optString("imageBase64", "");
                out.add(d);
            }
        } catch (JSONException e){
            Log.e(TAG, "loadDrawings error: "+e.getMessage(), e);
        }
        return out;
    }

    public void saveDrawings(String email, List<Drawing> drawings) {
        JSONArray arr = new JSONArray();
        if (drawings != null) {
            for (Drawing d : drawings) {
                JSONObject o = new JSONObject();
                try {
                    o.put("id", d.id);
                    o.put("title", d.title);
                    o.put("imageBase64", d.imageBase64);
                } catch (JSONException e) {
                    Log.e(TAG, "saveDrawings JSON build error: " + e.getMessage(), e);
                }
                arr.put(o);
            }
        }
        writeStringToFile(drawingsFileFor(email), arr.toString());
    }

    public static class MindMap {
        public long id = System.currentTimeMillis();
        public String title;
        public Map<String,Object> data = new HashMap<>();
    }

    private File mindmapsFileFor(String email) { return new File(getUserDir(email), "mindmaps.json"); }

    public List<MindMap> loadMindMaps(String email) {
        List<MindMap> out = new ArrayList<>();
        if (email == null) return out;
        try {
            SQLiteDatabase db = dbInner.getReadableDatabase();
            Cursor c = db.query(TABLE_MINDMAPS, new String[]{COL_MINDMAP_ID, COL_MINDMAP_TITLE, COL_MINDMAP_JSON}, COL_MINDMAP_USER + "=?", new String[]{email}, null, null, COL_MINDMAP_ID + " DESC");
            if (c != null) {
                while (c.moveToNext()) {
                    MindMap m = new MindMap();
                    m.id = c.getLong(0);
                    m.title = c.getString(1);
                    String json = c.getString(2);
                    Map<String,Object> data = new HashMap<>();
                    if (json != null) data.put("json", json);
                    m.data = data;
                    out.add(m);
                }
                c.close();
            }
        } catch (Exception e) {
            Log.e(TAG, "loadMindMaps DB error: " + e.getMessage(), e);
        }

        if (out.isEmpty()) {
            String s = readStringFromFile(mindmapsFileFor(email));
            if (s != null && !s.isEmpty()) {
                try {
                    JSONArray arr = new JSONArray(s);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        MindMap m = new MindMap();
                        m.id = o.optLong("id", m.id);
                        m.title = o.optString("title", "");
                        JSONObject dataObj = o.optJSONObject("data");
                        Map<String,Object> map = new HashMap<>();
                        if (dataObj != null) {
                            JSONArray names = dataObj.names();
                            if (names != null) {
                                for (int j=0;j<names.length();j++) {
                                    String key = names.optString(j);
                                    Object val = dataObj.opt(key);
                                    map.put(key, val);
                                }
                            }
                        }
                        m.data = map;
                        out.add(m);
                    }
                    if (!out.isEmpty()) saveMindMaps(email, out);
                } catch (JSONException e) {
                    Log.e(TAG, "loadMindMaps fallback JSON error: " + e.getMessage(), e);
                }
            }
        }
        return out;
    }

    public void saveMindMaps(String email, List<MindMap> maps) {
        if (email == null) return;
        SQLiteDatabase db = dbInner.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_MINDMAPS, COL_MINDMAP_USER + "=?", new String[]{email});
            if (maps != null) {
                for (MindMap m : maps) {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(COL_MINDMAP_ID, m.id);
                    cv.put(COL_MINDMAP_USER, email);
                    cv.put(COL_MINDMAP_TITLE, m.title == null ? "" : m.title);
                    String jsonVal = null;
                    if (m.data != null) {
                        Object v = m.data.get("json");
                        if (v instanceof String) jsonVal = (String) v;
                        else {
                            try {
                                JSONObject dobj = new JSONObject();
                                for (Map.Entry<String,Object> e : m.data.entrySet()) dobj.put(e.getKey(), e.getValue());
                                jsonVal = dobj.toString();
                            } catch (JSONException ex) { jsonVal = null; }
                        }
                    }
                    cv.put(COL_MINDMAP_JSON, jsonVal == null ? "" : jsonVal);
                    db.insertWithOnConflict(TABLE_MINDMAPS, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
                }
            }
            db.setTransactionSuccessful();
        } catch (Exception e) {
            Log.e(TAG, "saveMindMaps DB error: " + e.getMessage(), e);
        } finally { db.endTransaction(); }

        try {
            JSONArray arr = new JSONArray();
            if (maps != null) {
                for (MindMap m : maps) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("id", m.id);
                        o.put("title", m.title);
                        JSONObject dataObj = new JSONObject();
                        if (m.data != null) {
                            for (Map.Entry<String,Object> e : m.data.entrySet()) dataObj.put(e.getKey(), e.getValue());
                        }
                        o.put("data", dataObj);
                    } catch (JSONException e) { Log.e(TAG, "saveMindMaps JSON build error: " + e.getMessage(), e); }
                    arr.put(o);
                }
            }
            writeStringToFile(mindmapsFileFor(email), arr.toString());
        } catch (Exception ignored) {}
    }

    public long saveMindMapEntry(String email, long id, String title, String json) {
        if (email == null) return -1;
        if (id <= 0) id = System.currentTimeMillis();
        try {
            SQLiteDatabase db = dbInner.getWritableDatabase();
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(COL_MINDMAP_ID, id);
            cv.put(COL_MINDMAP_USER, email);
            String safeTitle = (title == null || title.trim().isEmpty()) ? "Untitled" : title;
            cv.put(COL_MINDMAP_TITLE, safeTitle);
            cv.put(COL_MINDMAP_JSON, json == null ? "" : json);
            db.insertWithOnConflict(TABLE_MINDMAPS, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            return id;
        } catch (Exception e) {
            Log.e(TAG, "saveMindMapEntry DB error: " + e.getMessage(), e);
            return -1;
        }
    }

    public String getMindMapJsonById(String email, long id) {
        if (email == null) return null;
        try {
            SQLiteDatabase db = dbInner.getReadableDatabase();
            Cursor c = db.query(TABLE_MINDMAPS, new String[]{COL_MINDMAP_JSON}, COL_MINDMAP_USER + "=? AND " + COL_MINDMAP_ID + "=?", new String[]{email, String.valueOf(id)}, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) {
                    String j = c.getString(0);
                    c.close();
                    return j == null || j.isEmpty() ? null : j;
                }
                c.close();
            }
        } catch (Exception e) {
            Log.e(TAG, "getMindMapJsonById DB error: " + e.getMessage(), e);
        }
        return null;
    }

    public boolean deleteMindMapById(String email, long id) {
        if (email == null) return false;
        try {
            SQLiteDatabase db = dbInner.getWritableDatabase();
            int rows = db.delete(TABLE_MINDMAPS, COL_MINDMAP_USER + "=? AND " + COL_MINDMAP_ID + "=?", new String[]{email, String.valueOf(id)});
            return rows > 0;
        } catch (Exception e) {
            Log.e(TAG, "deleteMindMapById DB error: " + e.getMessage(), e);
            return false;
        }
    }

    public void saveSettings(Map<String,Object> settings) {
        JSONObject obj = new JSONObject();
        try {
            if (settings != null) {
                for (Map.Entry<String,Object> e : settings.entrySet()) obj.put(e.getKey(), e.getValue());
            }
        } catch (JSONException ex) {
            Log.e(TAG, "saveSettings error: " + ex.getMessage(), ex);
        }
        prefs.edit().putString(KEY_SETTINGS, obj.toString()).apply();
    }

    public Map<String,Object> loadSettings() {
        String json = prefs.getString(KEY_SETTINGS, null);
        Map<String,Object> out = new HashMap<>();
        if (json == null || json.isEmpty()) return out;
        try {
            JSONObject obj = new JSONObject(json);
            JSONArray names = obj.names();
            if (names != null) {
                for (int i=0;i<names.length();i++){
                    String k = names.optString(i);
                    Object v = obj.opt(k);
                    out.put(k, v);
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "loadSettings error: " + e.getMessage(), e);
        }
        return out;
    }

    public void setUserName(String email, String displayName) {
        if (email == null) return;
        try {
            if (userExistsInDb(email)) {
                SQLiteDatabase db = dbInner.getWritableDatabase();
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(COL_USER_NAME, displayName == null ? "" : displayName);
                db.update(TABLE_USERS, cv, COL_USER_EMAIL + "=?", new String[]{email});
            }
        } catch (Exception e) {
            Log.e(TAG, "setUserName DB update error: " + e.getMessage(), e);
        }
        String json = prefs.getString(KEY_USER_PROFILES, null);
        JSONObject obj = new JSONObject();
        try {
            if (json != null && !json.isEmpty()) obj = new JSONObject(json);
            obj.put(email, displayName == null ? "" : displayName);
            prefs.edit().putString(KEY_USER_PROFILES, obj.toString()).apply();
            Log.d(TAG, "setUserName saved: email=" + email + " name=" + displayName);
        } catch (JSONException e) {
            Log.e(TAG, "setUserName JSON error: " + e.getMessage(), e);
        }
    }

    public String getUserName(String email) {
        if (email == null) return null;
        String dbName = getUserNameFromDb(email);
        if (dbName != null && !dbName.isEmpty()) return dbName;
        String json = prefs.getString(KEY_USER_PROFILES, null);
        if (json == null || json.isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(json);
            String v = obj.optString(email, null);
            return (v != null && !v.isEmpty()) ? v : null;
        } catch (JSONException e) {
            Log.e(TAG, "getUserName JSON error: " + e.getMessage(), e);
            return null;
        }
    }
}
