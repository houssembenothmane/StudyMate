package edu.esprit.studymate.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Calls used by the offline mode: the full download pack and one lesson with its AI flag. */
public class OfflineApi {
    private final ApiClient client;

    public OfflineApi(ApiClient client) {
        this.client = client;
    }

    /** A lesson plus the ids and the AI switch that the normal lesson model does not carry. */
    public static final class LessonData {
        public final ApiModels.Lesson lesson;
        public final String offeringId;
        public final String chapterId;
        public final boolean aiEnabled;

        LessonData(ApiModels.Lesson lesson, String offeringId, String chapterId, boolean aiEnabled) {
            this.lesson = lesson;
            this.offeringId = offeringId;
            this.chapterId = chapterId;
            this.aiEnabled = aiEnabled;
        }
    }

    /** Raw JSON: subjects, chapters and the text of every lesson (about 80 KB). */
    public String downloadPack(String token) throws IOException, ApiException {
        return client.request("GET", "study/offline", token, null);
    }

    public LessonData fetchLesson(String token, String lessonId)
            throws IOException, JSONException, ApiException {
        JSONObject row = new JSONObject(client.request("GET", "study/lessons/" + lessonId, token, null));
        JSONArray materialRows = row.getJSONArray("materials");
        List<ApiModels.Material> materials = new ArrayList<>();
        for (int i = 0; i < materialRows.length(); i++) {
            JSONObject m = materialRows.getJSONObject(i);
            materials.add(new ApiModels.Material(
                    m.getString("id"), m.getString("fileName"),
                    m.getString("mediaType"), m.getString("storageUrl")));
        }
        ApiModels.Lesson lesson = new ApiModels.Lesson(
                row.getString("id"),
                row.getString("title"),
                row.isNull("summary") ? null : row.optString("summary"),
                row.getString("content"),
                row.getString("chapterTitle"),
                materials);
        return new LessonData(lesson, row.optString("offeringId"), row.optString("chapterId"),
                row.optBoolean("aiEnabled", true));
    }
}
