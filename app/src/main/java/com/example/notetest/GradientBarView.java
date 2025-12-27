package com.example.notetest;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class GradientBarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LinearGradient gradient;
    private final int[] colors = new int[]{
            0xFFFF0000,
            0xFFFF9800,
            0xFFFFEB3B,
            0xFF8BC34A,
            0xFF00BCD4,
            0xFF2196F3,
            0xFF9C27B0,
            0xFFFF0000
    };

    private OnColorChangedListener listener;

    public GradientBarView(Context context) {
        super(context);
        init();
    }

    public GradientBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public GradientBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0) {
            gradient = new LinearGradient(0, 0, w, 0, colors, null, Shader.TileMode.CLAMP);
            paint.setShader(gradient);
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (gradient == null) {
            int w = getWidth();
            gradient = new LinearGradient(0, 0, w, 0, colors, null, Shader.TileMode.CLAMP);
            paint.setShader(gradient);
        }
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), 12f, 12f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE) {
            float x = event.getX();
            int w = getWidth();
            if (x < 0) x = 0;
            if (x > w) x = w;
            float ratio = x / (float) w;
            int color = pickColorFromGradient(ratio);
            if (listener != null) listener.onColorChanged(color);
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP) {
            performClick();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private int pickColorFromGradient(float t) {
        if (t <= 0f) return colors[0];
        if (t >= 1f) return colors[colors.length - 1];
        float scaled = t * (colors.length - 1);
        int idx = (int) Math.floor(scaled);
        float localT = scaled - idx;
        int c0 = colors[idx];
        int c1 = colors[idx + 1];
        return interpolateColor(c0, c1, localT);
    }

    private int interpolateColor(int c0, int c1, float t) {
        int a0 = (c0 >> 24) & 0xff;
        int r0 = (c0 >> 16) & 0xff;
        int g0 = (c0 >> 8) & 0xff;
        int b0 = c0 & 0xff;

        int a1 = (c1 >> 24) & 0xff;
        int r1 = (c1 >> 16) & 0xff;
        int g1 = (c1 >> 8) & 0xff;
        int b1 = c1 & 0xff;

        int a = (int) (a0 + (a1 - a0) * t);
        int r = (int) (r0 + (r1 - r0) * t);
        int g = (int) (g0 + (g1 - g0) * t);
        int b = (int) (b0 + (b1 - b0) * t);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public void setOnColorChangedListener(OnColorChangedListener l) {
        this.listener = l;
    }

    public interface OnColorChangedListener {
        void onColorChanged(int color);
    }
}
