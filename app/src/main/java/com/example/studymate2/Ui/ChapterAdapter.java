package com.example.studymate2.Ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studymate2.R;
import com.example.studymate2.Data.ApiModels;

import java.util.ArrayList;
import java.util.List;

public class ChapterAdapter extends RecyclerView.Adapter<ChapterAdapter.RowViewHolder> {
    public interface OnLessonClickListener {
        void onLessonClick(ApiModels.LessonSummary lesson);
    }

    static final class Row {
        final boolean isChapter;
        final String chapterTitle;
        final ApiModels.LessonSummary lesson;

        private Row(boolean isChapter, String chapterTitle, ApiModels.LessonSummary lesson) {
            this.isChapter = isChapter;
            this.chapterTitle = chapterTitle;
            this.lesson = lesson;
        }

        static Row chapter(String title) {
            return new Row(true, title, null);
        }

        static Row lesson(ApiModels.LessonSummary lesson) {
            return new Row(false, null, lesson);
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private final OnLessonClickListener listener;

    public ChapterAdapter(OnLessonClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<Row> items) {
        rows.clear();
        rows.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RowViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_course_row, parent, false);
        return new RowViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RowViewHolder holder, int position) {
        Row row = rows.get(position);
        if (row.isChapter) {
            holder.title.setText(row.chapterTitle);
            holder.subtitle.setText(R.string.chapter_label);
            holder.itemView.setBackgroundResource(R.drawable.bg_chapter_row);
            holder.itemView.setOnClickListener(null);
            holder.itemView.setClickable(false);
        } else {
            holder.title.setText(row.lesson.title);
            holder.subtitle.setText(
                    row.lesson.summary == null || row.lesson.summary.isEmpty()
                            ? holder.itemView.getContext().getString(R.string.lesson_label)
                            : row.lesson.summary
            );
            holder.itemView.setBackgroundResource(R.drawable.bg_card);
            holder.itemView.setClickable(true);
            holder.itemView.setOnClickListener(view -> listener.onLessonClick(row.lesson));
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class RowViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView subtitle;

        RowViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.course_row_title);
            subtitle = itemView.findViewById(R.id.course_row_subtitle);
        }
    }
}
