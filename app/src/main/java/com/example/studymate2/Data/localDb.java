package edu.esprit.studymate.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Local SQLite copy of the student's subjects, chapters and lesson texts.
 * It lets the app (and the assistant) work with no connection at all.
 */
public class LocalDb extends SQLiteOpenHelper {
    private static final String NAME = "studymate_local.db";
    private static final int VERSION = 1;
    private static LocalDb instance;

    public static synchronized LocalDb get(Context context) {
        if (instance == null) instance = new LocalDb(context.getApplicationContext());
        return instance;
    }

    private LocalDb(Context context) {
        super(context, NAME, null, VERSION);
    }

    /** One lesson as stored on the phone. */
    public static final class CachedLesson {
        public final String id;
        public final String title;
        public final String summary;
        public final String content;
        public final String chapterTitle;
        public final String offeringId;
        public final boolean aiEnabled;

        CachedLesson(String id, String title, String summary, String content,
                     String chapterTitle, String offeringId, boolean aiEnabled) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.content = content;
            this.chapterTitle = chapterTitle;
            this.offeringId = offeringId;
            this.aiEnabled = aiEnabled;
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE subjects (offering_id TEXT PRIMARY KEY, code TEXT, name TEXT, "
                + "track_name TEXT, level_code TEXT, semester INTEGER)");
        db.execSQL("CREATE TABLE chapters (id TEXT PRIMARY KEY, offering_id TEXT, title TEXT, position INTEGER)");
        db.execSQL("CREATE TABLE lessons (id TEXT PRIMARY KEY, chapter_id TEXT, offering_id TEXT, title TEXT, "
                + "summary TEXT, content TEXT, position INTEGER, ai_enabled INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS subjects");
        db.execSQL("DROP TABLE IF EXISTS chapters");
        db.execSQL("DROP TABLE IF EXISTS lessons");
        db.execSQL("DROP TABLE IF EXISTS meta");
        onCreate(db);
    }

    // ----- writing -----

    /** Replaces everything with the pack returned by GET study/offline (one transaction). */
    public void replaceAll(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray subjects = root.getJSONArray("subjects");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("lessons", null, null);
            db.delete("chapters", null, null);
            db.delete("subjects", null, null);
            for (int i = 0; i < subjects.length(); i++) {
                JSONObject s = subjects.getJSONObject(i);
                String offeringId = s.getString("offeringId");
                boolean ai = s.optBoolean("aiEnabled", true);

                ContentValues sv = new ContentValues();
                sv.put("offering_id", offeringId);
                sv.put("code", s.getString("subjectCode"));
                sv.put("name", s.getString("subjectName"));
                sv.put("track_name", s.getString("trackName"));
                sv.put("level_code", s.getString("levelCode"));
                sv.put("semester", s.getInt("semester"));
                db.insertOrThrow("subjects", null, sv);

                JSONArray chapters = s.getJSONArray("chapters");
                for (int c = 0; c < chapters.length(); c++) {
                    JSONObject ch = chapters.getJSONObject(c);
                    String chapterId = ch.getString("id");
                    ContentValues cv = new ContentValues();
                    cv.put("id", chapterId);
                    cv.put("offering_id", offeringId);
                    cv.put("title", ch.getString("title"));
                    cv.put("position", ch.getInt("position"));
                    db.insertOrThrow("chapters", null, cv);

                    JSONArray lessons = ch.getJSONArray("lessons");
                    for (int l = 0; l < lessons.length(); l++) {
                        JSONObject ls = lessons.getJSONObject(l);
                        ContentValues lv = new ContentValues();
                        lv.put("id", ls.getString("id"));
                        lv.put("chapter_id", chapterId);
                        lv.put("offering_id", offeringId);
                        lv.put("title", ls.getString("title"));
                        lv.put("summary", ls.isNull("summary") ? null : ls.optString("summary"));
                        lv.put("content", ls.optString("content", ""));
                        lv.put("position", ls.getInt("position"));
                        lv.put("ai_enabled", ai ? 1 : 0);
                        db.insertOrThrow("lessons", null, lv);
                    }
                }
            }
            putMeta(db, "user", root.getJSONObject("user").toString());
            putMeta(db, "synced_at", root.optString("syncedAt", ""));
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Keeps one lesson fresh after it was opened online (also refreshes the AI switch). */
    public void upsertLesson(String id, String offeringId, String chapterId, String title,
                             String summary, String content, boolean aiEnabled) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("summary", summary);
        v.put("content", content);
        v.put("offering_id", offeringId);
        v.put("ai_enabled", aiEnabled ? 1 : 0);
        int rows = db.update("lessons", v, "id = ?", new String[]{id});
        if (rows == 0) {
            v.put("id", id);
            v.put("chapter_id", chapterId);
            v.put("position", 0);
            db.insert("lessons", null, v);
        }
    }

    public void clear() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("lessons", null, null);
        db.delete("chapters", null, null);
        db.delete("subjects", null, null);
        db.delete("meta", null, null);
    }

    private void putMeta(SQLiteDatabase db, String key, String value) {
        ContentValues v = new ContentValues();
        v.put("key", key);
        v.put("value", value);
        db.insertWithOnConflict("meta", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ----- reading -----

    public boolean hasData() {
        return DatabaseUtils.queryNumEntries(getReadableDatabase(), "subjects") > 0;
    }

    public String getLastSync() {
        String value = getMeta("synced_at");
        return value == null || value.isEmpty() ? null : value;
    }

    private String getMeta(String key) {
        try (Cursor c = getReadableDatabase().query("meta", new String[]{"value"},
                "key = ?", new String[]{key}, null, null, null)) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    public ApiModels.User getUser() {
        String json = getMeta("user");
        if (json == null) return null;
        try {
            JSONObject o = new JSONObject(json);
            return new ApiModels.User(
                    o.optString("id"),
                    o.optString("identifier"),
                    o.optString("firstName"),
                    o.optString("lastName"),
                    o.optString("role"),
                    o.isNull("trackLevelId") ? null : o.optString("trackLevelId"));
        } catch (JSONException e) {
            return null;
        }
    }

    public List<ApiModels.Subject> getSubjects() {
        List<ApiModels.Subject> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("subjects",
                new String[]{"offering_id", "code", "name", "track_name", "level_code", "semester"},
                null, null, null, null, "name")) {
            while (c.moveToNext()) {
                list.add(new ApiModels.Subject(c.getString(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getString(4), c.getInt(5)));
            }
        }
        return list;
    }

    public List<ApiModels.Chapter> getChapters(String offeringId) {
        SQLiteDatabase db = getReadableDatabase();
        List<ApiModels.Chapter> list = new ArrayList<>();
        try (Cursor c = db.query("chapters", new String[]{"id", "title", "position"},
                "offering_id = ?", new String[]{offeringId}, null, null, "position")) {
            while (c.moveToNext()) {
                String chapterId = c.getString(0);
                List<ApiModels.LessonSummary> lessons = new ArrayList<>();
                try (Cursor l = db.query("lessons", new String[]{"id", "title", "summary", "position"},
                        "chapter_id = ?", new String[]{chapterId}, null, null, "position")) {
                    while (l.moveToNext()) {
                        lessons.add(new ApiModels.LessonSummary(
                                l.getString(0), l.getString(1), l.getString(2), l.getInt(3)));
                    }
                }
                list.add(new ApiModels.Chapter(chapterId, c.getString(1), c.getInt(2), lessons));
            }
        }
        return list;
    }

    public CachedLesson getLesson(String lessonId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT l.id, l.title, l.summary, l.content, c.title, l.offering_id, l.ai_enabled "
                        + "FROM lessons l LEFT JOIN chapters c ON c.id = l.chapter_id WHERE l.id = ?",
                new String[]{lessonId})) {
            if (!c.moveToFirst()) return null;
            return new CachedLesson(c.getString(0), c.getString(1), c.getString(2), c.getString(3),
                    c.getString(4), c.getString(5), c.getInt(6) == 1);
        }
    }
}
