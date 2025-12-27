package com.example.notetest;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.text.InputType;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.Nullable;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class MindMapView extends View {
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint connectorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plusSymbol = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final float horizontalGap;
    private final float verticalGap;
    private final float paddingH;
    private final float paddingV;
    private final int maxLineChars = 20;
    private final float cornerRadius;

    private final List<MindMapNode> nodes = new ArrayList<>();
    private MindMapNode selectedNode = null;

    private float offsetX = 0f;
    private float offsetY = 0f;
    private float lastTouchX;
    private float lastTouchY;
    private boolean isPanning = false;
    private boolean movedSinceDown = false;

    private float scale = 1f;
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;

    private final AtomicLong idGen = new AtomicLong(1);
    private final Path path = new Path();

    private boolean needsLayout = true;

    public MindMapView(Context context) { this(context, null); }

    public MindMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);

        horizontalGap = dp(80);
        verticalGap = dp(28);
        paddingH = dp(12);
        paddingV = dp(8);
        cornerRadius = dp(10);

        bgPaint.setStyle(Paint.Style.FILL);
        bgPaint.setColor(Color.parseColor("#FFB000"));

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(dp(2));

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(sp(14));
        textPaint.setTextAlign(Paint.Align.CENTER);

        connectorPaint.setColor(Color.rgb(200,160,50));
        connectorPaint.setStyle(Paint.Style.STROKE);
        connectorPaint.setStrokeWidth(dp(3));

        plusPaint.setColor(Color.parseColor("#3DDC84"));
        plusPaint.setStyle(Paint.Style.FILL_AND_STROKE);

        plusSymbol.setColor(Color.WHITE);
        plusSymbol.setStrokeWidth(dp(3));
        plusSymbol.setStyle(Paint.Style.STROKE);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float prev = scale;
                scale *= detector.getScaleFactor();
                scale = Math.max(0.3f, Math.min(scale, 3.0f));
                float fx = detector.getFocusX();
                float fy = detector.getFocusY();
                offsetX = fx - (fx - offsetX) * (scale / prev);
                offsetY = fy - (fy - offsetY) * (scale / prev);
                invalidate();
                return true;
            }
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                PointF m = viewToModel(e.getX(), e.getY());
                if (selectedNode != null && isPointOnPlus(selectedNode, m.x, m.y)) {
                    addChildTo(selectedNode);
                    return true;
                }
                MindMapNode hit = findNodeAt(m.x, m.y);
                selectedNode = hit;
                invalidate();
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                PointF m = viewToModel(e.getX(), e.getY());
                MindMapNode node = findNodeAt(m.x, m.y);
                if (node != null) { showEditNodeDialog(node); return; }
                MindMapNode connectorChild = findConnectorAt(m.x, m.y);
                if (connectorChild != null) { showEditConnectorDialog(connectorChild); }
            }

            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }
        });

        nodes.add(new MindMapNode(idGen.getAndIncrement(), 0, 0, 0, "Root", null));
        needsLayout = true;
    }

    private void measureAllNodes() {
        for (MindMapNode n : nodes) {
            wrapTextLines(n);
            measureNode(n);
        }
    }

    private void wrapTextLines(@NotNull MindMapNode n) {
        n.wrappedLines = new ArrayList<>();
        String text = n.text == null ? "" : n.text;
        text = text.trim();
        if (text.isEmpty()) { n.wrappedLines.add(""); return; }
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String w : words) {
            if (line.length() == 0) {
                line.append(w);
            } else if (line.length() + 1 + w.length() <= maxLineChars) {
                line.append(' ').append(w);
            } else {
                n.wrappedLines.add(line.toString());
                if (w.length() > maxLineChars) {
                    int idx = 0;
                    while (idx < w.length()) {
                        int end = Math.min(idx + maxLineChars, w.length());
                        n.wrappedLines.add(w.substring(idx, end));
                        idx = end;
                    }
                    line = new StringBuilder();
                } else {
                    line = new StringBuilder(w);
                }
            }
        }
        if (line.length() > 0) n.wrappedLines.add(line.toString());
    }

    private void measureNode(MindMapNode n) {
        float maxW = 0f;
        float lineH = Math.abs(textPaint.ascent()) + Math.abs(textPaint.descent());
        for (String l : n.wrappedLines) {
            float w = textPaint.measureText(l);
            if (w > maxW) maxW = w;
        }
        n.measuredWidth = maxW + paddingH * 2f;
        n.measuredHeight = n.wrappedLines.size() * lineH + paddingV * 2f;
        float minW = dp(60);
        float minH = dp(36);
        if (n.measuredWidth < minW) n.measuredWidth = minW;
        if (n.measuredHeight < minH) n.measuredHeight = minH;
    }

    private float computeSubtreeHeight(MindMapNode n) {
        if (n.children.isEmpty()) return n.measuredHeight;
        float total = 0f;
        for (int i = 0; i < n.children.size(); i++) {
            MindMapNode c = n.children.get(i);
            float h = computeSubtreeHeight(c);
            total += h;
        }
        total += (n.children.size() - 1) * verticalGap;
        return Math.max(total, n.measuredHeight);
    }

    private void layoutSubtree(MindMapNode n, float startTop) {
        float subtreeH = computeSubtreeHeight(n);
        float parentCenterY = startTop + subtreeH / 2f;
        n.y = parentCenterY;
        if (n.children.isEmpty()) return;
        float curTop = startTop;
        for (MindMapNode c : n.children) {
            float childSubH = computeSubtreeHeight(c);
            float childCenterY = curTop + childSubH / 2f;
            c.x = n.x + n.measuredWidth / 2f + horizontalGap + c.measuredWidth / 2f;
            c.y = childCenterY;
            layoutSubtree(c, curTop);
            curTop += childSubH + verticalGap;
        }
    }

    public void computeLayoutIfNeeded(int viewWidth, int viewHeight) {
        if (!needsLayout) return;
        if (viewWidth <= 0 || viewHeight <= 0) return;
        measureAllNodes();
        MindMapNode root = getRootNode();
        if (root == null) return;
        float leftMargin = dp(40) + root.measuredWidth / 2f;
        root.x = leftMargin;
        float totalH = computeSubtreeHeight(root);
        float topStart = (viewHeight / 2f) - (totalH / 2f);
        layoutSubtree(root, topStart);
        needsLayout = false;
    }

    private MindMapNode findNodeAt(float mx, float my) {
        for (int i = nodes.size() - 1; i >= 0; i--) {
            MindMapNode n = nodes.get(i);
            float left = n.x - n.measuredWidth / 2f;
            float right = n.x + n.measuredWidth / 2f;
            float top = n.y - n.measuredHeight / 2f;
            float bottom = n.y + n.measuredHeight / 2f;
            if (mx >= left && mx <= right && my >= top && my <= bottom) return n;
        }
        return null;
    }

    private boolean isPointOnPlus(MindMapNode node, float mx, float my) {
        float px = node.x + node.measuredWidth / 2f + dp(12);
        float py = node.y - node.measuredHeight / 2f;
        float plusR = dp(18);
        float dx = mx - px;
        float dy = my - py;
        return dx * dx + dy * dy <= plusR * plusR;
    }

    private MindMapNode findConnectorAt(float mx, float my) {
        float hitRadius = dp(24);
        for (MindMapNode child : nodes) {
            if (child.parent == null) continue;
            MindMapNode p = child.parent;
            float startX = p.x + p.measuredWidth / 2f;
            float startY = p.y;
            float endX = child.x - child.measuredWidth / 2f;
            float endY = child.y;
            float controlX = (startX + endX) / 2f;
            float controlY = (startY + endY) / 2f - dp(20) * Math.signum(endX - startX);
            float bx = 0.25f * startX + 0.5f * controlX + 0.25f * endX;
            float by = 0.25f * startY + 0.5f * controlY + 0.25f * endY;
            float dx = mx - bx;
            float dy = my - by;
            if (dx * dx + dy * dy <= hitRadius * hitRadius) return child;
        }
        return null;
    }

    private void addChildTo(MindMapNode parent) {
        MindMapNode child = new MindMapNode(idGen.getAndIncrement(), 0, 0, 0, "", parent);
        parent.children.add(child);
        nodes.add(child);
        needsLayout = true;
        computeLayoutIfNeeded(getWidth(), getHeight());
        invalidate();
    }

    public MindMapNode getRootNode() { return nodes.isEmpty() ? null : nodes.get(0); }
    public MindMapNode getSelectedNode() { return selectedNode; }
    public void setSelectedNode(MindMapNode n) { selectedNode = n; needsLayout = true; invalidate(); }

    public boolean removeNode(MindMapNode node) {
        if (node == null) return false;
        MindMapNode root = getRootNode();
        if (root == null || node == root) return false;
        List<MindMapNode> toRemove = new ArrayList<>();
        collectSubtree(node, toRemove);
        if (node.parent != null) node.parent.children.remove(node);
        nodes.removeAll(toRemove);
        for (MindMapNode r : toRemove) r.parent = null;
        selectedNode = null;
        needsLayout = true;
        computeLayoutIfNeeded(getWidth(), getHeight());
        invalidate();
        return true;
    }

    private void collectSubtree(MindMapNode n, List<MindMapNode> out) {
        out.add(n);
        for (MindMapNode c : n.children) collectSubtree(c, out);
    }

    public void setNodeColor(MindMapNode node, int color) { if (node == null) return; node.color = color; node.textColor = pickContrastingTextColor(color); invalidate(); }

    public void setNodeText(MindMapNode node, String text) {
        if (node == null) return;
        node.text = text == null ? "" : text;
        needsLayout = true;
        computeLayoutIfNeeded(getWidth(), getHeight());
        invalidate();
    }

    private int pickContrastingTextColor(int bgColor) {
        double r = ((bgColor >> 16) & 0xff) / 255.0;
        double g = ((bgColor >> 8) & 0xff) / 255.0;
        double b = (bgColor & 0xff) / 255.0;
        r = (r <= 0.03928) ? (r / 12.92) : Math.pow((r + 0.055) / 1.055, 2.4);
        g = (g <= 0.03928) ? (g / 12.92) : Math.pow((g + 0.055) / 1.055, 2.4);
        b = (b <= 0.03928) ? (b / 12.92) : Math.pow((b + 0.055) / 1.055, 2.4);
        double luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        double contrastWithWhite = (1.05) / (luminance + 0.05);
        double contrastWithBlack = (luminance + 0.05) / 0.05;
        return contrastWithBlack >= contrastWithWhite ? Color.BLACK : Color.WHITE;
    }

    public void resetView() {
        offsetX = 0f;
        offsetY = 0f;
        scale = 1f;
        needsLayout = true;
        computeLayoutIfNeeded(getWidth(), getHeight());
        invalidate();
    }

    public void resetToDefault() {
        nodes.clear();
        MindMapNode root = new MindMapNode(idGen.getAndIncrement(), 0f, 0f, 0f, "Root", null);
        nodes.add(root);
        selectedNode = null;
        needsLayout = true;
        computeLayoutIfNeeded(getWidth(), getHeight());
        invalidate();
    }

    private void showEditNodeDialog(MindMapNode node) {
        final EditText et = new EditText(getContext());
        et.setSingleLine(false);
        et.setMinLines(1);
        et.setText(node.text == null ? "" : node.text);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new AlertDialog.Builder(getContext())
                .setTitle("Chỉnh sửa ô")
                .setView(et)
                .setPositiveButton("Lưu", (d,w) -> {
                    node.text = et.getText().toString();
                    needsLayout = true;
                    computeLayoutIfNeeded(getWidth(), getHeight());
                    invalidate();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showEditConnectorDialog(MindMapNode child) {
        final EditText et = new EditText(getContext());
        et.setSingleLine(true);
        et.setText(child.connectorLabel == null ? "" : child.connectorLabel);
        new AlertDialog.Builder(getContext())
                .setTitle("Nhãn nhánh")
                .setView(et)
                .setPositiveButton("Lưu", (d,w) -> {
                    child.connectorLabel = et.getText().toString();
                    invalidate();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        needsLayout = true;
        computeLayoutIfNeeded(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        computeLayoutIfNeeded(getWidth(), getHeight());

        canvas.save();
        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);

        for (MindMapNode child : nodes) {
            if (child.parent == null) continue;
            drawConnector(canvas, child.parent, child);
        }

        for (MindMapNode n : nodes) {
            drawNode(canvas, n);
        }

        if (selectedNode != null) drawPlus(canvas, selectedNode);

        canvas.restore();
    }

    private void drawConnector(Canvas canvas, MindMapNode parent, MindMapNode child) {
        float startX = parent.x + parent.measuredWidth / 2f;
        float startY = parent.y;
        float endX = child.x - child.measuredWidth / 2f;
        float endY = child.y;
        float controlX = (startX + endX) / 2f;
        float controlY = (startY + endY) / 2f - dp(20) * Math.signum(endX - startX);
        path.reset();
        path.moveTo(startX, startY);
        path.quadTo(controlX, controlY, endX, endY);
        canvas.drawPath(path, connectorPaint);

        if (child.connectorLabel != null && !child.connectorLabel.isEmpty()) {
            float labelX = 0.25f * startX + 0.5f * controlX + 0.25f * endX;
            float labelY = 0.25f * startY + 0.5f * controlY + 0.25f * endY;
            float pad = dp(6);
            float textH = Math.abs(textPaint.ascent()) + Math.abs(textPaint.descent());
            RectF r = new RectF(labelX - (child.connectorLabel.length() * dp(3)) - pad,
                    labelY - textH / 2f - pad,
                    labelX + (child.connectorLabel.length() * dp(3)) + pad,
                    labelY + textH / 2f + pad);
            Paint bb = new Paint(Paint.ANTI_ALIAS_FLAG);
            bb.setColor(Color.argb(150, 255, 255, 255));
            canvas.drawRoundRect(r, dp(6), dp(6), bb);
            textPaint.setColor(Color.DKGRAY);
            canvas.drawText(child.connectorLabel, labelX, labelY + (textPaint.getTextSize() / 3f), textPaint);
            textPaint.setColor(Color.WHITE);
        }
    }

    private void drawNode(Canvas canvas, MindMapNode n) {
        bgPaint.setColor(n.color);
        float left = n.x - n.measuredWidth / 2f;
        float top = n.y - n.measuredHeight / 2f;
        float right = n.x + n.measuredWidth / 2f;
        float bottom = n.y + n.measuredHeight / 2f;
        RectF rect = new RectF(left, top, right, bottom);
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint);
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, strokePaint);

        float lineH = Math.abs(textPaint.ascent()) + Math.abs(textPaint.descent());
        float startY = n.y - (n.wrappedLines.size() - 1) * lineH / 2f;
        textPaint.setColor(n.textColor);
        for (int i = 0; i < n.wrappedLines.size(); i++) {
            String line = n.wrappedLines.get(i);
            canvas.drawText(line, n.x, startY + i * lineH + (textPaint.getTextSize() / 3f), textPaint);
        }
        textPaint.setColor(Color.WHITE);
    }

    private void drawPlus(Canvas canvas, MindMapNode n) {
        float px = n.x + n.measuredWidth / 2f + dp(12);
        float py = n.y - n.measuredHeight / 2f;
        float r = dp(18);
        canvas.drawCircle(px, py, r, plusPaint);
        float s = dp(8);
        canvas.drawLine(px - s, py, px + s, py, plusSymbol);
        canvas.drawLine(px, py - s, px, py + s, plusSymbol);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        gestureDetector.onTouchEvent(event);

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastTouchX = event.getX(); lastTouchY = event.getY(); isPanning = true; movedSinceDown = false; break;
            case MotionEvent.ACTION_MOVE:
                if (!scaleDetector.isInProgress() && isPanning) {
                    float dx = event.getX() - lastTouchX;
                    float dy = event.getY() - lastTouchY;
                    if (Math.hypot(dx, dy) > dp(4)) movedSinceDown = true;
                    offsetX += dx; offsetY += dy;
                    lastTouchX = event.getX(); lastTouchY = event.getY();
                    invalidate();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!movedSinceDown && !scaleDetector.isInProgress()) performClick();
                isPanning = false; movedSinceDown = false; break;
        }
        return true;
    }

    @Override
    public boolean performClick() { super.performClick(); return true; }

    private PointF viewToModel(float vx, float vy) {
        float mx = (vx - offsetX) / scale;
        float my = (vy - offsetY) / scale;
        return new PointF(mx, my);
    }

    private float dp(float d) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, d, getResources().getDisplayMetrics()); }
    private float sp(float s) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, s, getResources().getDisplayMetrics()); }

    public org.json.JSONObject exportToJson() throws org.json.JSONException {
        MindMapNode root = getRootNode();
        if (root == null) return new org.json.JSONObject();
        return exportNodeToJson(root);
    }

    private org.json.JSONObject exportNodeToJson(MindMapNode node) throws org.json.JSONException {
        org.json.JSONObject o = new org.json.JSONObject();
        o.put("id", node.id);
        o.put("x", node.x);
        o.put("y", node.y);
        o.put("radius", node.radius);
        o.put("text", node.text == null ? org.json.JSONObject.NULL : node.text);
        o.put("color", node.color);
        o.put("textColor", node.textColor);
        o.put("connectorLabel", node.connectorLabel == null ? org.json.JSONObject.NULL : node.connectorLabel);
        org.json.JSONArray arr = new org.json.JSONArray();
        for (MindMapNode c : node.children) arr.put(exportNodeToJson(c));
        o.put("children", arr);
        return o;
    }

    public boolean loadFromJson(String json) {
        if (json == null || json.isEmpty()) return false;
        try {
            org.json.JSONObject rootObj = new org.json.JSONObject(json);
            nodes.clear();
            MindMapNode root = buildNodeFromJson(rootObj, null);
            if (root != null) {
                nodes.add(root);
                List<MindMapNode> flat = new ArrayList<>();
                collectSubtree(root, flat);
                nodes.clear(); nodes.addAll(flat);
                long maxId = 1;
                for (MindMapNode n : nodes) if (n.id > maxId) maxId = n.id;
                idGen.set(maxId + 1);
                needsLayout = true;
                computeLayoutIfNeeded(getWidth(), getHeight());
                invalidate();
                return true;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    private MindMapNode buildNodeFromJson(org.json.JSONObject o, MindMapNode parent) {
        if (o == null) return null;
        long id = o.optLong("id", System.currentTimeMillis());
        float x = (float) o.optDouble("x", 0.0);
        float y = (float) o.optDouble("y", 0.0);
        float radius = (float) o.optDouble("radius", 0f);
        String text = o.optString("text", "");
        int color = o.optInt("color", Color.parseColor("#FFB000"));
        int textColor = o.optInt("textColor", Color.WHITE);
        String connector = o.optString("connectorLabel", null);
        MindMapNode n = new MindMapNode(id, x, y, radius, text, parent);
        n.color = color;
        n.textColor = textColor;
        n.connectorLabel = (connector == null || connector.equals("null")) ? null : connector;
        org.json.JSONArray arr = o.optJSONArray("children");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject co = arr.optJSONObject(i);
                MindMapNode child = buildNodeFromJson(co, n);
                if (child != null) n.children.add(child);
            }
        }
        return n;
    }
}
