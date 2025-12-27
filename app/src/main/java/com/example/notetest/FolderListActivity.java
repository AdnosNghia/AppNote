package com.example.notetest;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class FolderListActivity extends AppCompatActivity {

    private RecyclerView rvFolders;
    private List<String> folders;
    private DataHelper dh;
    private boolean foldersChanged = false;
    private int selectedPosition = -1;
    private String selectedFolder = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_folder_list);

        dh = new DataHelper(this);

        rvFolders = findViewById(R.id.rvFolders);
        View btnBack = findViewById(R.id.btnBack);
        View btnDelete = findViewById(R.id.btnDeleteFolder);
        View llNew = findViewById(R.id.llNewFolder);

        btnBack.setOnClickListener(v -> {
            Intent it = new Intent();
            it.putExtra("folders_changed", foldersChanged);
            if (selectedPosition >= 0 && selectedPosition < folders.size()) {
                it.putExtra("selected_folder", folders.get(selectedPosition));
            }
            setResult(RESULT_OK, it);
            finish();
        });
        btnDelete.setOnClickListener(v -> {
            if (selectedPosition < 0 || selectedPosition >= folders.size()) {
                Toast.makeText(this, "Vui lòng chọn thư mục để xóa", Toast.LENGTH_SHORT).show();
                return;
            }
            final String folderToDelete = folders.get(selectedPosition);
            new AlertDialog.Builder(FolderListActivity.this)
                    .setTitle("Xóa thư mục")
                    .setMessage("Bạn có chắc chắn muốn xóa thư mục '" + folderToDelete + "' không? Các ghi chú trong thư mục này sẽ không còn thuộc thư mục.")
                    .setPositiveButton("Xóa", (d2, w2) -> {
                        int idx = folders.indexOf(folderToDelete);
                        if (idx != -1) {
                            folders.remove(idx);
                            String cur = dh.getCurrentUser();
                            dh.saveFolders(cur, folders);

                            // remove folder assignment from notes
                            if (cur != null) {
                                java.util.List<Note> notes = dh.loadNotes(cur);
                                boolean changed = false;
                                for (Note n : notes) {
                                    String nf = n.getFolder();
                                    String disp = nf == null ? "" : nf;
                                    if (disp.equals(folderToDelete)) {
                                        n.setFolder(null);
                                        changed = true;
                                    }
                                }
                                if (changed) dh.saveNotes(cur, notes);
                            }

                            selectedPosition = -1;
                            selectedFolder = null;
                            if (rvFolders.getAdapter() != null) rvFolders.getAdapter().notifyDataSetChanged();
                            foldersChanged = true;
                        }
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });

        llNew.setOnClickListener(v -> showCreateFolderDialog());

        // Load folders from DataHelper (per user)
        String cur = dh.getCurrentUser();
        folders = dh.loadFolders(cur);
        if (folders == null) folders = new ArrayList<>();
        // Ensure 'All' (represents no filter) is first
        if (!folders.contains("All")) folders.add(0, "All");

        FolderAdapter adapter = new FolderAdapter(folders);
        rvFolders.setLayoutManager(new LinearLayoutManager(this));
        rvFolders.setAdapter(adapter);
    }

    private void showCreateFolderDialog() {
        final EditText input = new EditText(this);
        input.setHint("Tên chủ đề (để trống = không đặt tên)");
        new AlertDialog.Builder(this)
                .setTitle("Thư mục mới")
                .setView(input)
                .setPositiveButton("Tạo", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    String display = name;
                    if (name.isEmpty()) display = "(Không tên)";
                    if (!folders.contains(display)) {
                        folders.add(display);
                        String cur = dh.getCurrentUser();
                        dh.saveFolders(cur, folders);
                        // notify adapter efficiently
                        if (rvFolders.getAdapter() != null) {
                            int insertedPos = folders.indexOf(display);
                            rvFolders.getAdapter().notifyItemInserted(insertedPos);
                            // select newly created folder
                            int prev = selectedPosition;
                            selectedPosition = insertedPos;
                            selectedFolder = display;
                            if (prev != -1) rvFolders.getAdapter().notifyItemChanged(prev);
                            rvFolders.getAdapter().notifyItemChanged(selectedPosition);
                        }
                        foldersChanged = true;
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private class FolderAdapter extends RecyclerView.Adapter<FolderAdapter.VH> {
        private final List<String> data;
        FolderAdapter(List<String> list) { data = list; }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_folder, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String t = data.get(position);
            holder.tv.setText(t);
            // reflect selection state using View.setSelected so selector drawables respond
            holder.itemView.setSelected(position == selectedPosition);

            holder.itemView.setOnClickListener(v -> {
                // select this folder (single-select) with efficient updates
                int prev = selectedPosition;
                if (prev == position) {
                    // toggle off
                    selectedPosition = -1;
                    selectedFolder = null;
                    notifyItemChanged(position);
                } else {
                    selectedPosition = position;
                    selectedFolder = data.get(position);
                    if (prev != -1) notifyItemChanged(prev);
                    notifyItemChanged(selectedPosition);
                }
            });

            holder.itemView.setOnLongClickListener(v -> {
                // show rename / delete
                final String folderName = data.get(position);
                new AlertDialog.Builder(FolderListActivity.this)
                        .setTitle(folderName)
                        .setItems(new String[]{"Đổi tên", "Xóa"}, (dialog, which) -> {
                            if (which == 0) {
                                // rename
                                final EditText input = new EditText(FolderListActivity.this);
                                input.setText(folderName.equals("(Không tên)") ? "" : folderName);
                                new AlertDialog.Builder(FolderListActivity.this)
                                        .setTitle("Đổi tên thư mục")
                                        .setView(input)
                                        .setPositiveButton("Lưu", (d, w) -> {
                                            String newName = input.getText().toString().trim();
                                            if (newName.isEmpty()) newName = "(Không tên)";
                                            int idx = data.indexOf(folderName);
                                            if (idx != -1) {
                                                data.set(idx, newName);
                                                String cur = dh.getCurrentUser();
                                                dh.saveFolders(cur, data);
                                                // if renamed item was selected, update selectedFolder
                                                if (selectedPosition == idx) selectedFolder = newName;
                                                if (rvFolders.getAdapter() != null) rvFolders.getAdapter().notifyItemChanged(idx);
                                                foldersChanged = true;
                                            }
                                        })
                                        .setNegativeButton("Hủy", null)
                                        .show();
                            } else if (which == 1) {
                                // delete
                                new AlertDialog.Builder(FolderListActivity.this)
                                        .setTitle("Xóa thư mục")
                                        .setMessage("Bạn có chắc chắn muốn xóa thư mục '" + folderName + "' không? Các ghi chú trong thư mục này sẽ không còn thuộc thư mục.")
                                        .setPositiveButton("Xóa", (d2, w2) -> {
                                            int idx = data.indexOf(folderName);
                                            if (idx != -1) {
                                                data.remove(idx);
                                                String cur = dh.getCurrentUser();
                                                dh.saveFolders(cur, data);

                                                // remove folder assignment from notes
                                                if (cur != null) {
                                                    java.util.List<Note> notes = dh.loadNotes(cur);
                                                    boolean changed = false;
                                                    for (Note n : notes) {
                                                        String nf = n.getFolder();
                                                        String disp = nf == null ? "" : nf;
                                                        if (disp.equals(folderName)) {
                                                            n.setFolder(null);
                                                            changed = true;
                                                        }
                                                    }
                                                    if (changed) dh.saveNotes(cur, notes);
                                                }

                                                // update adapter efficiently
                                                if (rvFolders.getAdapter() != null) {
                                                    rvFolders.getAdapter().notifyItemRemoved(idx);
                                                }
                                                foldersChanged = true;
                                                // reset selection if needed
                                                if (selectedFolder != null && selectedFolder.equals(folderName)) {
                                                    selectedFolder = null; selectedPosition = -1;
                                                } else if (selectedPosition > idx) {
                                                    // shift selection index down
                                                    selectedPosition = selectedPosition - 1;
                                                }
                                            }
                                        })
                                        .setNegativeButton("Hủy", null)
                                        .show();
                            }
                        })
                        .show();
                return true;
            });
        }

        @Override
        public int getItemCount() { return data.size(); }

        class VH extends RecyclerView.ViewHolder {
            TextView tv;
            VH(@NonNull View itemView) {
                super(itemView);
                tv = itemView.findViewById(R.id.tvFolderName);
            }
        }
    }

    @Override
    public void finish() {
        // ensure result contains flag
        Intent it = new Intent();
        it.putExtra("folders_changed", foldersChanged);
        if (selectedPosition >= 0 && selectedPosition < folders.size()) it.putExtra("selected_folder", folders.get(selectedPosition));
        setResult(RESULT_OK, it);
        super.finish();
    }
}
