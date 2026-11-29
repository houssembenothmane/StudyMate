package com.example.studymate2.Ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studymate2.BuildConfig;
import com.example.studymate2.R;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChapterListActivity extends AppCompatActivity {
    public static final String EXTRA_OFFERING_ID = "offering_id";
    public static final String EXTRA_SUBJECT_NAME = "subject_name";
    public static final String EXTRA_SUBJECT_CODE = "subject_code";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ApiClient api;
    private SessionManager session;
    private ChapterAdapter adapter;
    private ProgressBar progressBar;
    private TextView emptyText;
    private String offeringId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chapter_list);

        offeringId = getIntent().getStringExtra(EXTRA_OFFERING_ID);
        if (offeringId == null || offeringId.isEmpty()) {
            finish();
            return;
        }
        api = new ApiClient(BuildConfig.API_BASE_URL);
        session = new SessionManager(this);
        TextView title = findViewById(R.id.chapters_title);
        TextView subtitle = findViewById(R.id.chapters_subtitle);
        progressBar = findViewById(R.id.chapters_progress);
        emptyText = findViewById(R.id.chapters_empty);
        Button backButton = findViewById(R.id.button_back);
        backButton.setOnClickListener(view -> finish());

        String subjectName = getIntent().getStringExtra(EXTRA_SUBJECT_NAME);
        String subjectCode = getIntent().getStringExtra(EXTRA_SUBJECT_CODE);
        title.setText(subjectName == null ? getString(R.string.chapters_title) : subjectName);
        subtitle.setText(subjectCode == null ? "" : subjectCode);

        RecyclerView list = findViewById(R.id.chapters_list);
        adapter = new ChapterAdapter(lesson -> {
            Intent intent = new Intent(this, LessonActivity.class);
            intent.putExtra(LessonActivity.EXTRA_LESSON_ID, lesson.id);
            startActivity(intent);
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        loadChapters();
    }

    private void loadChapters() {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                List<ApiModels.Chapter> chapters = api.getChapters(token, offeringId);
                List<ChapterAdapter.Row> rows = new ArrayList<>();
                for (ApiModels.Chapter chapter : chapters) {
                    rows.add(ChapterAdapter.Row.chapter(chapter.title));
                    for (ApiModels.LessonSummary lesson : chapter.lessons) {
                        rows.add(ChapterAdapter.Row.lesson(lesson));
                    }
                }
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    adapter.setItems(rows);
                    emptyText.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                });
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
