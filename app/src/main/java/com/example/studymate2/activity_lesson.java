package edu.esprit.studymate.ui;

import android.app.DownloadManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;



import com.example.studymate2.R;
import com.example.studymate2.BuildConfig;
import com.example.studymate2.Data.TeacherApi;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;
import com.example.studymate2.Ui.LoginActivity;


import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class activity_lesson extends AppCompatActivity {
    public static final String EXTRA_LESSON_ID = "lesson_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ApiClient api;
    private SessionManager session;
    private ProgressBar progressBar;
    private TextView titleText;
    private TextView chapterText;
    private TextView summaryText;
    private TextView contentText;
    private LinearLayout materialsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lesson);

        String lessonId = getIntent().getStringExtra(EXTRA_LESSON_ID);
        if (lessonId == null || lessonId.isEmpty()) {
            finish();
            return;
        }

        api = new ApiClient(BuildConfig.API_BASE_URL);
        session = new SessionManager(this);
        progressBar = findViewById(R.id.lesson_progress);
        titleText = findViewById(R.id.lesson_title);
        chapterText = findViewById(R.id.lesson_chapter);
        summaryText = findViewById(R.id.lesson_summary);
        contentText = findViewById(R.id.lesson_content);
        materialsContainer = findViewById(R.id.lesson_materials);
        Button backButton = findViewById(R.id.button_back);
        backButton.setOnClickListener(view -> finish());
        loadLesson(lessonId);
    }

    private void loadLesson(String lessonId) {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                ApiModels.Lesson lesson = api.getLesson(token, lessonId);
                runOnUiThread(() -> displayLesson(lesson));
            } catch (ApiException exception) {
                if (exception.isUnauthorized()) {
                    session.clear();
                    runOnUiThread(this::goToLogin);
                } else {
                    showError(exception.getMessage());
                }
            } catch (IOException | org.json.JSONException exception) {
                showError(getString(R.string.error_server_connection));
            }
        });
    }

    private void displayLesson(ApiModels.Lesson lesson) {
        progressBar.setVisibility(View.GONE);
        titleText.setText(lesson.title);
        chapterText.setText(getString(R.string.lesson_in_chapter, lesson.chapterTitle));
        summaryText.setText(lesson.summary == null ? "" : lesson.summary);
        summaryText.setVisibility(
                lesson.summary == null || lesson.summary.isEmpty() ? View.GONE : View.VISIBLE
        );
        contentText.setText(lesson.content);
        materialsContainer.removeAllViews();

        TextView heading = findViewById(R.id.materials_heading);
        heading.setVisibility(lesson.materials.isEmpty() ? View.GONE : View.VISIBLE);
        for (ApiModels.Material material : lesson.materials) {
            // File name: tap to open
            TextView link = new TextView(this);
            link.setText(getString(R.string.open_material, material.fileName));
            link.setTextColor(getColor(R.color.esprit_red));
            link.setTextSize(16);
            link.setPadding(0, 12, 0, 4);
            link.setContentDescription(getString(R.string.open_material, material.fileName));
            link.setOnClickListener(view -> openMaterial(material.storageUrl));
            materialsContainer.addView(link);

            // Visible Download button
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
        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(material.storageUrl))
                .setTitle(material.fileName)
                .setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(
                        this, Environment.DIRECTORY_DOWNLOADS, material.fileName);
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        manager.enqueue(request);
        Toast.makeText(this, getString(R.string.download_started, material.fileName),
                Toast.LENGTH_SHORT).show();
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
        super.onDestroy();
    }
}