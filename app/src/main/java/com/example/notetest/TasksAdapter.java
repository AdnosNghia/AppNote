package com.example.notetest;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.TextView;
import android.widget.CheckBox;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class TasksAdapter extends RecyclerView.Adapter<TasksAdapter.TaskViewHolder> {

    public interface OnTaskAction {
        void onTaskClick(Task t);
        void onSelectionModeChange(boolean isSelectionMode);
        void onDeleteCountChange(int count);
    }

    private final Context context;
    private List<Task> tasks;
    private boolean isSelectionMode = false;
    private final OnTaskAction listener;

    public TasksAdapter(Context context, List<Task> tasks, OnTaskAction listener) {
        this.context = context;
        this.tasks = tasks;
        this.listener = listener;
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_task, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        Task task = tasks.get(position);

        holder.tvTaskContent.setText(task.getContent());

        if (task.isCompleted()) {
            holder.tvTaskContent.setPaintFlags(holder.tvTaskContent.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            holder.tvTaskContent.setPaintFlags(holder.tvTaskContent.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
        }

        if (task.getScheduledTime() > 0) {
            Date d = new Date(task.getScheduledTime());
            String s = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(d);
            holder.tvTaskTime.setText(s);
            holder.tvTaskTime.setVisibility(View.VISIBLE);
        } else {
            holder.tvTaskTime.setVisibility(View.GONE);
        }

        if (isSelectionMode) {
            holder.cbSelect.setVisibility(View.VISIBLE);
            holder.cbTask.setVisibility(View.GONE);
        } else {
            holder.cbSelect.setVisibility(View.GONE);
            holder.cbTask.setVisibility(View.VISIBLE);
        }

        holder.cbSelect.setOnCheckedChangeListener(null);
        holder.cbTask.setOnCheckedChangeListener(null);

        holder.cbSelect.setChecked(task.isSelected());
        holder.cbTask.setChecked(task.isCompleted());

        holder.cbTask.setOnCheckedChangeListener((buttonView, isChecked) -> {
            task.setCompleted(isChecked);
            notifyItemChanged(holder.getAdapterPosition());
            if (listener != null) {
                listener.onTaskClick(task);
            }
        });

        holder.cbSelect.setOnCheckedChangeListener((buttonView, isChecked) -> {
            task.setSelected(isChecked);
            int count = getSelectedCount();
            if (listener != null) listener.onDeleteCountChange(count);
        });

        holder.itemView.setOnClickListener(v -> {
            if (isSelectionMode) {
                boolean newSel = !task.isSelected();
                task.setSelected(newSel);
                holder.cbSelect.setChecked(newSel);
                if (listener != null) listener.onDeleteCountChange(getSelectedCount());
            } else {
                task.setCompleted(!task.isCompleted());
                holder.cbTask.setChecked(task.isCompleted());
                notifyItemChanged(holder.getAdapterPosition());
                if (listener != null) listener.onTaskClick(task);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (!isSelectionMode) {
                setSelectionMode(true);
                task.setSelected(true);
                holder.cbSelect.setChecked(true);
                if (listener != null) listener.onSelectionModeChange(true);
                if (listener != null) listener.onDeleteCountChange(getSelectedCount());
            }
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    public void setSelectionMode(boolean selectionMode) {
        this.isSelectionMode = selectionMode;
        if (!selectionMode) {
            for (Task t : tasks) t.setSelected(false);
        }
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionModeChange(selectionMode);
        if (listener != null) listener.onDeleteCountChange(getSelectedCount());
    }

    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    public int getSelectedCount() {
        int c = 0;
        for (Task t : tasks) if (t.isSelected()) c++;
        return c;
    }

    public List<Task> getSelectedTasks() {
        List<Task> sel = new ArrayList<>();
        for (Task t : tasks) if (t.isSelected()) sel.add(t);
        return sel;
    }

    public void updateTasks(List<Task> newTasks) {
        this.tasks = newTasks;
        notifyDataSetChanged();
    }

    public void removeSelected() {
        List<Task> toRemove = new ArrayList<>();
        for (Task t : tasks) if (t.isSelected()) toRemove.add(t);
        tasks.removeAll(toRemove);
        notifyDataSetChanged();
        if (listener != null) listener.onDeleteCountChange(getSelectedCount());
    }

    public static class TaskViewHolder extends RecyclerView.ViewHolder {
        CheckBox cbTask;
        TextView tvTaskContent;
        CheckBox cbSelect;
        TextView tvTaskTime;

        public TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            cbTask = itemView.findViewById(R.id.cbTask);
            tvTaskContent = itemView.findViewById(R.id.tvTaskContent);
            cbSelect = itemView.findViewById(R.id.cbSelect);
            tvTaskTime = itemView.findViewById(R.id.tvTaskTime);
        }
    }
}
