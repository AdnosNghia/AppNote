package com.example.notetest;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class NotesAdapter extends RecyclerView.Adapter<NotesAdapter.NoteViewHolder> {

    public interface OnNoteAction {
        void onNoteClick(Note n);
        void onSelectionModeChange(boolean isSelectionMode);
        void onDeleteCountChange(int count);
    }

    private final Context context;
    private List<Note> noteList;
    private boolean isSelectionMode = false;
    private final OnNoteAction listener;

    private String fontKey = "medium";

    public NotesAdapter(Context context, List<Note> noteList) {
        this(context, noteList, null);
    }

    public NotesAdapter(Context context, List<Note> noteList, OnNoteAction listener) {
        this.context = context;
        this.noteList = noteList;
        this.listener = listener;
    }

    public void setFontKey(String key) {
        if (key == null) key = "medium";
        this.fontKey = key;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_note, parent, false);
        return new NoteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        Note note = noteList.get(position);

        float titleSp = 18f;
        float contentSp = 14f;
        float dateSp = 12f;
        switch (fontKey) {
            case "small":
                titleSp = 16f; contentSp = 12f; dateSp = 11f; break;
            case "large":
                titleSp = 20f; contentSp = 16f; dateSp = 13f; break;
            default:
        }
        holder.tvItemTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, titleSp);
        holder.tvItemContent.setTextSize(TypedValue.COMPLEX_UNIT_SP, contentSp);
        holder.tvItemDate.setTextSize(TypedValue.COMPLEX_UNIT_SP, dateSp);

        if (!TextUtils.isEmpty(note.getTitle())) {
            holder.tvItemTitle.setText(note.getTitle());
        } else {
            holder.tvItemTitle.setText("Untitled");
        }

        if (note.getContent() != null) {
            holder.tvItemContent.setText(
                    android.text.Html.fromHtml(note.getContent(), android.text.Html.FROM_HTML_MODE_COMPACT).toString()
            );
        } else {
            holder.tvItemContent.setText("");
        }
        holder.tvItemContent.setMaxLines(3);
        holder.tvItemContent.setEllipsize(TextUtils.TruncateAt.END);

        holder.tvItemDate.setText(note.getTimestamp());

        if (isSelectionMode) {
            holder.cbSelect.setVisibility(View.VISIBLE);
        } else {
            holder.cbSelect.setVisibility(View.GONE);
        }

        holder.cbSelect.setOnCheckedChangeListener(null);
        holder.cbSelect.setChecked(note.isSelected());

        holder.cbSelect.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                note.setSelected(isChecked);
                int count = getSelectedCount();
                if (listener != null) listener.onDeleteCountChange(count);
            }
        });

        // Item click behavior
        holder.itemView.setOnClickListener(v -> {
            if (isSelectionMode) {
                // toggle selection
                boolean newSel = !note.isSelected();
                note.setSelected(newSel);
                holder.cbSelect.setChecked(newSel);
                if (listener != null) listener.onDeleteCountChange(getSelectedCount());
            } else {
                if (listener != null) listener.onNoteClick(note);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (!isSelectionMode) {
                setSelectionMode(true);
                note.setSelected(true);
                holder.cbSelect.setChecked(true);
            }
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return noteList.size();
    }

    public void filterList(List<Note> filteredList) {
        this.noteList = filteredList;
        notifyDataSetChanged();
    }

    public void setSelectionMode(boolean selectionMode) {
        this.isSelectionMode = selectionMode;
        if (!selectionMode) {
            for (Note n : noteList) n.setSelected(false);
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
        for (Note n : noteList) if (n.isSelected()) c++;
        return c;
    }

    public List<Note> getSelectedNotes() {
        List<Note> sel = new ArrayList<>();
        for (Note n : noteList) if (n.isSelected()) sel.add(n);
        return sel;
    }

    public void updateNotes(List<Note> newNotes) {
        this.noteList = newNotes;
        notifyDataSetChanged();
    }

    public void removeSelected() {
        List<Note> toRemove = new ArrayList<>();
        for (Note n : noteList) if (n.isSelected()) toRemove.add(n);
        noteList.removeAll(toRemove);
        notifyDataSetChanged();
        if (listener != null) listener.onDeleteCountChange(getSelectedCount());
    }

    public static class NoteViewHolder extends RecyclerView.ViewHolder {

        TextView tvItemTitle;
        TextView tvItemContent;
        TextView tvItemDate;
        CheckBox cbSelect;

        public NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            tvItemTitle = itemView.findViewById(R.id.tvItemTitle);
            tvItemContent = itemView.findViewById(R.id.tvItemContent);
            tvItemDate = itemView.findViewById(R.id.tvItemDate);
            cbSelect = itemView.findViewById(R.id.cbSelectNote);
        }
    }
}
