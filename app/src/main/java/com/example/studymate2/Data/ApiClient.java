package com.example.studymate2.Data;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Minimal REST client. Call its methods from a background thread. */
public class ApiClient {
    private static final String TAG = "StudyMateApi";
    private static final int TIMEOUT_MS = 20000;
    private final String baseUrl;

    public ApiClient(String baseUrl) {
        String normalized = baseUrl == null ? "" : baseUrl.trim();
        this.baseUrl = normalized.endsWith("/") ? normalized : normalized + "/";
    }

    public ApiModels.LoginResult login(String identifier, String password)
            throws IOException, JSONException, ApiException {
        JSONObject body = new JSONObject();
        body.put("identifier", identifier);
        body.put("password", password);
        JSONObject response = new JSONObject(request("POST", "auth/login", null, body));
        return new ApiModels.LoginResult(
                response.getString("token"),
                parseUser(response.getJSONObject("user"))
        );
    }

    public ApiModels.User getCurrentUser(String token)
            throws IOException, JSONException, ApiException {
        return parseUser(new JSONObject(request("GET", "auth/me", token, null)));
    }

    public List<ApiModels.Subject> getSubjects(String token)
            throws IOException, JSONException, ApiException {
        JSONArray rows = new JSONArray(request("GET", "study/subjects", token, null));
        List<ApiModels.Subject> subjects = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            subjects.add(new ApiModels.Subject(
                    row.getString("offeringId"),
                    row.getString("subjectCode"),
                    row.getString("subjectName"),
                    row.getString("trackName"),
                    row.getString("levelCode"),
                    row.getInt("semester")
            ));
        }
        return subjects;
    }

    public List<ApiModels.Chapter> getChapters(String token, String offeringId)
            throws IOException, JSONException, ApiException {
        JSONArray rows = new JSONArray(request(
                "GET",
                "study/subjects/" + offeringId + "/chapters",
                token,
                null
        ));
        List<ApiModels.Chapter> chapters = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            JSONArray lessonRows = row.getJSONArray("lessons");
            List<ApiModels.LessonSummary> lessons = new ArrayList<>();
            for (int j = 0; j < lessonRows.length(); j++) {
                JSONObject lesson = lessonRows.getJSONObject(j);
                lessons.add(new ApiModels.LessonSummary(
                        lesson.getString("id"),
                        lesson.getString("title"),
                        nullableString(lesson, "summary"),
                        lesson.getInt("position")
                ));
            }
            chapters.add(new ApiModels.Chapter(
                    row.getString("id"),
                    row.getString("title"),
                    row.getInt("position"),
                    lessons
            ));
        }
        return chapters;
    }

    public ApiModels.Lesson getLesson(String token, String lessonId)
            throws IOException, JSONException, ApiException {
        JSONObject row = new JSONObject(request(
                "GET",
                "study/lessons/" + lessonId,
                token,
                null
        ));
        JSONArray materialRows = row.getJSONArray("materials");
        List<ApiModels.Material> materials = new ArrayList<>();
        for (int i = 0; i < materialRows.length(); i++) {
            JSONObject material = materialRows.getJSONObject(i);
            materials.add(new ApiModels.Material(
                    material.getString("id"),
                    material.getString("fileName"),
                    material.getString("mediaType"),
                    material.getString("storageUrl")
            ));
        }
        return new ApiModels.Lesson(
                row.getString("id"),
                row.getString("title"),
                nullableString(row, "summary"),
                row.getString("content"),
                row.getString("chapterTitle"),
                materials
        );
    }

    public List<ApiModels.TrackLevel> getAdminTrackLevels(String token)
            throws IOException, JSONException, ApiException {
        JSONArray rows = new JSONArray(request("GET", "admin/track-levels", token, null));
        List<ApiModels.TrackLevel> options = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            options.add(new ApiModels.TrackLevel(
                    row.getString("id"),
                    row.getString("trackName"),
                    row.getString("levelCode"),
                    row.getString("academicYear")
            ));
        }
        return options;
    }

    public void createUser(
            String token,
            String identifier,
            String password,
            String firstName,
            String lastName,
            String role,
            String trackLevelId
    ) throws IOException, JSONException, ApiException {
        JSONObject body = new JSONObject();
        body.put("identifier", identifier);
        body.put("password", password);
        body.put("firstName", firstName);
        body.put("lastName", lastName);
        body.put("role", role);
        body.put("trackLevelId", trackLevelId == null ? JSONObject.NULL : trackLevelId);
        request("POST", "admin/users", token, body);
    }

    public List<ApiModels.AssessmentSummary> getAssessments(String token)
            throws IOException, JSONException, ApiException {
        JSONArray rows = new JSONArray(request("GET", "study/assessments", token, null));
        List<ApiModels.AssessmentSummary> assessments = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            assessments.add(new ApiModels.AssessmentSummary(
                    row.getString("id"),
                    row.getString("title"),
                    row.getString("subjectName"),
                    row.getString("type"),
                    row.getString("dueAt"),
                    row.getBoolean("completed"),
                    row.isNull("score") ? null : row.getDouble("score")
            ));
        }
        return assessments;
    }

    public ApiModels.Assessment getAssessment(String token, String assessmentId)
            throws IOException, JSONException, ApiException {
        JSONObject row = new JSONObject(request(
                "GET",
                "study/assessments/" + assessmentId,
                token,
                null
        ));
        JSONArray questionRows = row.getJSONArray("questions");
        List<ApiModels.AssessmentQuestion> questions = new ArrayList<>();
        for (int i = 0; i < questionRows.length(); i++) {
            JSONObject question = questionRows.getJSONObject(i);
            JSONArray optionRows = question.getJSONArray("options");
            List<ApiModels.AssessmentOption> options = new ArrayList<>();
            for (int j = 0; j < optionRows.length(); j++) {
                JSONObject option = optionRows.getJSONObject(j);
                options.add(new ApiModels.AssessmentOption(
                        option.getString("id"),
                        option.getString("text")
                ));
            }
            questions.add(new ApiModels.AssessmentQuestion(
                    question.getString("id"),
                    question.getString("type"),
                    question.getString("prompt"),
                    question.getDouble("points"),
                    options
            ));
        }
        return new ApiModels.Assessment(
                row.getString("id"),
                row.getString("title"),
                row.getString("instructions"),
                row.getString("type"),
                row.getString("dueAt"),
                questions
        );
    }

    public ApiModels.AssessmentResult submitAssessment(
            String token,
            String assessmentId,
            List<ApiModels.AssessmentAnswer> answers
    ) throws IOException, JSONException, ApiException {
        JSONArray answerRows = new JSONArray();
        for (ApiModels.AssessmentAnswer answer : answers) {
            JSONObject row = new JSONObject();
            row.put("questionId", answer.questionId);
            row.put(
                    "selectedOptionId",
                    answer.selectedOptionId == null ? JSONObject.NULL : answer.selectedOptionId
            );
            row.put("answerText", answer.answerText == null ? JSONObject.NULL : answer.answerText);
            answerRows.put(row);
        }
        JSONObject body = new JSONObject();
        body.put("answers", answerRows);
        JSONObject response = new JSONObject(request(
                "POST",
                "study/assessments/" + assessmentId + "/attempts",
                token,
                body
        ));
        return new ApiModels.AssessmentResult(
                response.getString("attemptId"),
                response.isNull("score") ? null : response.getDouble("score"),
                response.getDouble("maxScore"),
                response.getBoolean("pendingReview")
        );
    }

    String request(String method, String path, String token, JSONObject body)
            throws IOException, ApiException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();
            String response = readFully(stream);
            if (status < 200 || status >= 300) {
                throw new ApiException(status, errorMessage(response, status));
            }
            return response;
        } catch (IOException exception) {
            Log.w(TAG, "API request failed: " + method + " " + path, exception);
            throw exception;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String readFully(InputStream stream) throws IOException {
        if (stream == null) return "";
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line);
            }
        }
        return content.toString();
    }

    private String errorMessage(String response, int status) {
        try {
            String message = new JSONObject(response).optString("error");
            if (!message.isEmpty()) return message;
        } catch (JSONException ignored) {
            // Some network proxies return a non-JSON error page.
        }
        return "HTTP " + status;
    }

    private String nullableString(JSONObject object, String key) {
        return object.isNull(key) ? null : object.optString(key, null);
    }

    private ApiModels.User parseUser(JSONObject object) {
        return new ApiModels.User(
                object.optString("id"),
                object.optString("identifier"),
                object.optString("firstName"),
                object.optString("lastName"),
                object.optString("role"),
                nullableString(object, "trackLevelId")
        );
    }
}
