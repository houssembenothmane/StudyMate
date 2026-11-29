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

public class SubjectAdapter extends RecyclerView.Adapter<SubjectAdapter.SubjectViewHolder> {
    public interface OnSubjectClickListener {
        void onSubjectClick(ApiModels.Subject subject);
    }

    private final List<ApiModels.Subject> subjects = new ArrayList<>();
    private final OnSubjectClickListener listener;

    public SubjectAdapter(OnSubjectClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<ApiModels.Subject> items) {
        subjects.clear();
        subjects.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SubjectViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_subject, parent, false);
        return new SubjectViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull SubjectViewHolder holder, int position) {
        ApiModels.Subject subject = subjects.get(position);
        holder.title.setText(subject.subjectName);
        holder.code.setText(subject.subjectCode);
        holder.details.setText(holder.itemView.getContext().getString(
                R.string.subject_details,
                subject.trackName,
                subject.levelCode,
                subject.semester
        ));
        holder.itemView.setOnClickListener(view -> listener.onSubjectClick(subject));
    }

    @Override
    public int getItemCount() {
        return subjects.size();
    }

    static class SubjectViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView code;
        final TextView details;

        SubjectViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.subject_title);
            code = itemView.findViewById(R.id.subject_code);
            details = itemView.findViewById(R.id.subject_details);
        }
    }
}
