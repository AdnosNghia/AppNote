package com.example.notetest;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.BlurMaskFilter;
import android.os.Build;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

public class DrawingView extends View {
    public enum Tool {PENCIL, PEN, MARKER, ERASER}

    private static class Point {
        float x, y;
        float pressure;
        long t;
        Point(float x, float y, float p, long t) { this.x = x; this.y = y; this.pressure = p; this.t = t; }
    }

    private static class Stroke {
        List<Point> points = new ArrayList<>();
        int color = Color.BLACK;
        float width = 10f;
        int alpha = 255;
        Tool tool = Tool.PENCIL;
        boolean isEraser = false;
    }

    private static class Active {
        Path path = new Path();
        Stroke stroke = new Stroke();
        VelocityTracker vt;
    }

    private Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private Paint eraserPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap backingBitmap;
    private Canvas backingCanvas;
    private Bitmap initialBackground = null;

    private SparseArray<Active> activeStrokes = new SparseArray<>();
    private List<Stroke> strokeList = new ArrayList<>();
    private Stack<HistoryItem> undoStack = new Stack<>();
    private Stack<HistoryItem> redoStack = new Stack<>();

    public interface HistoryListener {
        void onHistoryChanged(boolean canUndo, boolean canRedo);
        void onToolChanged(Tool newTool);
        void onColorChanged(int newColor);
    }

    private HistoryListener historyListener;

    public void setHistoryListener(HistoryListener l) { this.historyListener = l; }

    private void notifyHistoryChanged() {
        if (historyListener != null) historyListener.onHistoryChanged(canUndo(), canRedo());
    }

    private void notifyToolChanged() {
        if (historyListener != null) historyListener.onToolChanged(currentTool);
    }

    private void notifyColorChanged() {
        if (historyListener != null) historyListener.onColorChanged(currentColor);
    }

    private abstract class HistoryItem {
        abstract void undo();
        abstract void redo();
    }

    private class StrokeHistoryItem extends HistoryItem {
        private final Stroke s;
        StrokeHistoryItem(Stroke s) { this.s = s; }
        @Override void undo() {
            for (int i = strokeList.size() - 1; i >= 0; i--) {
                if (strokeList.get(i) == s) {
                    strokeList.remove(i);
                    break;
                }
            }
            replayStrokesToBacking();
            dirty = !strokeList.isEmpty();
            invalidate();
        }
        @Override void redo() {
            strokeList.add(s);
            Path p = strokeToPath(s);
            commitStrokeToBacking(s, p);
            dirty = true;
            invalidate();
        }
    }

    private class ToolChangeHistoryItem extends HistoryItem {
        private final Tool prev, next;
        ToolChangeHistoryItem(Tool prev, Tool next) { this.prev = prev; this.next = next; }
        @Override void undo() { currentTool = prev; notifyToolChanged(); }
        @Override void redo() { currentTool = next; notifyToolChanged(); }
    }

    private class ColorChangeHistoryItem extends HistoryItem {
        private final int prev, next;
        ColorChangeHistoryItem(int prev, int next) { this.prev = prev; this.next = next; }
        @Override void undo() { currentColor = prev; notifyColorChanged(); }
        @Override void redo() { currentColor = next; notifyColorChanged(); }
    }

    private Tool currentTool = Tool.PENCIL;
    private int currentColor = Color.BLACK;
    private float currentWidth = 10f;
    private int currentAlpha = 255;

    private boolean dirty = false;

    public DrawingView(Context context) { super(context); init(); }
    public DrawingView(Context context, @Nullable AttributeSet attrs) { super(context, attrs); init(); }
    public DrawingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); init(); }

    private void init() {
        drawPaint.setStyle(Paint.Style.STROKE);
        drawPaint.setStrokeCap(Paint.Cap.ROUND);
        drawPaint.setStrokeJoin(Paint.Join.ROUND);
        drawPaint.setColor(currentColor);
        drawPaint.setStrokeWidth(currentWidth);
        drawPaint.setAlpha(currentAlpha);

        eraserPaint.setStyle(Paint.Style.STROKE);
        eraserPaint.setStrokeCap(Paint.Cap.ROUND);
        eraserPaint.setStrokeJoin(Paint.Join.ROUND);
        eraserPaint.setStrokeWidth(currentWidth);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.HONEYCOMB) {
            eraserPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        }
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private void applyPaintForStroke(Stroke s) {
        drawPaint.setStyle(Paint.Style.STROKE);
        drawPaint.setStrokeCap(Paint.Cap.ROUND);
        drawPaint.setStrokeJoin(Paint.Join.ROUND);
        drawPaint.setColor(s.color);

        float baseWidth = Math.max(1f, s.width);
        int baseAlpha = Math.max(0, Math.min(255, s.alpha));
        drawPaint.setMaskFilter(null);

        switch (s.tool) {
            case PENCIL:
                drawPaint.setStrokeWidth(Math.max(1f, baseWidth * 0.6f));
                drawPaint.setMaskFilter(new BlurMaskFilter(2.0f, BlurMaskFilter.Blur.NORMAL));
                drawPaint.setAlpha(Math.max(80, Math.min(220, baseAlpha - 20)));
                break;
            case MARKER:
                drawPaint.setStrokeWidth(Math.max(baseWidth * 1.6f, 20f));
                drawPaint.setMaskFilter(new BlurMaskFilter(10.0f, BlurMaskFilter.Blur.NORMAL));
                drawPaint.setAlpha(Math.max(60, Math.min(200, baseAlpha - 40)));
                break;
            case PEN:
                drawPaint.setStrokeWidth(baseWidth);
                drawPaint.setMaskFilter(null);
                drawPaint.setAlpha(255);
                break;
            default:
                drawPaint.setStrokeWidth(baseWidth);
                drawPaint.setAlpha(baseAlpha);
                break;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        if (backingBitmap != null) backingBitmap.recycle();
        backingBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        backingCanvas = new Canvas(backingBitmap);
        backingCanvas.drawColor(Color.WHITE);
        if (initialBackground != null) {
            try {
                Bitmap scaled = Bitmap.createScaledBitmap(initialBackground, w, h, true);
                backingCanvas.drawBitmap(scaled, 0, 0, null);
                if (scaled != initialBackground) {
                }
            } catch (Exception e) {
                backingCanvas.drawBitmap(initialBackground, 0, 0, null);
            }
            initialBackground = null;
        }
        replayStrokesToBacking();
    }

    public void setInitialBackground(Bitmap bg) {
        if (bg == null) return;
        if (backingCanvas != null) {
            Bitmap scaled = Bitmap.createScaledBitmap(bg, backingBitmap.getWidth(), backingBitmap.getHeight(), true);
            backingCanvas.drawBitmap(scaled, 0, 0, null);
            dirty = true;
            invalidate();
        } else {
            initialBackground = bg;
        }
    }

    public void loadBackgroundNow(Bitmap bg) {
        setInitialBackground(bg);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (backingBitmap != null) canvas.drawBitmap(backingBitmap, 0, 0, null);

        for (int i = 0; i < activeStrokes.size(); i++) {
            Active a = activeStrokes.valueAt(i);
            if (a != null && a.path != null) {
                if (a.stroke.isEraser) {
                    eraserPaint.setStrokeWidth(a.stroke.width);
                    canvas.drawPath(a.path, eraserPaint);
                } else {
                    applyPaintForStroke(a.stroke);
                    canvas.drawPath(a.path, drawPaint);
                }
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final int action = event.getActionMasked();
        final int index = event.getActionIndex();
        final int pointerId = event.getPointerId(index);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                Active a = new Active();
                a.vt = VelocityTracker.obtain();
                a.vt.addMovement(event);
                a.stroke = new Stroke();
                a.stroke.color = currentColor;
                a.stroke.width = currentWidth;
                a.stroke.alpha = currentAlpha;
                a.stroke.tool = currentTool;
                a.stroke.isEraser = (currentTool == Tool.ERASER);
                float x = event.getX(index);
                float y = event.getY(index);
                float p = event.getPressure(index);
                long t = System.currentTimeMillis();
                a.stroke.points.add(new Point(x,y,p,t));
                a.path.moveTo(x,y);
                activeStrokes.put(pointerId, a);
                invalidate();
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < event.getPointerCount(); i++) {
                    int pid = event.getPointerId(i);
                    Active a = activeStrokes.get(pid);
                    if (a == null) continue;
                    a.vt.addMovement(event);
                    a.vt.computeCurrentVelocity(1000);
                    float vx = a.vt.getXVelocity(pid);
                    float vy = a.vt.getYVelocity(pid);
                    float v = (float) Math.hypot(vx, vy);

                    float x = event.getX(i);
                    float y = event.getY(i);
                    float p = event.getPressure(i);
                    long t = System.currentTimeMillis();
                    a.stroke.points.add(new Point(x,y,p,t));
                    List<Point> pts = a.stroke.points;
                    int sz = pts.size();
                    if (sz >= 3) {
                        Point p1 = pts.get(sz-3);
                        Point p2 = pts.get(sz-2);
                        Point p3 = pts.get(sz-1);
                        a.path.quadTo(p2.x, p2.y, (p2.x + p3.x)/2f, (p2.y + p3.y)/2f);
                    } else if (sz == 2) {
                        Point p1 = pts.get(0);
                        Point p2 = pts.get(1);
                        a.path.lineTo(p2.x, p2.y);
                    }
                    invalidate();
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL: {
                Active a = activeStrokes.get(pointerId);
                if (a != null) {
                    strokeList.add(a.stroke);
                    commitStrokeToBacking(a.stroke, a.path);
                    undoStack.push(new StrokeHistoryItem(a.stroke));
                    redoStack.clear();
                    notifyHistoryChanged();
                    if (a.vt != null) {
                        a.vt.recycle();
                    }
                    activeStrokes.remove(pointerId);
                    dirty = true;
                    invalidate();
                }
                break;
            }
        }

        return true;
    }

    private void commitStrokeToBacking(Stroke s, Path p) {
        if (backingCanvas == null) return;
        if (s.isEraser) {
            eraserPaint.setStrokeWidth(s.width);
            backingCanvas.drawPath(p, eraserPaint);
        } else {
            applyPaintForStroke(s);
            backingCanvas.drawPath(p, drawPaint);
        }
    }

    private void replayStrokesToBacking() {
        if (backingCanvas == null) return;
        backingCanvas.drawColor(Color.WHITE);
        for (Stroke s : strokeList) {
            Path p = strokeToPath(s);
            if (s.isEraser) {
                eraserPaint.setStrokeWidth(s.width);
                backingCanvas.drawPath(p, eraserPaint);
            } else {
                applyPaintForStroke(s);
                backingCanvas.drawPath(p, drawPaint);
            }
        }
        invalidate();
    }

    private Path strokeToPath(Stroke s) {
        Path path = new Path();
        List<Point> pts = s.points;
        if (pts.size() == 0) return path;
        path.moveTo(pts.get(0).x, pts.get(0).y);
        for (int i = 1; i < pts.size(); i++) {
            Point a = pts.get(i-1);
            Point b = pts.get(i);
            float cx = (a.x + b.x)/2f;
            float cy = (a.y + b.y)/2f;
            path.quadTo(a.x, a.y, cx, cy);
        }
        return path;
    }

    public void setTool(Tool t) { setTool(t, true); }
    public void setTool(Tool t, boolean recordHistory) {
        if (t == this.currentTool) return;
        Tool prev = this.currentTool;
        this.currentTool = t;
        if (recordHistory) {
            undoStack.push(new ToolChangeHistoryItem(prev, t));
            redoStack.clear();
            notifyHistoryChanged();
        }
        notifyToolChanged();
    }

    public void setStrokeWidth(float w) {
        this.currentWidth = Math.max(1f, w);
    }

    public void setStrokeAlpha(int a) {
        this.currentAlpha = Math.max(0, Math.min(255, a));
    }

    public void setColor(int color) { setColor(color, true); }
    public void setColor(int color, boolean recordHistory) {
        if (color == this.currentColor) return;
        int prev = this.currentColor;
        this.currentColor = color;
        if (recordHistory) {
            undoStack.push(new ColorChangeHistoryItem(prev, color));
            redoStack.clear();
            notifyHistoryChanged();
        }
        notifyColorChanged();
    }

    public int getStrokeAlpha() { return currentAlpha; }
    public float getStrokeWidth() { return currentWidth; }
    public int getColor() { return currentColor; }
    public Tool getTool() { return currentTool; }

    public boolean canUndo() { return !undoStack.isEmpty(); }
    public boolean canRedo() { return !redoStack.isEmpty(); }

    public void undo() {
        if (undoStack.isEmpty()) return;
        HistoryItem item = undoStack.pop();
        item.undo();
        redoStack.push(item);
        notifyHistoryChanged();
    }

    public void redo() {
        if (redoStack.isEmpty()) return;
        HistoryItem item = redoStack.pop();
        item.redo();
        undoStack.push(item);
        notifyHistoryChanged();
    }

    public Bitmap exportBitmap() {
        if (!dirty && (strokeList == null || strokeList.isEmpty())) return null;
        if (backingBitmap == null) return null;
        Bitmap copy = backingBitmap.copy(Bitmap.Config.ARGB_8888, false);
        return copy;
    }

    public boolean isEmpty() {
        return !dirty;
    }

    public boolean isDirty() { return dirty; }

    public void clear() {
        strokeList.clear();
        undoStack.clear();
        redoStack.clear();
        if (backingCanvas != null) {
            backingCanvas.drawColor(Color.WHITE);
        }
        dirty = false;
        invalidate();
        notifyHistoryChanged();
    }
}
