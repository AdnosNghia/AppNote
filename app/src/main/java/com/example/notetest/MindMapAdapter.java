package com.example.notetest;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class MindMapAdapter extends RecyclerView.Adapter<MindMapAdapter.VH> {
    public interface OnOpen { void onOpen(DataHelper.MindMap m); }
    public interface OnLongPress { void onLongPress(DataHelper.MindMap m, int position); }
    private final List<DataHelper.MindMap> list;
    private final OnOpen onOpen;
    private final OnLongPress onLongPress;
    public MindMapAdapter(List<DataHelper.MindMap> l, OnOpen o) { this(l, o, null); }
    public MindMapAdapter(List<DataHelper.MindMap> l, OnOpen o, OnLongPress lp) { list = l; onOpen = o; onLongPress = lp; }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_mindmap, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        DataHelper.MindMap m = list.get(position);
        String t = (m.title == null || m.title.trim().isEmpty()) ? "Untitled" : m.title;
        holder.title.setText(t);
        holder.itemView.setOnClickListener(v -> { if (onOpen != null) onOpen.onOpen(m); });
        holder.itemView.setOnLongClickListener(v -> {
            if (onLongPress != null) onLongPress.onLongPress(m, holder.getAdapterPosition());
            return true;
        });
    }

    @Override public int getItemCount() { return list.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView title;
        VH(@NonNull View itemView) { super(itemView); title = itemView.findViewById(R.id.tvMindmapTitle); }
    }
}
