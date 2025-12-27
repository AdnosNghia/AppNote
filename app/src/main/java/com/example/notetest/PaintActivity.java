package com.example.notetest;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.PopupWindow;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public class PaintActivity extends AppCompatActivity {
    private com.example.notetest.DrawingView drawingView;
    private ImageButton btnUndo, btnRedo, btnSave, btnEraser, btnPen, btnMarker, btnPencil;
    private SeekBar seekStroke, seekAlpha;
    private View colorPickerButton;
    private PopupWindow colorPopup;
    private PopupWindow toolPopup;
    private ImageButton activeToolButton;

    private String editImagePath = null;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_paint);

        drawingView = (com.example.notetest.DrawingView) findViewById(R.id.drawing_view);

        btnUndo = (ImageButton) findViewById(R.id.btn_undo);
        btnRedo = (ImageButton) findViewById(R.id.btn_redo);
        btnSave = (ImageButton) findViewById(R.id.btn_save);
        btnEraser = (ImageButton) findViewById(R.id.btn_eraser);
        btnPen = (ImageButton) findViewById(R.id.btn_pen);
        btnMarker = (ImageButton) findViewById(R.id.btn_marker);
        btnPencil = (ImageButton) findViewById(R.id.btn_pencil);

        seekStroke = (SeekBar) findViewById(R.id.seek_stroke);
        seekAlpha = (SeekBar) findViewById(R.id.seek_alpha);

        drawingView.setHistoryListener(new com.example.notetest.DrawingView.HistoryListener() {
            @Override
            public void onHistoryChanged(boolean canUndo, boolean canRedo) {
                btnUndo.setEnabled(canUndo);
                btnRedo.setEnabled(canRedo);
                btnUndo.setAlpha(canUndo ? 1f : 0.5f);
                btnRedo.setAlpha(canRedo ? 1f : 0.5f);
            }

            @Override
            public void onToolChanged(com.example.notetest.DrawingView.Tool newTool) {
                if (newTool == com.example.notetest.DrawingView.Tool.PENCIL) highlightTool(btnPencil);
                else if (newTool == com.example.notetest.DrawingView.Tool.PEN) highlightTool(btnPen);
                else if (newTool == com.example.notetest.DrawingView.Tool.MARKER) highlightTool(btnMarker);
                else if (newTool == com.example.notetest.DrawingView.Tool.ERASER) highlightTool(btnEraser);
            }

            @Override
            public void onColorChanged(int newColor) {
            }
        });

        if (getIntent() != null && getIntent().hasExtra("edit_image_path")) {
            editImagePath = getIntent().getStringExtra("edit_image_path");
            if (editImagePath != null) {
                try {
                    java.io.File f = new java.io.File(editImagePath);
                    if (f.exists()) {
                        android.graphics.Bitmap bg = null;
                        try {
                            bg = android.graphics.BitmapFactory.decodeFile(editImagePath);
                        } catch (Throwable t) {
                            bg = null;
                        }
                        if (bg != null) {
                            final android.graphics.Bitmap finalBg = bg;
                            drawingView.post(() -> drawingView.loadBackgroundNow(finalBg));
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }

        btnUndo.setOnClickListener(v -> drawingView.undo());
        btnRedo.setOnClickListener(v -> drawingView.redo());

        btnSave.setOnClickListener(v -> saveAndReturn());

        btnEraser.setOnClickListener(v -> {
            drawingView.setTool(com.example.notetest.DrawingView.Tool.ERASER);
            highlightTool(btnEraser);
        });
        btnPen.setOnClickListener(v -> {
            drawingView.setTool(com.example.notetest.DrawingView.Tool.PEN);
            highlightTool(btnPen);
        });
        btnMarker.setOnClickListener(v -> {
            drawingView.setTool(com.example.notetest.DrawingView.Tool.MARKER);
            highlightTool(btnMarker);
        });
        btnPencil.setOnClickListener(v -> {
            drawingView.setTool(com.example.notetest.DrawingView.Tool.PENCIL);
            highlightTool(btnPencil);
        });

        seekStroke.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float stroke = Math.max(1f, progress);
                drawingView.setStrokeWidth(stroke);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        seekAlpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int alpha = Math.max(10, progress);
                drawingView.setStrokeAlpha(alpha);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        findViewById(R.id.color_black).setOnClickListener(v -> drawingView.setColor(0xFF000000));
        findViewById(R.id.color_red).setOnClickListener(v -> drawingView.setColor(0xFFFF4444));
        findViewById(R.id.color_blue).setOnClickListener(v -> drawingView.setColor(0xFF3F51B5));
        findViewById(R.id.color_green).setOnClickListener(v -> drawingView.setColor(0xFF4CAF50));
        findViewById(R.id.color_yellow).setOnClickListener(v -> drawingView.setColor(0xFFFFEB3B));


         seekStroke.setProgress(4);
         seekAlpha.setProgress(200);
         drawingView.setStrokeWidth(4f);
         drawingView.setStrokeAlpha(200);
        drawingView.setTool(com.example.notetest.DrawingView.Tool.PENCIL, false);
        highlightTool(btnPencil);
        btnUndo.setEnabled(drawingView.canUndo()); btnRedo.setEnabled(drawingView.canRedo());
        btnUndo.setAlpha(drawingView.canUndo() ? 1f : 0.5f); btnRedo.setAlpha(drawingView.canRedo() ? 1f : 0.5f);

        colorPickerButton = findViewById(R.id.redi7turh6u6);
        if (colorPickerButton != null) {
            colorPickerButton.setOnClickListener(v -> showColorPickerPopup(v));
        }

        View.OnClickListener toolClick = toolView -> {
            ImageButton b = (ImageButton) toolView;
            if (b == btnEraser) drawingView.setTool(com.example.notetest.DrawingView.Tool.ERASER);
            else if (b == btnPen) drawingView.setTool(com.example.notetest.DrawingView.Tool.PEN);
            else if (b == btnMarker) drawingView.setTool(com.example.notetest.DrawingView.Tool.MARKER);
            else if (b == btnPencil) drawingView.setTool(com.example.notetest.DrawingView.Tool.PENCIL);
            highlightTool(b);

            if (b == btnPencil) {
                int defaultStroke = 4;
                int defaultAlpha = 200;
                seekStroke.setProgress(defaultStroke);
                seekAlpha.setProgress(defaultAlpha);
                drawingView.setStrokeWidth(defaultStroke);
                drawingView.setStrokeAlpha(defaultAlpha);
            } else if (b == btnMarker) {
                int defaultStroke = 40;
                int defaultAlpha = 140;
                seekStroke.setProgress(defaultStroke);
                seekAlpha.setProgress(defaultAlpha);
                drawingView.setStrokeWidth(defaultStroke);
                drawingView.setStrokeAlpha(defaultAlpha);
            } else if (b == btnPen) {
                int defaultStroke = 6;
                int defaultAlpha = 255;
                seekStroke.setProgress(defaultStroke);
                seekAlpha.setProgress(defaultAlpha);
                drawingView.setStrokeWidth(defaultStroke);
                drawingView.setStrokeAlpha(defaultAlpha);
            } else if (b == btnEraser) {
                int defaultStroke = 20;
                seekStroke.setProgress(defaultStroke);
                drawingView.setStrokeWidth(defaultStroke);
            }

            if (b.getAlpha() >= 0.99f) {
                showToolSettingsPopup(b);
            }
        };

        btnEraser.setOnClickListener(toolClick);
        btnPen.setOnClickListener(toolClick);
        btnMarker.setOnClickListener(toolClick);
        btnPencil.setOnClickListener(toolClick);
    }

    private void highlightTool(ImageButton btn) {
        btnEraser.setAlpha(0.5f);
        btnPen.setAlpha(0.5f);
        btnMarker.setAlpha(0.5f);
        btnPencil.setAlpha(0.5f);
        btn.setAlpha(1f);
        activeToolButton = btn;
    }

    private void saveAndReturn() {
        Bitmap drawingBmp = drawingView.exportBitmap();
        if (drawingBmp == null) {
            Toast.makeText(this, "Không có bản vẽ để lưu", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            if (editImagePath != null) {
                Bitmap backgroundBmp = null;
                Bitmap finalBmp = null;
                try {
                    try {
                        backgroundBmp = android.graphics.BitmapFactory.decodeFile(editImagePath);
                    } catch (Throwable t) {
                        Log.w("PaintActivity", "Failed to decode original background: " + editImagePath, t);
                        backgroundBmp = null;
                    }
                    int w = drawingBmp.getWidth();
                    int h = drawingBmp.getHeight();
                    if (backgroundBmp != null) {
                        if (backgroundBmp.getWidth() != w || backgroundBmp.getHeight() != h) {
                            try {
                                backgroundBmp = Bitmap.createScaledBitmap(backgroundBmp, w, h, true);
                            } catch (Throwable t) {
                                Log.w("PaintActivity", "Failed to scale background bitmap", t);
                            }
                        }
                    }
                    finalBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas canvas = new android.graphics.Canvas(finalBmp);
                    if (backgroundBmp != null) canvas.drawBitmap(backgroundBmp, 0f, 0f, null);
                    canvas.drawBitmap(drawingBmp, 0f, 0f, null);
                    java.io.File oldFile = new java.io.File(editImagePath);
                    java.io.File parent = oldFile.getParentFile();
                    if (parent == null || !parent.exists()) parent = getFilesDir();
                    String newName = "img_" + System.currentTimeMillis() + ".png";
                    java.io.File out = new java.io.File(parent, newName);
                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                        finalBmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                        fos.flush();
                    }
                    try {
                        if (oldFile.exists() && !oldFile.getAbsolutePath().equals(out.getAbsolutePath())) {
                            boolean oldDeleted = oldFile.delete();
                            Log.d("PaintActivity", "Deleted replaced image file=" + oldDeleted + ", path=" + oldFile.getAbsolutePath());
                        }
                    } catch (Exception ex) {
                        Log.w("PaintActivity", "Failed to delete old image file", ex);
                    }
                    Intent data = new Intent();
                    data.putExtra("saved_image_path", out.getAbsolutePath());
                    data.putExtra("replaced_image_path", editImagePath);
                    data.setData(android.net.Uri.fromFile(out));
                    setResult(Activity.RESULT_OK, data);
                    finish();
                    return;
                } catch (Exception e) {
                    Log.e("PaintActivity", "save error", e);
                    Toast.makeText(this, "Lưu ảnh thất bại: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    return;
                } finally {
                    try { if (backgroundBmp != null && !backgroundBmp.isRecycled()) backgroundBmp.recycle(); } catch (Exception ignore) {}
                    try { if (finalBmp != null && !finalBmp.isRecycled()) finalBmp.recycle(); } catch (Exception ignore) {}
                    try { if (drawingBmp != null && !drawingBmp.isRecycled()) drawingBmp.recycle(); } catch (Exception ignore) {}
                }
            }

            String savedURL = MediaStore.Images.Media.insertImage(getContentResolver(), drawingBmp, "drawing_" + System.currentTimeMillis(), "Drawing from app");
            if (savedURL != null) {
                Uri uri = Uri.parse(savedURL);
                Intent data = new Intent();
                data.setData(uri);
                data.putExtra("saved_image_uri", savedURL);
                setResult(Activity.RESULT_OK, data);
                finish();
            } else {
                Toast.makeText(this, "Lưu ảnh thất bại", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e("PaintActivity", "Unexpected save error", e);
            Toast.makeText(this, "Lỗi khi lưu: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void clearPresetSelection(View root) {
        int[] ids = {R.id.sw_gray_container0,R.id.sw_gray_container1,R.id.sw_gray_container2,R.id.sw_gray_container3,R.id.sw_gray_container4,R.id.sw_gray_container5,R.id.sw_gray_container6};
        for (int id : ids) {
            View c = null;
            if (root != null) c = root.findViewById(id);
            if (c == null) c = findViewById(id);
            if (c != null) c.setSelected(false);
        }
    }

    private void showColorPickerPopup(View anchor) {
        if (colorPopup != null && colorPopup.isShowing()) colorPopup.dismiss();
        View content = LayoutInflater.from(this).inflate(R.layout.popup_color_picker, new android.widget.LinearLayout(this), false);
        final float density = getResources().getDisplayMetrics().density;
        final int popupWidthDp = 300;
        final int popupWidthPx = (int) (popupWidthDp * density + 0.5f);
        colorPopup = new PopupWindow(content, popupWidthPx, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, true);
        colorPopup.setElevation(8f * density);

        final View currentDisplay = findViewById(R.id.current_color_display);
        final View previewBox = content.findViewById(R.id.preview_box);
        final com.example.notetest.GradientBarView gradientBar = content.findViewById(R.id.gradient_bar);

        if (previewBox != null) {
            int previewDp = 64;
            int previewPx = (int) (previewDp * density + 0.5f);
            android.view.ViewGroup.LayoutParams lp = previewBox.getLayoutParams();
            lp.width = previewPx; lp.height = previewPx;
            previewBox.setLayoutParams(lp);
        }

        if (gradientBar != null) {
            gradientBar.setOnColorChangedListener(color -> {
                if (previewBox != null) previewBox.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), createPreviewBitmap(color)));
                if (currentDisplay != null) currentDisplay.setBackgroundColor(color);
                drawingView.setColor(color);
            });
        }

        int[] grayIds = {R.id.sw_gray0, R.id.sw_gray1, R.id.sw_gray2, R.id.sw_gray3, R.id.sw_gray4, R.id.sw_gray5, R.id.sw_gray6};
        int[] grayContainers = {R.id.sw_gray_container0,R.id.sw_gray_container1,R.id.sw_gray_container2,R.id.sw_gray_container3,R.id.sw_gray_container4,R.id.sw_gray_container5,R.id.sw_gray_container6};
        for (int i = 0; i < grayIds.length; i++) {
            final View sw = content.findViewById(grayIds[i]);
            final View container = content.findViewById(grayContainers[i]);
            if (sw != null && container != null) {
                sw.setOnClickListener(v -> {
                    int color = ((android.graphics.drawable.ColorDrawable)sw.getBackground()).getColor();
                    if (previewBox != null) previewBox.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), createPreviewBitmap(color)));
                    if (currentDisplay != null) currentDisplay.setBackgroundColor(color);
                    drawingView.setColor(color);
                    clearPresetSelection(content);
                    container.setSelected(true);
                    colorPopup.dismiss();
                });
            }
        }

        int initColor = drawingView.getColor();
        if (previewBox != null) previewBox.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), createPreviewBitmap(initColor)));
        if (currentDisplay != null) currentDisplay.setBackgroundColor(initColor);

        colorPopup.setOutsideTouchable(true);
        colorPopup.setFocusable(true);
        content.measure(android.view.View.MeasureSpec.makeMeasureSpec(popupWidthPx, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        int measuredHeight = content.getMeasuredHeight();
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        int anchorX = loc[0];
        int anchorY = loc[1];
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int x = anchorX + anchor.getWidth() / 2 - popupWidthPx / 2;
        x = Math.max(8, Math.min(x, screenW - popupWidthPx - 8));
        int marginDp = 12;
        int y = anchorY - measuredHeight - (int)(marginDp * density);
        if (y < 0) y = anchorY - measuredHeight / 2;

        colorPopup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y);
    }

    private void showToolSettingsPopup(View anchor) {
        if (toolPopup != null && toolPopup.isShowing()) toolPopup.dismiss();
        View content = LayoutInflater.from(this).inflate(R.layout.popup_tool_settings, new android.widget.LinearLayout(this), false);
        toolPopup = new PopupWindow(content, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, true);

        SeekBar seekOpacity = content.findViewById(R.id.seek_opacity);

        seekOpacity.setProgress(drawingView.getStrokeAlpha());
        seekOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                drawingView.setStrokeAlpha(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        int[][] sizeMap = {{R.id.size_4,4},{R.id.size_8,8},{R.id.size_12,12},{R.id.size_20,20}};
        for (int[] sm : sizeMap) {
            View v = content.findViewById(sm[0]);
            final float size = sm[1];
            v.setOnClickListener(c -> {
                drawingView.setStrokeWidth(size);
                toolPopup.dismiss();
            });
        }

        toolPopup.setOutsideTouchable(true);
        toolPopup.setFocusable(true);
        int yOffset = -anchor.getHeight() - 10 - (int)(getResources().getDisplayMetrics().density * 120);
        toolPopup.showAsDropDown(anchor, 0, yOffset);
    }

    private Bitmap createPreviewBitmap(int color) {
        int size = (int) (getResources().getDisplayMetrics().density * 48);
        if (size < 48) size = 48;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);

        DrawingView.Tool tool = drawingView.getTool();
        float baseWidth = Math.max(1f, drawingView.getStrokeWidth());
        int baseAlpha = Math.max(0, Math.min(255, drawingView.getStrokeAlpha()));

        switch (tool) {
            case PENCIL:
                p.setStrokeWidth(Math.max(1f, baseWidth * 0.6f));
                p.setMaskFilter(new BlurMaskFilter(2.0f, BlurMaskFilter.Blur.NORMAL));
                p.setAlpha(Math.max(80, Math.min(220, baseAlpha - 20)));
                break;
            case MARKER:
                p.setStrokeWidth(Math.max(baseWidth * 1.6f, 20f));
                p.setMaskFilter(new BlurMaskFilter(10.0f, BlurMaskFilter.Blur.NORMAL));
                p.setAlpha(Math.max(60, Math.min(200, baseAlpha - 40)));
                break;
            case PEN:
                p.setStrokeWidth(baseWidth);
                p.setMaskFilter(null);
                p.setAlpha(255);
                break;
            case ERASER:
                p.setStrokeWidth(baseWidth);
                p.setColor(Color.LTGRAY);
                p.setAlpha(200);
                break;
            default:
                p.setStrokeWidth(baseWidth);
                p.setAlpha(baseAlpha);
                break;
        }

        float cx = size / 2f;
        float cy = size / 2f;
        Path path = new Path();
        path.moveTo(cx - size * 0.3f, cy);
        path.quadTo(cx, cy - size * 0.2f, cx + size * 0.3f, cy + size * 0.05f);
        c.drawPath(path, p);
        return bmp;
    }
}
