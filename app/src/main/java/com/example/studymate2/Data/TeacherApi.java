package com.example.studymate2.Data;

import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

/** Teacher / admin calls: AI switch, chapters, lessons and files. Call from a background thread. */
public class TeacherApi {
    private final ApiClient client;

    public TeacherApi(ApiClient client) {
        this.client = client;
    }

    public boolean getAiEnabled(String token, String offeringId)
            throws IOException, JSONException, ApiException {
        JSONObject response = new JSONObject(
                client.request("GET", "teacher/subjects/" + offeringId, token, null));
        return response.optBoolean("aiEnabled", true);
    }

    public void setAiEnabled(String token, String offeringId, boolean enabled)
            throws IOException, JSONException, ApiException {
        JSONObject body = new JSONObject();
        body.put("enabled", enabled);
        client.request("PUT", "teacher/subjects/" + offeringId + "/ai", token, body);
    }

    public String createChapter(String token, String offeringId, String title)
            throws IOException, JSONException, ApiException {
        JSONObject body = new JSONObject();
        body.put("title", title);
        JSONObject response = new JSONObject(client.request(
                "POST", "teacher/subjects/" + offeringId + "/chapters", token, body));
        return response.getString("id");
    }

    public void renameChapter(String token, String chapterId, String title)
            throws IOException, JSONException, ApiException {
        JSONObject body = new JSONObject();
        body.put("title", title);
        client.request("PUT", "teacher/chapters/" + chapterId, token, body);
    }

    public void deleteChapter(String token, String chapterId)
            throws IOException, JSONException, ApiException {
        client.request("DELETE", "teacher/chapters/" + chapterId, token, null);
    }

    public String createLesson(String token, String chapterId,
                               String title, String summary, String content)
            throws IOException, JSONException, ApiException {
        JSONObject response = new JSONObject(client.request(
                "POST", "teacher/chapters/" + chapterId + "/lessons", token,
                lessonBody(title, summary, content)));
        return response.getString("id");
    }

    public void updateLesson(String token, String lessonId,
                             String title, String summary, String content)
            throws IOException, JSONException, ApiException {
        client.request("PUT", "teacher/lessons/" + lessonId, token,
                lessonBody(title, summary, content));
    }

    public void deleteLesson(String token, String lessonId)
            throws IOException, JSONException, ApiException {
        client.request("DELETE", "teacher/lessons/" + lessonId, token, null);
    }

    public void uploadMaterial(String token, String lessonId,
                               String fileName, String mediaType, byte[] data)
            throws IOException, JSONException, ApiException {
        JSONObject body = new JSONObject();
        body.put("fileName", fileName);
        body.put("mediaType", mediaType == null ? "application/octet-stream" : mediaType);
        body.put("dataBase64", Base64.encodeToString(data, Base64.NO_WRAP));
        client.request("POST", "teacher/lessons/" + lessonId + "/materials", token, body);
    }

    public void deleteMaterial(String token, String materialId)
            throws IOException, JSONException, ApiException {
        client.request("DELETE", "teacher/materials/" + materialId, token, null);
    }

    private JSONObject lessonBody(String title, String summary, String content)
            throws JSONException {
        JSONObject body = new JSONObject();
        body.put("title", title);
        body.put("summary", summary == null ? "" : summary);
        body.put("content", content == null ? "" : content);
        return body;
    }
}
