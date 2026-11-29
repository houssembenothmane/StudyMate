package edu.esprit.studymate.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import edu.esprit.studymate.BuildConfig;
import edu.esprit.studymate.R;
import edu.esprit.studymate.data.ApiClient;
import edu.esprit.studymate.data.ApiException;
import edu.esprit.studymate.data.ApiModels;
import edu.esprit.studymate.data.LocalDb;
import edu.esprit.studymate.data.OfflineApi;
import edu.esprit.studymate.data.SessionManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LessonActivity extends AppCompatActivity {
    public static final String EXTRA_LESSON_ID = "lesson_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ExecutorService downloadExecutor = Executors.newCachedThreadPool();
    private ApiClient api;
    private OfflineApi offlineApi;
    private LocalDb localDb;
    private SessionManager session;
    private String lessonId;
    private ProgressBar progressBar;
    private TextView titleText;
    private TextView chapterText;
    private TextView summaryText;
    private TextView contentText;
    private TextView offlineNote;
    private Button askButton;
    private LinearLayout materialsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lesson);

        lessonId = getIntent().getStringExtra(EXTRA_LESSON_ID);
        if (lessonId == null || lessonId.isEmpty()) {
            finish();
            return;
        }

        api = new ApiClient(BuildConfig.API_BASE_URL);
        offlineApi = new OfflineApi(api);
        localDb = LocalDb.get(this);
        session = new SessionManager(this);
        progressBar = findViewById(R.id.lesson_progress);
        titleText = findViewById(R.id.lesson_title);
        chapterText = findViewById(R.id.lesson_chapter);
        summaryText = findViewById(R.id.lesson_summary);
        contentText = findViewById(R.id.lesson_content);
        offlineNote = findViewById(R.id.lesson_offline_note);
        askButton = findViewById(R.id.button_ask_ai);
        materialsContainer = findViewById(R.id.lesson_materials);
        Button backButton = findViewById(R.id.button_back);
        backButton.setOnClickListener(view -> finish());
        loadLesson();
    }

    private void loadLesson() {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                OfflineApi.LessonData data = offlineApi.fetchLesson(token, lessonId);
                // keep the phone copy fresh (text and the teacher's AI switch)
                localDb.upsertLesson(data.lesson.id, data.offeringId, data.chapterId,
                        data.lesson.title, data.lesson.summary, data.lesson.content, data.aiEnabled);
                runOnUiThread(() -> displayLesson(data.lesson, data.aiEnabled, false));
            } catch (ApiException exception) {
                if (exception.isUnauthorized()) {
                    session.clear();
                    runOnUiThread(this::goToLogin);
                } else {
                    showError(exception.getMessage());
                }
            } catch (IOException | org.json.JSONException exception) {
                // no connection: use the copy stored on the phone
                LocalDb.CachedLesson cached = localDb.getLesson(lessonId);
                if (cached == null) {
                    showError(getString(R.string.error_server_connection));
                } else {
                    ApiModels.Lesson lesson = new ApiModels.Lesson(
                            cached.id, cached.title, cached.summary, cached.content,
                            cached.chapterTitle == null ? "" : cached.chapterTitle,
                            new ArrayList<>());
                    runOnUiThread(() -> displayLesson(lesson, cached.aiEnabled, true));
                }
            }
        });
    }

    private void displayLesson(ApiModels.Lesson lesson, boolean aiEnabled, boolean offline) {
        if (isFinishing() || isDestroyed()) return;
        progressBar.setVisibility(View.GONE);
        titleText.setText(lesson.title);
        chapterText.setText(getString(R.string.lesson_in_chapter, lesson.chapterTitle));
        summaryText.setText(lesson.summary == null ? "" : lesson.summary);
        summaryText.setVisibility(
                lesson.summary == null || lesson.summary.isEmpty() ? View.GONE : View.VISIBLE
        );
        contentText.setText(lesson.content);
        offlineNote.setVisibility(offline ? View.VISIBLE : View.GONE);

        // AI assistant button (the teacher's switch decides)
        askButton.setEnabled(aiEnabled);
        askButton.setText(aiEnabled ? R.string.button_ask_ai : R.string.button_ask_ai_disabled);
        askButton.setOnClickListener(view -> {
            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra(ChatActivity.EXTRA_LESSON_ID, lesson.id);
            startActivity(intent);
        });

        materialsContainer.removeAllViews();
        TextView heading = findViewById(R.id.materials_heading);
        heading.setVisibility(lesson.materials.isEmpty() ? View.GONE : View.VISIBLE);
        for (ApiModels.Material material : lesson.materials) {
            TextView link = new TextView(this);
            link.setText(getString(R.string.open_material, material.fileName));
            link.setTextColor(getColor(R.color.esprit_red));
            link.setTextSize(16);
            link.setPadding(0, 12, 0, 4);
            link.setContentDescription(getString(R.string.open_material, material.fileName));
            link.setOnClickListener(view -> openMaterial(material.storageUrl));
            materialsContainer.addView(link);

            Button download = new Button(this);
            download.setText(R.string.button_download);
            download.setAllCaps(false);
            download.setOnClickListener(view -> downloadMaterial(material));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.bottomMargin = 12;
            materialsContainer.addView(download, params);
        }
    }

    private void openMaterial(String storageUrl) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(storageUrl));
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException exception) {
            Toast.makeText(this, R.string.error_open_material, Toast.LENGTH_LONG).show();
        }
    }

    private void downloadMaterial(ApiModels.Material material) {
        Context appContext = getApplicationContext();
        File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        Toast.makeText(this, getString(R.string.download_started, material.fileName),
                Toast.LENGTH_SHORT).show();

        downloadExecutor.execute(() -> {
            File target = new File(dir, material.fileName);
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(material.storageUrl).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                int status = connection.getResponseCode();
                if (status != 200) throw new IOException("HTTP " + status);
                try (InputStream in = connection.getInputStream();
                     OutputStream out = new FileOutputStream(target)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                }
                new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(
                        appContext,
                        appContext.getString(R.string.download_done, material.fileName),
                        Toast.LENGTH_LONG).show());
            } catch (IOException exception) {
                target.delete();
                new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(
                        appContext,
                        appContext.getString(R.string.download_failed, material.fileName),
                        Toast.LENGTH_LONG).show());
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private void showError(String message) {
        runOnUiThread(() -> {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        downloadExecutor.shutdown();
        super.onDestroy();
    }
}
