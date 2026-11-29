package edu.esprit.studymate.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import edu.esprit.studymate.R;
import edu.esprit.studymate.data.LocalDb;
import edu.esprit.studymate.data.OfflineAssistant;

/** Chat about one lesson. Works with no connection: it only reads the lesson stored on the phone. */
public class ChatActivity extends AppCompatActivity {
    public static final String EXTRA_LESSON_ID = "lesson_id";

    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private Button send;
    private LocalDb.CachedLesson lesson;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        String lessonId = getIntent().getStringExtra(EXTRA_LESSON_ID);
        if (lessonId == null || lessonId.isEmpty()) {
            finish();
            return;
        }
        messages = findViewById(R.id.chat_messages);
        scroll = findViewById(R.id.chat_scroll);
        input = findViewById(R.id.chat_input);
        send = findViewById(R.id.chat_send);
        TextView title = findViewById(R.id.chat_title);
        findViewById(R.id.button_back).setOnClickListener(view -> finish());

        lesson = LocalDb.get(this).getLesson(lessonId);
        if (lesson == null) {
            title.setText(R.string.chat_default_title);
            addBubble(getString(R.string.chat_no_lesson), false);
            setInputEnabled(false);
            return;
        }
        title.setText(lesson.title);
        if (!lesson.aiEnabled) {
            addBubble(getString(R.string.chat_ai_disabled), false);
            setInputEnabled(false);
            return;
        }
        addBubble(getString(R.string.chat_welcome), false);

        send.setOnClickListener(view -> sendQuestion());
        input.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendQuestion();
                return true;
            }
            return false;
        });
    }

    private void sendQuestion() {
        String question = input.getText().toString().trim();
        if (question.isEmpty() || lesson == null) return;
        input.setText("");
        addBubble(question, true);
        OfflineAssistant.Answer answer = OfflineAssistant.answer(question, lesson.content);
        addBubble(answer.text, false);
    }

    private void setInputEnabled(boolean enabled) {
        input.setEnabled(enabled);
        send.setEnabled(enabled);
    }

    private void addBubble(String text, boolean mine) {
        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextSize(15);
        bubble.setLineSpacing(dp(2), 1f);
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
        bubble.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.84f));
        if (mine) {
            bubble.setBackgroundResource(R.drawable.bg_primary_button);
            bubble.setTextColor(getColor(R.color.surface));
        } else {
            bubble.setBackgroundResource(R.drawable.bg_card);
            bubble.setTextColor(getColor(R.color.ink));
            bubble.setTextIsSelectable(true);
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = mine ? Gravity.END : Gravity.START;
        params.setMargins(0, dp(4), 0, dp(4));
        messages.addView(bubble, params);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
