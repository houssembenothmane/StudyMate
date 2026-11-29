package edu.esprit.studymate.ui;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.studymate2.BuildConfig;
import com.example.studymate2.R;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;
import com.example.studymate2.Data.TeacherApi;
import com.example.studymate2.Ui.LoginActivity;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Create or edit a lesson, and attach or remove files. */
public class Activity_edit_lesson extends AppCompatActivity {
    public static final String EXTRA_LESSON_ID = "lesson_id";   // edit mode
    public static final String EXTRA_CHAPTER_ID = "chapter_id"; // new lesson mode
    private static final int MAX_BYTES = 10 * 1024 * 1024;

    private interface Task {
        void run() throws Exception;
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> filePicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) uploadFile(uri);
            });

    private ApiClient api;
    private TeacherApi teacherApi;
    private SessionManager session;
    private String lessonId;   // null until the lesson exists
    private String chapterId;
    private ProgressBar progressBar;
    private TextView heading;
    private EditText titleInput;
    private EditText summaryInput;
    private EditText contentInput;
    private Button deleteButton;
    private Button addFileButton;
    private TextView filesHint;
    private TextView filesHeading;
    private LinearLayout filesContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_lesson);

        lessonId = getIntent().getStringExtra(EXTRA_LESSON_ID);
        chapterId = getIntent().getStringExtra(EXTRA_CHAPTER_ID);
        if ((lessonId == null || lessonId.isEmpty()) && (chapterId == null || chapterId.isEmpty())) {
            finish();
            return;
        }
        api = new ApiClient(BuildConfig.API_BASE_URL);
        teacherApi = new TeacherApi(api);
        session = new SessionManager(this);

        progressBar = findViewById(R.id.edit_progress);
        heading = findViewById(R.id.edit_heading);
        titleInput = findViewById(R.id.input_lesson_title);
        summaryInput = findViewById(R.id.input_lesson_summary);
        contentInput = findViewById(R.id.input_lesson_content);
        deleteButton = findViewById(R.id.button_delete_lesson);
        addFileButton = findViewById(R.id.button_add_file);
        filesHint = findViewById(R.id.files_hint);
        filesHeading = findViewById(R.id.files_heading);
        filesContainer = findViewById(R.id.files_container);

        findViewById(R.id.button_back).setOnClickListener(view -> finish());
        findViewById(R.id.button_save_lesson).setOnClickListener(view -> saveLesson());
        deleteButton.setOnClickListener(view -> new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_delete_lesson)
                .setMessage(R.string.dialog_delete_lesson_msg)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.button_delete, (dialog, which) -> deleteLesson())
                .show());
        addFileButton.setOnClickListener(view -> filePicker.launch("*/*"));

        applyMode();
        if (lessonId != null) loadLesson(true);
    }

    /** Edit mode shows delete + files; new-lesson mode asks to save first. */
    private void applyMode() {
        boolean exists = lessonId != null;
        heading.setText(exists ? R.string.edit_lesson_edit : R.string.edit_lesson_new);
        deleteButton.setVisibility(exists ? View.VISIBLE : View.GONE);
        addFileButton.setVisibility(exists ? View.VISIBLE : View.GONE);
        filesHeading.setVisibility(exists ? View.VISIBLE : View.GONE);
        filesContainer.setVisibility(exists ? View.VISIBLE : View.GONE);
        filesHint.setVisibility(exists ? View.GONE : View.VISIBLE);
    }

    // ----- loading -----

    private void loadLesson(boolean fillFields) {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            ApiModels.Lesson lesson = api.getLesson(token, lessonId);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                if (fillFields) {
                    titleInput.setText(lesson.title);
                    summaryInput.setText(lesson.summary == null ? "" : lesson.summary);
                    contentInput.setText(lesson.content);
                }
                renderFiles(lesson);
            });
        });
    }

    private void renderFiles(ApiModels.Lesson lesson) {
        filesContainer.removeAllViews();
        for (ApiModels.Material material : lesson.materials) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView name = new TextView(this);
            name.setText(material.fileName);
            name.setTextColor(getColor(R.color.ink));
            name.setTextSize(15);
            row.addView(name, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button remove = new Button(this);
            remove.setText(R.string.button_delete);
            remove.setAllCaps(false);
            remove.setTextSize(12);
            remove.setOnClickListener(view -> new AlertDialog.Builder(this)
                    .setTitle(R.string.dialog_delete_file)
                    .setMessage(material.fileName)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.button_delete,
                            (dialog, which) -> deleteMaterial(material.id))
                    .show());
            row.addView(remove, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)));
            filesContainer.addView(row);
        }
    }

    // ----- actions -----

    private void saveLesson() {
        String title = titleInput.getText().toString().trim();
        String summary = summaryInput.getText().toString().trim();
        String content = contentInput.getText().toString();
        titleInput.setError(null);
        if (title.isEmpty()) {
            titleInput.setError(getString(R.string.error_title_required));
            return;
        }
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            if (lessonId == null) {
                String newId = teacherApi.createLesson(token, chapterId, title, summary, content);
                runOnUiThread(() -> {
                    lessonId = newId; // switch to edit mode so files can be added
                    applyMode();
                    done(R.string.lesson_saved);
                });
            } else {
                teacherApi.updateLesson(token, lessonId, title, summary, content);
                runOnUiThread(() -> done(R.string.lesson_saved));
            }
        });
    }

    private void deleteLesson() {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            teacherApi.deleteLesson(token, lessonId);
            runOnUiThread(this::finish);
        });
    }

    private void deleteMaterial(String materialId) {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            teacherApi.deleteMaterial(token, materialId);
            runOnUiThread(() -> loadLesson(false));
        });
    }

    private void uploadFile(Uri uri) {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            byte[] data = readLimited(uri);
            if (data == null) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.file_too_large, Toast.LENGTH_LONG).show();
                });
                return;
            }
            teacherApi.uploadMaterial(token, lessonId, displayName(uri),
                    getContentResolver().getType(uri), data);
            runOnUiThread(() -> {
                Toast.makeText(this, R.string.file_uploaded, Toast.LENGTH_SHORT).show();
                loadLesson(false);
            });
        });
    }

    // ----- helpers -----

    /** Reads the whole file, or returns null if it is bigger than MAX_BYTES. */
    private byte[] readLimited(Uri uri) throws java.io.IOException {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new java.io.IOException("Cannot open file");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
                if (output.size() > MAX_BYTES) return null;
            }
            return output.toByteArray();
        }
    }

    private String displayName(Uri uri) {
        String name = null;
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) name = cursor.getString(index);
            }
        }
        if (name == null || name.isEmpty()) {
            name = uri.getLastPathSegment() == null ? "file" : uri.getLastPathSegment();
        }
        return name;
    }

    private void done(int messageRes) {
        progressBar.setVisibility(View.GONE);
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
    }

    private void background(Task task) {
        progressBar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                task.run();
            } catch (Exception exception) {
                runOnUiThread(() -> handleFailure(exception));
            }
        });
    }

    private void handleFailure(Exception exception) {
        if (isFinishing() || isDestroyed()) return;
        progressBar.setVisibility(View.GONE);
        if (exception instanceof ApiException) {
            ApiException apiException = (ApiException) exception;
            if (apiException.isUnauthorized()) {
                session.clear();
                goToLogin();
                return;
            }
            Toast.makeText(this, apiException.getMessage(), Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.error_server_connection, Toast.LENGTH_LONG).show();
        }
    }

    private String requireToken() {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return null;
        }
        return token;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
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