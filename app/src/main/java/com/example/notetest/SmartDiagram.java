package com.example.notetest;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.Toast;
import android.widget.EditText;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SmartDiagram extends AppCompatActivity {

    private MindMapView mindMapView;
    private DataHelper dh;
    private long currentMindMapId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_smart_diagram);

        if (getIntent() != null) {
            currentMindMapId = getIntent().getLongExtra("mindmap_id", -1);
        }

        dh = new DataHelper(this);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root_smart_diagram), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        FrameLayout container = findViewById(R.id.diagram_container);
        if (container != null) {
            mindMapView = new MindMapView(this);
            container.removeAllViews();
            container.addView(mindMapView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        String cur = dh.getCurrentUser();
        if (cur != null && mindMapView != null) {
            String saved = null;
            if (currentMindMapId != -1) saved = dh.getMindMapJsonById(cur, currentMindMapId);
            if (saved == null || saved.isEmpty()) {
                try {
                    List<DataHelper.MindMap> maps = dh.loadMindMaps(cur);
                    if (maps != null && !maps.isEmpty()) {
                        Object v = maps.get(0).data.get("json");
                        if (v instanceof String) saved = (String) v;
                    }
                } catch (Exception ignored) {}
            }
            if (saved == null || saved.isEmpty()) saved = dh.loadMindMap(cur);
            if (saved != null && !saved.isEmpty()) {
                boolean ok = mindMapView.loadFromJson(saved);
                if (!ok) Toast.makeText(this, "Không thể load sơ đồ đã lưu", Toast.LENGTH_SHORT).show();
            }
        }

        ImageButton btnBack = findViewById(R.id.btn_back);
        Button btnDelete = findViewById(R.id.btn_delete);
        ImageButton btnTrash = findViewById(R.id.btn_trash);
        ImageButton btnZoom = findViewById(R.id.btn_zoom);
        ImageButton btnMore = findViewById(R.id.btn_more);
        android.widget.ImageView ivFolder = findViewById(R.id.ivFolder);

        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        if (btnDelete != null) btnDelete.setOnClickListener(v -> confirmResetNote());
        if (btnTrash != null) btnTrash.setOnClickListener(v -> confirmDeleteSelected());

        if (btnZoom != null) btnZoom.setOnClickListener(v -> {
            if (mindMapView != null) mindMapView.resetView();
            Toast.makeText(this, "Đã căn giữa sơ đồ", Toast.LENGTH_SHORT).show();
        });

        if (btnMore != null) btnMore.setOnClickListener(v -> showMoreActions());

        if (ivFolder != null) {
            ivFolder.setOnClickListener(v -> {
                try {
                    android.content.Intent it = new android.content.Intent(SmartDiagram.this, FolderListActivity.class);
                    startActivityForResult(it, 303);
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveMindMapToStorage();
    }

    private void saveMindMapToStorage() {
        if (mindMapView == null || dh == null) return;
        String user = dh.getCurrentUser();
        if (user == null) return;
        try {
            org.json.JSONObject obj = mindMapView.exportToJson();
            String json = obj.toString(2);
            String title = null;
            if (currentMindMapId != -1) {
                List<DataHelper.MindMap> maps = dh.loadMindMaps(user);
                if (maps != null) {
                    for (DataHelper.MindMap m : maps) {
                        if (m != null && m.id == currentMindMapId) { title = m.title; break; }
                    }
                }
            }
            if (title == null || title.trim().isEmpty()) {
                MindMapNode root = mindMapView.getRootNode();
                if (root != null && root.text != null && !root.text.trim().isEmpty()) title = root.text.trim();
                else title = "Untitled";
            }
            long savedId = dh.saveMindMapEntry(user, currentMindMapId, title, json);
            if (savedId > 0) currentMindMapId = savedId;
            Toast.makeText(this, "Sơ đồ đã được lưu", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Lưu sơ đồ thất bại", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    private void showMoreActions() {
        final String[] items = new String[]{"Sửa nội dung", "Đổi màu", "Căn giữa/Reset", "Lưu sơ đồ"};
        new AlertDialog.Builder(this)
                .setTitle("Hành động")
                .setItems(items, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            editSelectedNode();
                            break;
                        case 1:
                            pickColorForSelectedNode();
                            break;
                        case 2:
                            if (mindMapView != null) mindMapView.resetView();
                            break;
                        case 3:
                            promptAndSaveMindMap();
                            break;
                    }
                })
                .show();
    }

    private void promptAndSaveMindMap() {
        if (mindMapView == null || dh == null) return;
        String user = dh.getCurrentUser();
        if (user == null) { Toast.makeText(this, "No user logged in", Toast.LENGTH_SHORT).show(); return; }

        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setHint("Tiêu đề sơ đồ");

        new AlertDialog.Builder(this)
                .setTitle("Lưu sơ đồ")
                .setView(et)
                .setPositiveButton("Lưu", (d, w) -> {
                    String title = et.getText().toString().trim();
                    if (title.isEmpty()) title = "Sơ đồ " + System.currentTimeMillis();
                    try {
                        String json = mindMapView.exportToJson().toString(2);
                        long savedId = dh.saveMindMapEntry(user, currentMindMapId, title, json);
                        if (savedId > 0) currentMindMapId = savedId;
                        List<DataHelper.MindMap> maps = dh.loadMindMaps(user);
                        boolean found = false;
                        if (maps != null) {
                            for (DataHelper.MindMap mm : maps) if (mm != null && mm.id == currentMindMapId) { found = true; break; }
                        }
                        if (!found) {
                            Map<String,Object> data = new HashMap<>(); data.put("json", json);
                            DataHelper.MindMap nm = new DataHelper.MindMap(); nm.id = currentMindMapId; nm.title = title; nm.data = data;
                            if (maps == null) maps = new ArrayList<>();
                            maps.add(0, nm);
                            dh.saveMindMaps(user, maps);
                        }
                        Toast.makeText(this, "Đã lưu sơ đồ", Toast.LENGTH_SHORT).show();
                    } catch (Exception ex) {
                        ex.printStackTrace();
                        Toast.makeText(this, "Lưu sơ đồ thất bại", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void editSelectedNode() {
        if (mindMapView == null) return;
        MindMapNode sel = mindMapView.getSelectedNode();
        if (sel == null) {
            Toast.makeText(this, "Vui lòng chọn nhánh để sửa", Toast.LENGTH_SHORT).show();
            return;
        }

        final android.widget.EditText et = new android.widget.EditText(this);
        et.setSingleLine(true);
        et.setText(sel.text == null ? "" : sel.text);
        new AlertDialog.Builder(this)
                .setTitle("Sửa nội dung nhánh")
                .setView(et)
                .setPositiveButton("Lưu", (d, w) -> {
                    if (mindMapView != null) mindMapView.setNodeText(sel, et.getText().toString());
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmDeleteSelected() {
        if (mindMapView == null) return;
        MindMapNode sel = mindMapView.getSelectedNode();
        MindMapNode root = mindMapView.getRootNode();
        if (sel == null) {
            Toast.makeText(this, "Vui lòng chọn nhánh để xóa", Toast.LENGTH_SHORT).show();
            return;
        }
        if (root != null && sel == root) {
            Toast.makeText(this, "Không thể xóa Root Node", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa")
                .setMessage("Bạn có chắc muốn xóa nhánh này và toàn bộ nhánh con?")
                .setPositiveButton("Xóa", (d, w) -> {
                    boolean removed = mindMapView.removeNode(sel);
                    if (removed) Toast.makeText(this, "Đã xóa nhánh", Toast.LENGTH_SHORT).show();
                    else Toast.makeText(this, "Xóa thất bại", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmResetNote() {
        if (mindMapView == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa trắng")
                .setMessage("Bạn có chắc muốn xóa toàn bộ nội dung và đưa về 1 note chính như lúc mới tạo? Hành động này không thể hoàn tác.")
                .setPositiveButton("Xóa trắng", (d, w) -> {
                    mindMapView.resetToDefault();
                    saveMindMapToStorage();
                    Toast.makeText(this, "Đã xóa nội dung, trả về trạng thái ban đầu", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void pickColorForSelectedNode() {
        if (mindMapView == null) return;
        MindMapNode sel = mindMapView.getSelectedNode();
        if (sel == null) {
            Toast.makeText(this, "Vui lòng chọn nhánh để đổi màu", Toast.LENGTH_SHORT).show();
            return;
        }

        final String[] actions = new String[]{"Màu nền", "Màu chữ"};
        new AlertDialog.Builder(this)
                .setTitle("Đổi màu")
                .setItems(actions, (d, whichAction) -> {
                    final String[] names = new String[]{"Cam", "Vàng", "Xanh lá", "Xanh dương", "Tím", "Đỏ", "Đen", "Trắng"};
                    final String[] colors = new String[]{"#FFB000", "#FFD54F", "#4CAF50", "#2196F3", "#9C27B0", "#F44336", "#000000", "#FFFFFF"};
                    new AlertDialog.Builder(this)
                            .setTitle(whichAction == 0 ? "Chọn màu nền" : "Chọn màu chữ")
                            .setItems(names, (dd, which) -> {
                                String hex = colors[which];
                                int c = android.graphics.Color.parseColor(hex);
                                if (whichAction == 0) {
                                    mindMapView.setNodeColor(sel, c);
                                } else {
                                    sel.textColor = c;
                                    mindMapView.invalidate();
                                }
                                saveMindMapToStorage();
                            })
                            .show();
                })
                .show();
    }

    private String exportTreeToJson() {
        MindMapNode root = mindMapView == null ? null : mindMapView.getRootNode();
        if (root == null) return "{}";
        try {
            JSONObject obj = nodeToJson(root);
            return obj.toString(2);
        } catch (JSONException e) {
            e.printStackTrace();
            return "{}";
        }
    }

    private JSONObject nodeToJson(MindMapNode node) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", node.id);
        o.put("x", node.x);
        o.put("y", node.y);
        o.put("radius", node.radius);
        o.put("text", node.text == null ? JSONObject.NULL : node.text);
        o.put("color", node.color);
        o.put("connectorLabel", node.connectorLabel == null ? JSONObject.NULL : node.connectorLabel);
        JSONArray arr = new JSONArray();
        for (MindMapNode c : node.children) {
            arr.put(nodeToJson(c));
        }
        o.put("children", arr);
        return o;
    }

    private void showJsonDialog(String json) {
        final android.widget.TextView tv = new android.widget.TextView(this);
        tv.setText(json);
        tv.setPadding(24,24,24,24);
        tv.setVerticalScrollBarEnabled(true);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(tv);

        new AlertDialog.Builder(this)
                .setTitle("Export JSON")
                .setView(sv)
                .setPositiveButton("Sao chép", (d, w) -> {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    ClipData clip = ClipData.newPlainText("mindmap_json", json);
                    if (clipboard != null) clipboard.setPrimaryClip(clip);
                    Toast.makeText(this, "Đã sao chép JSON vào clipboard", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Đóng", null)
                .show();
    }
}