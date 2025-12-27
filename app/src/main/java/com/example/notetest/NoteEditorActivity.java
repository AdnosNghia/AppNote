package com.example.notetest;

import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.Spannable;
import android.text.TextUtils;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import android.graphics.Typeface;

import android.os.Build;
import android.text.Html;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.media.MediaPlayer;
import androidx.core.app.ActivityCompat;
import android.content.Context;
import android.view.inputmethod.InputMethodManager;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import android.view.ViewGroup;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;

public class NoteEditorActivity extends AppCompatActivity {

    private static final String TAG = "NoteApp";
    public static final int RESULT_DELETE = 999;

    private ImageButton btnBack;
    private ImageButton btnColor;
    private ImageButton btnMore;

    private ImageView bgImageView;
    private View rootLayout;

    private ImageButton btnMic;
    private ImageButton btnImage;
    private ImageButton btnDraw;
    private ImageButton btnFormat;

    private LinearLayout layoutFooterMain;
    private LinearLayout layoutFooterFormat;
    private ImageButton btnCloseFormat;

    private Button btnBold;
    private Button btnItalic;
    private Button btnH1;
    private Button btnH2;
    private Button btnH3;

    private EditText etTitle;
    private EditText etContent;
    private TextView tvDate;

    private LinearLayout contentContainer;

    private Note existingNote = null;

    private MediaRecorder mediaRecorder;
    private String audioPath;
    private View layoutRecording;
    private TextView tvRecordingTimer;
    private ImageButton btnStopRecording;
    private ImageButton btnCancelRecording;

    private Handler recordingHandler;
    private Runnable recordingRunnable;
    private long recordingStartMillis = 0L;

    private static final int REQ_AUDIO = 2001;
    private static final int REQ_PAINT = 3001;
    private static final int REQ_PICK_IMAGE = 4001;
    private static final int REQ_PICK_BG = 4002;
    private static final int REQ_PICK_FOLDER = 505;

    // Selected folder for this note (null = no folder)
    private String selectedFolder = null;

    private List<MediaPlayer> activePlayers = new ArrayList<>();
    private Map<MediaPlayer, ImageButton> playerButtonMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_editor);

        initializeViews();

        setCurrentDate();

        checkEditMode();

        setupClickListeners();

        setupBackPressHandler();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnBack);
        btnColor = findViewById(R.id.btnColor);
        btnMore = findViewById(R.id.btnMore);

        bgImageView = findViewById(R.id.bgImageView);
        rootLayout = findViewById(R.id.rootLayout);

        btnMic = findViewById(R.id.btnMic);
        btnImage = findViewById(R.id.btnImage);
        btnDraw = findViewById(R.id.btnDraw);
        btnFormat = findViewById(R.id.btnFormat);

        layoutFooterMain = findViewById(R.id.layoutFooterMain);
        layoutFooterFormat = findViewById(R.id.layoutFooterFormat);
        btnCloseFormat = findViewById(R.id.btnCloseFormat);

        btnBold = findViewById(R.id.btnBold);
        btnItalic = findViewById(R.id.btnItalic);
        btnH1 = findViewById(R.id.btnH1);
        btnH2 = findViewById(R.id.btnH2);
        btnH3 = findViewById(R.id.btnH3);

        etTitle = findViewById(R.id.etTitle);
        etContent = findViewById(R.id.etContent);
        tvDate = findViewById(R.id.tvDate);

        contentContainer = findViewById(R.id.contentContainer);
        contentContainer.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

        layoutRecording = findViewById(R.id.layoutRecording);
        tvRecordingTimer = findViewById(R.id.tvRecordingTimer);
        btnStopRecording = findViewById(R.id.btnStopRecording);
        btnCancelRecording = findViewById(R.id.btnCancelRecording);

        Log.d(TAG, "All views initialized successfully");
    }

    private void setCurrentDate() {
        SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, MMMM dd, yyyy HH:mm", Locale.getDefault());
        String currentDateTime = dateFormat.format(new Date());
        tvDate.setText(currentDateTime);
        Log.d(TAG, "Date set to: " + currentDateTime);
    }

    private void checkEditMode() {
        Intent intent = getIntent();
        if (intent.hasExtra("note_data")) {
            existingNote = (Note) intent.getSerializableExtra("note_data");

            if (existingNote != null) {
                etTitle.setText(existingNote.getTitle());
                tvDate.setText(existingNote.getTimestamp());

                String contentHtml = existingNote.getContent();
                List<String> noteAudioPaths = existingNote.getAudioPaths();

                Map<String, String> filenameToPath = new HashMap<>();
                if (noteAudioPaths != null) {
                    for (String p : noteAudioPaths) {
                        if (p == null) continue;
                        String fname = new File(p).getName();
                        if (!filenameToPath.containsKey(fname)) filenameToPath.put(fname, p);
                    }
                }

                contentContainer.removeAllViews();
                contentContainer.addView(etTitle);
                contentContainer.addView(tvDate);

                if (contentHtml == null || contentHtml.isEmpty()) {
                    EditText contentEt = createEditText(null);
                    contentContainer.addView(contentEt);
                } else {
                    java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\[(AUDIO|IMAGE):([^\\]]+)\\]");
                    java.util.regex.Matcher m = pattern.matcher(contentHtml);
                    int lastEnd = 0;
                    while (m.find()) {
                        int start = m.start();
                        if (start > lastEnd) {
                            String textSegment = contentHtml.substring(lastEnd, start);
                            if (!textSegment.trim().isEmpty()) {
                                EditText segEt = createEditText(textSegment);
                                contentContainer.addView(segEt);
                            }
                        }

                        String type = m.group(1);
                        String filename = m.group(2);
                        if ("AUDIO".equals(type)) {
                            String fullPath = filenameToPath.get(filename);
                            if (fullPath != null) {
                                addAudioView(fullPath, false);
                            } else {
                                File possible = new File(new File(getFilesDir(), "note_audios"), filename);
                                if (possible.exists()) {
                                    addAudioView(possible.getAbsolutePath(), false);
                                } else {
                                    Log.w(TAG, "No audio path found for filename=" + filename);
                                }
                            }
                        } else {
                            File possible = new File(new File(getFilesDir(), "note_images"), filename);
                            if (possible.exists()) {
                                addImageView(possible.getAbsolutePath());
                            } else {
                                Log.w(TAG, "No image file found for filename=" + filename);
                            }
                        }

                        lastEnd = m.end();
                    }

                    if (lastEnd < contentHtml.length()) {
                        String tail = contentHtml.substring(lastEnd);
                        if (!tail.trim().isEmpty()) {
                            EditText tailEt = createEditText(tail);
                            contentContainer.addView(tailEt);
                        }
                    }
                }

                boolean lastIsEdit = false;
                if (contentContainer.getChildCount() > 0) {
                    View last = contentContainer.getChildAt(contentContainer.getChildCount() - 1);
                    lastIsEdit = last instanceof EditText;
                }
                if (!lastIsEdit) {
                    contentContainer.addView(createEditText(null));
                }

                String backgroundPath = existingNote.getBackgroundPath();
                if (backgroundPath != null) {
                    File bgFile = new File(backgroundPath);
                    if (bgFile.exists()) {
                        Uri bgUri = Uri.fromFile(bgFile);
                        bgImageView.setImageURI(bgUri);
                        bgImageView.setTag(bgFile.getAbsolutePath());
                        bgImageView.setVisibility(View.VISIBLE);
                        rootLayout.setBackgroundColor(getResources().getColor(android.R.color.transparent));
                        Log.d(TAG, "Background image set from path: " + backgroundPath);
                    } else {
                        Log.w(TAG, "Background file does not exist: " + backgroundPath);
                    }
                }

                Log.d(TAG, "Edit mode - Note loaded. ID: " + existingNote.getId() + ", Title: " + existingNote.getTitle());
                // initialize selectedFolder from the existing note (may be null)
                try { selectedFolder = existingNote.getFolder(); } catch (Exception ignored) {}
             }
        } else {
            existingNote = null;
            Log.d(TAG, "Create mode - New note");
            // If activity was opened with a default folder (when creating from a folder), use it
            try {
                Intent it = getIntent();
                if (it != null && it.hasExtra("default_folder")) {
                    selectedFolder = it.getStringExtra("default_folder");
                    Log.d(TAG, "NoteEditor default folder set to: " + selectedFolder);
                }
            } catch (Exception ignored) {}
        }
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> {
            Log.d(TAG, "Back button clicked");
            handleBackPress();
        });

        btnColor.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivityForResult(intent, REQ_PICK_BG);
                Log.d(TAG, "Launched background picker (ACTION_OPEN_DOCUMENT)");
            } catch (Exception e) {
                Log.e(TAG, "Failed to launch background picker", e);
                Toast.makeText(this, "Không thể mở thư viện ảnh nền", Toast.LENGTH_SHORT).show();
            }
        });

        btnMore.setOnClickListener(v -> {
            Log.d(TAG, "More options button clicked");
            showMoreOptionsMenu(v);
        });

        btnMic.setOnClickListener(v -> {
            Log.d(TAG, "Mic button clicked - attempt start recording");
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
                return;
            }
            startRecording();
        });

        btnCancelRecording.setOnClickListener(v -> {
            Log.d(TAG, "Cancel recording clicked");
            cancelRecording();
        });

        btnStopRecording.setOnClickListener(v -> {
            Log.d(TAG, "Stop recording clicked");
            stopRecording();
        });

        btnImage.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivityForResult(intent, REQ_PICK_IMAGE);
                Log.d(TAG, "Launched image picker (ACTION_OPEN_DOCUMENT)");
            } catch (Exception e) {
                Log.e(TAG, "Failed to launch image picker", e);
                Toast.makeText(this, "Không thể mở thư viện ảnh", Toast.LENGTH_SHORT).show();
            }
        });

        btnDraw.setOnClickListener(v -> {
            try {
                Intent i = new Intent(this, PaintActivity.class);
                startActivityForResult(i, REQ_PAINT);
                Log.d(TAG, "Launching PaintActivity for result");
            } catch (Exception e) {
                Log.e(TAG, "Failed to start PaintActivity", e);
                Toast.makeText(this, "Không thể mở công cụ vẽ", Toast.LENGTH_SHORT).show();
            }
        });

        btnFormat.setOnClickListener(v -> {
            Log.d(TAG, "Format button clicked - toggling formatting toolbar");
            if (layoutFooterFormat != null && layoutFooterMain != null) {
                boolean showing = layoutFooterFormat.getVisibility() == View.VISIBLE;
                if (showing) {
                    layoutFooterFormat.setVisibility(View.GONE);
                    layoutFooterMain.setVisibility(View.VISIBLE);
                } else {
                    layoutFooterFormat.setVisibility(View.VISIBLE);
                    layoutFooterMain.setVisibility(View.GONE);
                }
            } else {
                Toast.makeText(this, "Định dạng văn bản - Sắp ra mắt", Toast.LENGTH_SHORT).show();
                Log.d(TAG, "Format button clicked (fallback)");
            }
        });

        if (btnCloseFormat != null) {
            btnCloseFormat.setOnClickListener(v -> {
                if (layoutFooterFormat != null) layoutFooterFormat.setVisibility(View.GONE);
                if (layoutFooterMain != null) layoutFooterMain.setVisibility(View.VISIBLE);
            });
        }

        setFormatButtonState(btnBold, false);
        setFormatButtonState(btnItalic, false);
        setFormatButtonState(btnH1, false);
        setFormatButtonState(btnH2, false);
        setFormatButtonState(btnH3, false);

        btnBold.setOnClickListener(v -> toggleStyle(Typeface.BOLD, btnBold));
        btnItalic.setOnClickListener(v -> toggleStyle(Typeface.ITALIC, btnItalic));
        btnH1.setOnClickListener(v -> toggleSize(2.0f, btnH1));
        btnH2.setOnClickListener(v -> toggleSize(1.5f, btnH2));
        btnH3.setOnClickListener(v -> toggleSize(1.25f, btnH3));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "RECORD_AUDIO permission granted");
                startRecording();
            } else {
                if (layoutFooterMain != null) layoutFooterMain.setVisibility(View.VISIBLE);
                Toast.makeText(this, "Permission denied! Cannot record audio", Toast.LENGTH_SHORT).show();
                Log.d(TAG, "RECORD_AUDIO permission denied");
            }
        }
    }

    private void startRecording() {
        try {
            File outDir = getExternalCacheDir();
            if (outDir == null) {
                outDir = getCacheDir();
            }

            File tempFile = File.createTempFile("audio_", ".m4a", outDir);
            audioPath = tempFile.getAbsolutePath();

            Log.d(TAG, "Creating audio file at: " + audioPath);

            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioEncodingBitRate(128000);
            mediaRecorder.setAudioSamplingRate(44100);
            mediaRecorder.setOutputFile(audioPath);

            Log.d(TAG, "MediaRecorder configured, preparing...");
            mediaRecorder.prepare();

            Log.d(TAG, "Starting recording...");
            mediaRecorder.start();

            recordingStartMillis = System.currentTimeMillis();
            tvRecordingTimer.setText("00:00");
            if (recordingHandler != null && recordingRunnable != null) {
                recordingHandler.removeCallbacks(recordingRunnable);
            }
            recordingHandler = new Handler(Looper.getMainLooper());
            recordingRunnable = new Runnable() {
                @Override
                public void run() {
                    try {
                        final long elapsedMs = System.currentTimeMillis() - recordingStartMillis;
                        final int totalSec = (int) (elapsedMs / 1000);
                        final int mm = totalSec / 60;
                        final int ss = totalSec % 60;
                        final String text = String.format(Locale.getDefault(), "%02d:%02d", mm, ss);
                        if (tvRecordingTimer != null) tvRecordingTimer.setText(text);
                    } catch (Exception ex) {
                        Log.w(TAG, "Recording timer runnable error", ex);
                    } finally {
                        try {
                            if (recordingHandler != null) recordingHandler.postDelayed(this, 1000);
                        } catch (Exception ignore) {}
                    }
                }
            };
            recordingHandler.post(recordingRunnable);

            if (layoutRecording != null) layoutRecording.setVisibility(View.VISIBLE);
            if (layoutFooterMain != null) layoutFooterMain.setVisibility(View.GONE);

            Log.d(TAG, "Recording started successfully: " + audioPath);
            Toast.makeText(this, "Recording started", Toast.LENGTH_SHORT).show();

        } catch (IOException e) {
            Log.e(TAG, "IOException while starting recorder: " + e.getMessage(), e);
            Toast.makeText(this, "Lỗi: Cannot create audio file - " + e.getMessage(), Toast.LENGTH_LONG).show();
            cleanupRecorder();
        } catch (IllegalStateException e) {
            Log.e(TAG, "IllegalStateException while starting recorder: " + e.getMessage(), e);
            Toast.makeText(this, "Lỗi: Recorder in invalid state - " + e.getMessage(), Toast.LENGTH_LONG).show();
            cleanupRecorder();
        } catch (Exception e) {
            Log.e(TAG, "Unexpected error starting recorder: " + e.getMessage(), e);
            Toast.makeText(this, "Lỗi: " + e.getClass().getSimpleName() + " - " + e.getMessage(), Toast.LENGTH_LONG).show();
            cleanupRecorder();
        }
    }

    private void cleanupRecorder() {
        try {
            if (mediaRecorder != null) {
                mediaRecorder.release();
                mediaRecorder = null;
            }
        } catch (Exception ex) {
            Log.w(TAG, "Error releasing mediaRecorder", ex);
        }

        if (layoutRecording != null) layoutRecording.setVisibility(View.GONE);
        if (layoutFooterMain != null) layoutFooterMain.setVisibility(View.VISIBLE);
    }

    private void stopRecording() {
        try {
            if (mediaRecorder != null) {
                try {
                    mediaRecorder.stop();
                } catch (RuntimeException stopEx) {
                    Log.w(TAG, "mediaRecorder.stop() threw", stopEx);
                }
                mediaRecorder.release();
                mediaRecorder = null;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error stopping recorder", e);
        }

        if (recordingHandler != null && recordingRunnable != null) {
            recordingHandler.removeCallbacks(recordingRunnable);
            recordingRunnable = null;
            recordingHandler = null;
        }

        if (layoutRecording != null) layoutRecording.setVisibility(View.GONE);
        if (layoutFooterMain != null) layoutFooterMain.setVisibility(View.VISIBLE);

        if (audioPath != null) {
            File f = new File(audioPath);
            if (f.exists()) {
                addAudioView(audioPath, true);
                Log.d(TAG, "Recording saved and added to UI: " + audioPath);
            } else {
                Log.w(TAG, "Recorded file not found after stop: " + audioPath);
            }
        }

        audioPath = null;
    }

    private void cancelRecording() {
        try {
            if (mediaRecorder != null) {
                try {
                    mediaRecorder.stop();
                } catch (RuntimeException stopEx) {
                    Log.w(TAG, "mediaRecorder.stop() threw during cancel", stopEx);
                }
                mediaRecorder.release();
                mediaRecorder = null;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error stopping recorder on cancel", e);
        }

        if (recordingHandler != null && recordingRunnable != null) {
            recordingHandler.removeCallbacks(recordingRunnable);
            recordingRunnable = null;
            recordingHandler = null;
        }

        if (audioPath != null) {
            File f = new File(audioPath);
            if (f.exists()) {
                boolean deleted = f.delete();
                Log.d(TAG, "Cancelled recording - deleted file=" + deleted + ", path=" + audioPath);
            }
        }
        audioPath = null;

        if (layoutRecording != null) layoutRecording.setVisibility(View.GONE);
        if (layoutFooterMain != null) layoutFooterMain.setVisibility(View.VISIBLE);

        Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show();
    }

    private void addAudioView(String path, boolean addTrailingEditText) {
         Log.d(TAG, "addAudioView called with path=" + path);
         if (path == null) return;

         try {
             View audioView = getLayoutInflater().inflate(R.layout.item_audio_player, contentContainer, false);

             audioView.setTag("AUDIO_" + path);

             ImageButton btnPlay = audioView.findViewById(R.id.btnPlayAudio);
             TextView tvDuration = audioView.findViewById(R.id.tvAudioDuration);
             ImageButton btnDelete = audioView.findViewById(R.id.btnDeleteAudio);

             final MediaPlayer mp = new MediaPlayer();
             try {
                 mp.setDataSource(path);
                 mp.prepare();
             } catch (Exception e) {
                 Log.e(TAG, "Error preparing MediaPlayer for " + path, e);
                 Toast.makeText(this, "Không thể phát file âm thanh", Toast.LENGTH_SHORT).show();
                 return;
             }

             btnPlay.setTag(path);

             activePlayers.add(mp);
             playerButtonMap.put(mp, btnPlay);

             int durationMs = mp.getDuration();
             int ds = durationMs / 1000;
             int mm = ds / 60;
             int ss = ds % 60;
             tvDuration.setText(String.format(Locale.getDefault(), "%02d:%02d", mm, ss));

             btnPlay.setOnClickListener(v -> {
                 try {
                     for (MediaPlayer other : new ArrayList<>(activePlayers)) {
                         if (other != mp) {
                             try {
                                 if (other.isPlaying()) {
                                     other.pause();
                                     ImageButton otherBtn = playerButtonMap.get(other);
                                     if (otherBtn != null) {
                                         otherBtn.setImageResource(android.R.drawable.ic_media_play);
                                     }
                                 }
                             } catch (Exception ex) {
                                 Log.w(TAG, "Error pausing other player", ex);
                             }
                         }
                     }

                     if (!mp.isPlaying()) {
                         mp.start();
                         btnPlay.setImageResource(android.R.drawable.ic_media_pause);
                         Log.d(TAG, "Playing audio: " + path);
                     } else {
                         mp.pause();
                         btnPlay.setImageResource(android.R.drawable.ic_media_play);
                         Log.d(TAG, "Paused audio: " + path);
                     }
                 } catch (Exception e) {
                     Log.e(TAG, "Playback error", e);
                     Toast.makeText(this, "Lỗi phát âm thanh", Toast.LENGTH_SHORT).show();
                 }
             });

             mp.setOnCompletionListener(mediaPlayer -> {
                 try {
                     ImageButton pb = playerButtonMap.get(mediaPlayer);
                     if (pb != null) {
                         pb.setImageResource(android.R.drawable.ic_media_play);
                     }
                     mediaPlayer.seekTo(0);
                     Log.d(TAG, "Audio playback completed");
                 } catch (Exception e) {
                     Log.w(TAG, "Error in onCompletion", e);
                 }
             });

             btnDelete.setOnClickListener(v -> {
                 try {
                     if (mp.isPlaying()) mp.stop();
                 } catch (Exception e) {
                     Log.w(TAG, "Error stopping MediaPlayer on delete", e);
                 }
                 try { mp.release(); } catch (Exception ignored) {}
                 activePlayers.remove(mp);
                 playerButtonMap.remove(mp);

                 File f = new File(path);
                 if (f.exists()) {
                     boolean deleted = f.delete();
                     Log.d(TAG, "Audio file deleted=" + deleted + ", path=" + path);
                 }

                 int audioIndex = contentContainer.indexOfChild(audioView);

                 contentContainer.removeView(audioView);

                 if (audioIndex < contentContainer.getChildCount()) {
                     View nextView = contentContainer.getChildAt(audioIndex);
                     if (nextView instanceof EditText) {
                         EditText nextEt = (EditText) nextView;
                         if (nextEt.getText().toString().trim().isEmpty()) {
                             contentContainer.removeView(nextEt);
                             Log.d(TAG, "Removed empty trailing EditText after audio deletion");
                         }
                     }
                 }

                 Toast.makeText(this, "Đã xóa âm thanh", Toast.LENGTH_SHORT).show();
             });

             contentContainer.addView(audioView);
             Log.d(TAG, "Audio view added to container");

            if (addTrailingEditText) {
                EditText newEt = new EditText(this);
                newEt.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
                newEt.setBackgroundResource(android.R.color.transparent);
                newEt.setTextColor(getResources().getColor(R.color.text_white));
                newEt.setTextSize(16f);
                newEt.setMinLines(3);
                newEt.setFocusable(true);
                newEt.setFocusableInTouchMode(true);
                newEt.setCursorVisible(true);
                newEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                newEt.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);

                contentContainer.addView(newEt);

                newEt.post(() -> {
                    newEt.requestFocus();
                    InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.showSoftInput(newEt, InputMethodManager.SHOW_IMPLICIT);
                    }
                });
                Log.d(TAG, "Trailing EditText added (no hint) and focused");
            }

         } catch (Exception e) {
             Log.e(TAG, "addAudioView failed", e);
             Toast.makeText(this, "Error: " + e.toString(), Toast.LENGTH_LONG).show();
         }
     }

    private String moveFileToInternal(String srcPath) {
        if (srcPath == null) return null;
        try {
            File src = new File(srcPath);
            if (!src.exists()) return null;

            File destDir = new File(getFilesDir(), "note_audios");
            if (!destDir.exists()) destDir.mkdirs();

            File dest = new File(destDir, src.getName());

            if (src.getAbsolutePath().equals(dest.getAbsolutePath())) return dest.getAbsolutePath();

            try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) {
                    out.write(buf, 0, len);
                }
                out.flush();
            }

            try { src.delete(); } catch (Exception ignore) {}
            return dest.getAbsolutePath();
        } catch (IOException e) {
            Log.e(TAG, "Failed to move audio file to internal storage: " + srcPath, e);
            return null;
        }
    }

    private String moveFileToInternalStorage(String sourcePath) {
        if (sourcePath == null) return null;
        String movedFullPath = moveFileToInternal(sourcePath);
        if (movedFullPath == null) return null;
        return new File(movedFullPath).getName();
    }

    private String moveFileToInternalToFolder(String srcPath, String folderName) {
        if (srcPath == null) return null;
        try {
            File src = new File(srcPath);
            if (!src.exists()) return null;

            File destDir = new File(getFilesDir(), folderName);
            if (!destDir.exists()) destDir.mkdirs();

            File dest = new File(destDir, src.getName());

            if (src.getAbsolutePath().equals(dest.getAbsolutePath())) return dest.getAbsolutePath();

            try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
                out.flush();
            }

            try { src.delete(); } catch (Exception ignore) {}
            return dest.getAbsolutePath();
        } catch (IOException e) {
            Log.e(TAG, "Failed to move file to internal folder '" + folderName + "': " + srcPath, e);
            return null;
        }
    }

    private EditText createEditText(String htmlContent) {
        EditText et = new EditText(this);
        et.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        et.setHint(getString(R.string.content_hint));
        et.setBackgroundResource(android.R.color.transparent);
        et.setTextColor(getResources().getColor(R.color.text_white));
        et.setTextSize(16f);
        et.setMinLines(3);
        et.setFocusable(true);
        et.setFocusableInTouchMode(true);
        et.setCursorVisible(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        et.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);

        if (htmlContent != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                et.setText(Html.fromHtml(htmlContent, Html.FROM_HTML_MODE_COMPACT));
            } else {
                et.setText(Html.fromHtml(htmlContent));
            }
        }

        return et;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (mediaRecorder != null) { mediaRecorder.release(); mediaRecorder = null; } } catch (Exception e) {}
        if (recordingHandler != null && recordingRunnable != null) {
            recordingHandler.removeCallbacks(recordingRunnable);
            recordingRunnable = null;
            recordingHandler = null;
        }

        try {
            for (MediaPlayer mp : new ArrayList<>(activePlayers)) {
                try {
                    if (mp != null) {
                        if (mp.isPlaying()) mp.stop();
                        mp.release();
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Error releasing MediaPlayer", e);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Error cleaning up media players", e);
        } finally {
            activePlayers.clear();
            playerButtonMap.clear();
        }
    }

    private void applyStyle(StyleSpan styleSpan) {
        View focusedView = getCurrentFocus();

        if (!(focusedView instanceof EditText)) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }

        EditText et = (EditText) focusedView;
        int start = et.getSelectionStart();
        int end = et.getSelectionEnd();

        if (start < 0 || end <= start) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }

        Editable text = et.getText();
        text.setSpan(styleSpan, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        Log.d(TAG, "Applied style to focused EditText");
    }

    private void applySize(float proportion) {
        View focusedView = getCurrentFocus();

        if (!(focusedView instanceof EditText)) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }

        EditText et = (EditText) focusedView;
        int start = et.getSelectionStart();
        int end = et.getSelectionEnd();

        if (start < 0 || end <= start) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }

        Editable text = et.getText();
        text.setSpan(new RelativeSizeSpan(proportion), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        Log.d(TAG, "Applied size " + proportion + " to focused EditText");
    }

    private String getCustomHtml(EditText et) {
        Editable text = et.getText();
        int len = text.length();

        if (len == 0) {
            return "";
        }

        java.util.TreeSet<Integer> boundaries = new java.util.TreeSet<>();
        boundaries.add(0);
        boundaries.add(len);

        RelativeSizeSpan[] sizeSpans = text.getSpans(0, len, RelativeSizeSpan.class);
        for (RelativeSizeSpan s : sizeSpans) {
            boundaries.add(text.getSpanStart(s));
            boundaries.add(text.getSpanEnd(s));
        }

        StyleSpan[] styleSpans = text.getSpans(0, len, StyleSpan.class);
        for (StyleSpan s : styleSpans) {
            boundaries.add(text.getSpanStart(s));
            boundaries.add(text.getSpanEnd(s));
        }

        java.util.List<Integer> points = new java.util.ArrayList<>(boundaries);
        StringBuilder out = new StringBuilder();

        for (int i = 0; i < points.size() - 1; i++) {
            int start = points.get(i);
            int end = points.get(i + 1);
            if (start >= end) continue;

            CharSequence chunk = text.subSequence(start, end);
            String chunkStr = chunk.toString();

            if (chunkStr.isEmpty()) continue;

            RelativeSizeSpan[] rss = text.getSpans(start, end, RelativeSizeSpan.class);
            int heading = 0;
            if (rss != null && rss.length > 0) {
                float size = rss[0].getSizeChange();
                if (Math.abs(size - 2.0f) < 0.01f) heading = 1;
                else if (Math.abs(size - 1.5f) < 0.01f) heading = 2;
                else if (Math.abs(size - 1.25f) < 0.01f) heading = 3;
            }

            boolean bold = false;
            boolean italic = false;
            StyleSpan[] ss = text.getSpans(start, end, StyleSpan.class);
            if (ss != null) {
                for (StyleSpan s : ss) {
                    int st = s.getStyle();
                    // handle combined styles (BOLD_ITALIC) using bitmask checks
                    if ((st & android.graphics.Typeface.BOLD) != 0) bold = true;
                    if ((st & android.graphics.Typeface.ITALIC) != 0) italic = true;
                }
            }

            String escaped = android.text.TextUtils.htmlEncode(chunkStr);
            escaped = escaped.replace("\n", "<br/>");

            String inner = escaped;
            if (italic) inner = "<i>" + inner + "</i>";
            if (bold) inner = "<b>" + inner + "</b>";

            if (heading == 1) {
                out.append("<h1>").append(inner).append("</h1>");
            } else if (heading == 2) {
                out.append("<h2>").append(inner).append("</h2>");
            } else if (heading == 3) {
                out.append("<h3>").append(inner).append("</h3>");
            } else {
                out.append(inner);
            }
        }

        return out.toString();
    }

    private void showMoreOptionsMenu(View anchor) {
        PopupMenu popupMenu = new PopupMenu(this, anchor);

        popupMenu.getMenu().add(0, 3, 0, "Thêm vào thư mục");
        popupMenu.getMenu().add(0, 2, 1, "Xóa");

        popupMenu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                switch (item.getItemId()) {

                    case 3:
                        try {
                            Intent it = new Intent(NoteEditorActivity.this, FolderListActivity.class);
                            startActivityForResult(it, REQ_PICK_FOLDER);
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to open folder picker", e);
                            Toast.makeText(NoteEditorActivity.this, "Không thể mở danh sách thư mục", Toast.LENGTH_SHORT).show();
                        }
                        return true;

                    case 2:
                        Log.d(TAG, "Delete selected");
                        showDeleteConfirmationDialog();
                        return true;

                    default:
                        return false;
                }
            }
        });

        popupMenu.show();
        Log.d(TAG, "PopupMenu displayed");
    }

    private void showDeleteConfirmationDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Xóa ghi chú");
        builder.setMessage("Bạn có chắc chắn muốn xóa ghi chú này không?");

        builder.setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                Log.d(TAG, "Delete confirmed");

                Intent resultIntent = new Intent();
                if (existingNote != null) {
                    resultIntent.putExtra("note_data", existingNote);
                }
                setResult(RESULT_DELETE, resultIntent);

                Toast.makeText(NoteEditorActivity.this,
                    "Ghi chú đã được xóa", Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        builder.setNegativeButton("Hủy", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                Log.d(TAG, "Delete cancelled");
                dialog.dismiss();
            }
        });

        AlertDialog dialog = builder.create();
        dialog.show();
        Log.d(TAG, "Delete confirmation dialog shown");
    }

    private void setupBackPressHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackPress();
            }
        });
    }

    private void handleBackPress() {
        String title = etTitle.getText().toString().trim();
        StringBuilder plainCheckSb = new StringBuilder();

        StringBuilder contentSb = new StringBuilder();
        List<String> collectedAudioPaths = new ArrayList<>();

        for (int i = 0; i < contentContainer.getChildCount(); i++) {
            View child = contentContainer.getChildAt(i);
            if (child == null) continue;

            if (child.getId() == R.id.etTitle || child.getId() == R.id.tvDate) continue;

            if (child instanceof EditText) {
                EditText et = (EditText) child;
                String htmlPart = getCustomHtml(et);
                contentSb.append(htmlPart);

                String plain = et.getText().toString().trim();
                if (!plain.isEmpty()) {
                    plainCheckSb.append(plain);
                }
            } else {
                View playBtn = child.findViewById(R.id.btnPlayAudio);
                if (playBtn instanceof ImageButton) {
                    String srcPath = (String) playBtn.getTag();
                    String newFilename = moveFileToInternalStorage(srcPath);
                    String newPath = null;
                    if (newFilename != null) {
                        File f = new File(new File(getFilesDir(), "note_audios"), newFilename);
                        newPath = f.getAbsolutePath();
                    } else {
                        newPath = srcPath;
                        if (newPath != null) {
                            collectedAudioPaths.add(newPath);
                        }
                    }

                    if (newPath != null) {
                        collectedAudioPaths.add(newPath);
                        String filename = new File(newPath).getName();
                        contentSb.append("<br>");
                        contentSb.append("[AUDIO:" + filename + "]");
                        contentSb.append("<br>");
                    }
                } else {
                    Object tagObj = child.getTag();
                    if (tagObj instanceof String) {
                        String tag = (String) tagObj;
                        if (tag != null && tag.startsWith("IMAGE_")) {
                            String srcPath = tag.substring("IMAGE_".length());
                            String movedFull = moveFileToInternalToFolder(srcPath, "note_images");
                            String finalPath = movedFull != null ? movedFull : srcPath;
                            if (finalPath != null) {
                                String filename = new File(finalPath).getName();
                                contentSb.append("<br>");
                                contentSb.append("[IMAGE:" + filename + "]");
                                contentSb.append("<br>");
                            }
                        }
                    }
                }
            }
        }

        String contentHtml = contentSb.toString();
        String contentPlain = plainCheckSb.toString();

        Log.d(TAG, "handleBackPress - Title: '" + title + "', Content plain: '" + contentPlain + "'");

        if (!TextUtils.isEmpty(title) || !TextUtils.isEmpty(contentPlain) || !collectedAudioPaths.isEmpty()) {
            Log.d(TAG, "Saving note...");

            String noteTitle = title;
            if (TextUtils.isEmpty(noteTitle)) {
                if (!TextUtils.isEmpty(contentPlain)) {
                    String[] lines = contentPlain.split("\n");
                    noteTitle = lines[0].length() > 30 ? lines[0].substring(0, 30) + "..." : lines[0];
                } else {
                    noteTitle = "Untitled";
                }
            }

            SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
            String timestamp = dateFormat.format(new Date());

            Note newNote = new Note(noteTitle, contentHtml, timestamp, collectedAudioPaths);

            if (existingNote != null) {
                newNote.setId(existingNote.getId());
                Log.d(TAG, "Edit mode - Preserving note ID: " + existingNote.getId());
            } else {
                Log.d(TAG, "Create mode - New note ID: " + newNote.getId());
            }

            String bgPath = null;
            if (bgImageView.getVisibility() == View.VISIBLE) {
                String bgUri = bgImageView.getTag() != null ? bgImageView.getTag().toString() : null;
                if (bgUri != null) {
                    bgPath = bgUri.startsWith("file://") ? bgUri.substring(7) : bgUri;
                }
            }
            newNote.setBackgroundPath(bgPath);


            String folderToAssign = selectedFolder;
            if (folderToAssign == null && existingNote != null) {
                try { folderToAssign = existingNote.getFolder(); } catch (Exception ignored) {}
            }
            newNote.setFolder(folderToAssign);

            Intent resultIntent = new Intent();
            resultIntent.putExtra("note_result", newNote);

            setResult(RESULT_OK, resultIntent);
            Log.d(TAG, "Note saved successfully - ID: " + newNote.getId() + ", Title: " + noteTitle);

            Toast.makeText(this, "Ghi chú đã được lưu", Toast.LENGTH_SHORT).show();
        } else {
            Log.d(TAG, "Both fields empty - canceling");
            setResult(RESULT_CANCELED);
        }

        finish();
    }

    private void setFormatButtonState(Button btn, boolean active) {
        if (btn == null) return;
        btn.setSelected(active);
        btn.setAlpha(active ? 1.0f : 0.6f);
    }

    private void toggleStyle(int style, Button btn) {
        View focusedView = getCurrentFocus();
        if (!(focusedView instanceof EditText)) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }
        EditText et = (EditText) focusedView;
        int start = et.getSelectionStart();
        int end = et.getSelectionEnd();
        if (start < 0 || end <= start) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }
        Editable text = et.getText();
        StyleSpan[] spans = text.getSpans(start, end, StyleSpan.class);
        boolean has = false;
        // treat style values as bit flags (Typeface.BOLD=1, ITALIC=2, BOLD_ITALIC=3)
        for (StyleSpan s : spans) {
            if ((s.getStyle() & style) != 0) { has = true; break; }
        }
        if (has) {
            for (StyleSpan s : spans) {
                int st = s.getStyle();
                if ((st & style) != 0) {
                    int spanStart = text.getSpanStart(s);
                    int spanEnd = text.getSpanEnd(s);
                    // remove the original span
                    text.removeSpan(s);
                    // if the span had other style bits, reapply the remaining bits for the original span range
                    int remaining = st & (~style);
                    if (remaining != 0) {
                        try {
                            text.setSpan(new StyleSpan(remaining), spanStart, spanEnd, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                        } catch (Exception ignored) {}
                    }
                }
            }
            setFormatButtonState(btn, false);
        } else {
            text.setSpan(new StyleSpan(style), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            setFormatButtonState(btn, true);
        }
    }

    private void toggleSize(float proportion, Button btn) {
        View focusedView = getCurrentFocus();
        if (!(focusedView instanceof EditText)) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }
        EditText et = (EditText) focusedView;
        int start = et.getSelectionStart();
        int end = et.getSelectionEnd();
        if (start < 0 || end <= start) {
            Toast.makeText(this, "Vui lòng chọn đoạn văn bản để định dạng", Toast.LENGTH_SHORT).show();
            return;
        }
        Editable text = et.getText();
        RelativeSizeSpan[] spans = text.getSpans(start, end, RelativeSizeSpan.class);
        boolean has = false;
        for (RelativeSizeSpan s : spans) {
            if (Math.abs(s.getSizeChange() - proportion) < 0.01f) { has = true; break; }
        }
        if (has) {
            for (RelativeSizeSpan s : spans) {
                if (Math.abs(s.getSizeChange() - proportion) < 0.01f) text.removeSpan(s);
            }
            setFormatButtonState(btn, false);
        } else {
            for (RelativeSizeSpan s : spans) text.removeSpan(s);
            text.setSpan(new RelativeSizeSpan(proportion), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            setFormatButtonState(btnH1, Math.abs(proportion - 2.0f) < 0.01f);
            setFormatButtonState(btnH2, Math.abs(proportion - 1.5f) < 0.01f);
            setFormatButtonState(btnH3, Math.abs(proportion - 1.25f) < 0.01f);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        try {
            if (requestCode == REQ_PAINT) {
                if (resultCode != RESULT_OK || data == null) {
                    Log.d(TAG, "PaintActivity cancelled or returned no data");
                    return;
                }

                if (data.hasExtra("saved_image_path")) {
                    String savedPath = data.getStringExtra("saved_image_path");
                    String replacedPath = data.hasExtra("replaced_image_path") ? data.getStringExtra("replaced_image_path") : null;
                    if (savedPath == null) return;

                    Log.d(TAG, "Re-edited image saved at: " + savedPath + ", replaced=" + replacedPath);

                    String newFilename = new File(savedPath).getName();
                    String oldFilename = replacedPath != null ? new File(replacedPath).getName() : null;

                    if (existingNote != null && replacedPath != null) {
                        try {
                            DataHelper dh = new DataHelper(this);
                            String curUser = dh.getCurrentUser();
                            if (curUser != null) {
                                java.util.List<Note> notes = dh.loadNotes(curUser);
                                boolean changed = false;
                                for (Note n : notes) {
                                    if (n.getId() == existingNote.getId()) {
                                        String content = n.getContent();
                                        if (content != null && oldFilename != null && content.contains("[IMAGE:" + oldFilename + "]")) {
                                            content = content.replace("[IMAGE:" + oldFilename + "]", "[IMAGE:" + newFilename + "]");
                                            n.setContent(content);
                                            changed = true;
                                            existingNote.setContent(content);
                                        }
                                    }
                                }
                                if (changed) {
                                    dh.saveNotes(curUser, notes);
                                    Log.d(TAG, "Persisted DB note content to use new image filename");
                                }
                            }
                        } catch (Exception ex) {
                            Log.w(TAG, "Failed persisting DB update after re-edit", ex);
                        }
                    }

                    try {
                        File newFile = new File(savedPath);
                        String newFname = newFile.getName();

                        for (int i = 0; i < contentContainer.getChildCount(); i++) {
                            View child = contentContainer.getChildAt(i);
                            if (child == null) continue;
                            Object tagObj = child.getTag();
                            if (!(tagObj instanceof String)) continue;
                            String tag = (String) tagObj;
                            if (!tag.startsWith("IMAGE_")) continue;

                            String path = tag.substring("IMAGE_".length());
                            String fname = new File(path).getName();

                            boolean match = false;
                            if (replacedPath != null && path.equals(replacedPath)) match = true;
                            if (!match && oldFilename != null && fname.equals(oldFilename)) match = true;
                            if (!match && fname.equals(newFname)) match = true;

                            if (match) {
                                try {
                                    ImageView iv = child.findViewById(R.id.item_image_view);
                                    if (iv != null) {
                                        iv.setImageURI(null);
                                        iv.invalidate();
                                        iv.setImageURI(android.net.Uri.fromFile(newFile));
                                        iv.invalidate();
                                    }
                                    child.setTag("IMAGE_" + savedPath);
                                    Log.d(TAG, "Refreshed image view for path=" + savedPath + " (child index=" + i + ")");
                                } catch (Throwable t) {
                                    Log.w(TAG, "Failed refreshing an image view", t);
                                }
                            }
                        }
                    } catch (Exception ex) {
                        Log.w(TAG, "Error refreshing image views after re-edit", ex);
                    }

                    return;
                }

                if (data.getData() != null) {
                    Uri imageUri = data.getData();
                    Log.d(TAG, "Received image Uri from PaintActivity: " + imageUri);

                    String savedPath = copyUriToInternal(imageUri, "note_images");
                    if (savedPath != null) {
                        addImageView(savedPath);
                    } else {
                        try {
                            int deleted = getContentResolver().delete(imageUri, null, null);
                            Log.w(TAG, "Failed to copy image to internal; attempted to delete source uri, rowsDeleted=" + deleted + ", uri=" + imageUri);
                        } catch (Exception ex) {
                            Log.w(TAG, "Failed to delete source image URI after copy failure", ex);
                        }
                        Toast.makeText(this, "Không thể lưu ảnh vẽ", Toast.LENGTH_SHORT).show();
                    }
                    return;
                }

                if (data.hasExtra("saved_image_uri")) {
                    String savedUrl = data.getStringExtra("saved_image_uri");
                    if (savedUrl != null) {
                        Uri imageUri = Uri.parse(savedUrl);
                        String savedPath = copyUriToInternal(imageUri, "note_images");
                        if (savedPath != null) addImageView(savedPath);
                        else {
                            try {
                                int deleted = getContentResolver().delete(imageUri, null, null);
                                Log.w(TAG, "Failed to copy image to internal; attempted to delete source uri, rowsDeleted=" + deleted + ", uri=" + imageUri);
                            } catch (Exception ex) {
                                Log.w(TAG, "Failed to delete source image URI after copy failure", ex);
                            }
                        }
                    }
                }

                return;
            }

            if (requestCode == REQ_PICK_IMAGE || requestCode == REQ_PICK_BG) {
                if (resultCode != RESULT_OK || data == null) {
                    Log.d(TAG, "Image picker canceled or returned no data");
                    return;
                }
                Uri imageUri = data.getData();
                if (imageUri == null) {
                    Log.w(TAG, "Image picker returned null uri");
                    return;
                }

                Log.d(TAG, "Picked image uri=" + imageUri + " for requestCode=" + requestCode);

                String folder = (requestCode == REQ_PICK_BG) ? "note_backgrounds" : "note_images";
                String savedPath = copyUriToInternal(imageUri, folder);
                if (savedPath != null) {
                    if (requestCode == REQ_PICK_BG) {
                        try {
                            Uri bgUri = Uri.fromFile(new File(savedPath));
                            bgImageView.setImageURI(null);
                            bgImageView.invalidate();
                            bgImageView.setImageURI(bgUri);
                            bgImageView.setTag(savedPath);
                            bgImageView.setVisibility(View.VISIBLE);
                            rootLayout.setBackgroundColor(getResources().getColor(android.R.color.transparent));
                            Log.d(TAG, "Background image saved and applied: " + savedPath);
                        } catch (Exception e) {
                            Log.e(TAG, "Failed setting background image", e);
                            Toast.makeText(this, "Không thể áp dụng nền", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        insertImageAtCursor(savedPath);
                    }
                } else {
                    try {
                        int deleted = getContentResolver().delete(imageUri, null, null);
                        Log.w(TAG, "Failed to copy picked image to internal; attempted to delete source uri, rowsDeleted=" + deleted + ", uri=" + imageUri);
                    } catch (Exception ex) {
                        Log.w(TAG, "Failed to delete source image URI after copy failure", ex);
                    }
                    Toast.makeText(this, "Không thể lưu ảnh", Toast.LENGTH_SHORT).show();
                }
                return;
            }

            if (requestCode == REQ_PICK_FOLDER) {
                if (resultCode == RESULT_OK && data != null) {
                    String folderPath = data.getStringExtra("selected_folder");
                    if (folderPath != null) {
                        selectedFolder = folderPath;
                        Toast.makeText(this, "Thư mục đã được chọn", Toast.LENGTH_SHORT).show();
                        Log.d(TAG, "Selected folder: " + selectedFolder);
                    }
                }
                return;
            }

        } catch (Exception e) {
            Log.e(TAG, "Error handling activity result", e);
            Toast.makeText(this, "Lỗi khi nhận dữ liệu", Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshImageViewsForPath(String savedPath) {
        if (savedPath == null) return;
        try {
            for (int i = 0; i < contentContainer.getChildCount(); i++) {
                View child = contentContainer.getChildAt(i);
                if (child == null) continue;
                Object tagObj = child.getTag();
                if (tagObj instanceof String) {
                    String tag = (String) tagObj;
                    if (tag.startsWith("IMAGE_")) {
                        String path = tag.substring("IMAGE_".length());
                        String fname1 = new File(path).getName();
                        String fname2 = new File(savedPath).getName();
                        if (path.equals(savedPath) || fname1.equals(fname2)) {
                            try {
                                ImageView iv = child.findViewById(R.id.item_image_view);
                                if (iv != null) {
                                    iv.setImageURI(android.net.Uri.fromFile(new File(savedPath)));
                                }
                                child.setTag("IMAGE_" + savedPath);
                                Log.d(TAG, "Refreshed image view for path=" + savedPath);
                            } catch (Exception e) {
                                Log.w(TAG, "Failed refreshing image view", e);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "refreshImageViewsForPath error", e);
        }
    }

    private String copyUriToInternal(Uri uri, String folderName) {
        if (uri == null) return null;
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            File destDir = new File(getFilesDir(), folderName);
            if (!destDir.exists()) destDir.mkdirs();
            String filename = "drawing_" + System.currentTimeMillis() + ".png";
            File dest = new File(destDir, filename);
            try (OutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
                out.flush();
            }
            try { in.close(); } catch (Exception ignore) {}
            return dest.getAbsolutePath();
        } catch (Exception e) {
            Log.e(TAG, "Failed to copy uri to internal: " + uri, e);
            return null;
        }
    }

    private void addImageView(String imagePath) {
        try {
            View v = createImageBlock(imagePath);
            contentContainer.addView(v);

            EditText newEt = createEditText(null);
            contentContainer.addView(newEt);
        } catch (Exception e) {
            Log.e(TAG, "addImageView failed", e);
            Toast.makeText(this, "Không thể chèn ảnh vào ghi chú", Toast.LENGTH_SHORT).show();
        }
    }

    private View createImageBlock(String imagePath) {
        View v = getLayoutInflater().inflate(R.layout.item_image, contentContainer, false);
        ImageView iv = v.findViewById(R.id.item_image_view);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ViewGroup.LayoutParams lp = iv.getLayoutParams();
        if (lp != null) {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            iv.setLayoutParams(lp);
        }
        iv.setImageURI(android.net.Uri.fromFile(new File(imagePath)));
        v.setTag("IMAGE_" + imagePath);

        v.setOnClickListener(view -> {
            try {
                Object tagObj = view.getTag();
                if (tagObj instanceof String) {
                    String t = (String) tagObj;
                    if (t.startsWith("IMAGE_")) {
                        String currentPath = t.substring("IMAGE_".length());
                        Intent i = new Intent(this, PaintActivity.class);
                        i.putExtra("edit_image_path", currentPath);
                        startActivityForResult(i, REQ_PAINT);
                        Log.d(TAG, "Launching PaintActivity for re-edit: " + currentPath);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to launch PaintActivity for re-edit", e);
                Toast.makeText(this, "Không thể mở công cụ vẽ", Toast.LENGTH_SHORT).show();
            }
        });

        v.setOnLongClickListener(view -> {
            try {
                String tag = (String) view.getTag();
                if (tag == null || !tag.startsWith("IMAGE_")) return true;
                final String path = tag.substring("IMAGE_".length());
                new AlertDialog.Builder(this)
                    .setTitle("Xóa ảnh")
                    .setMessage("Bạn có chắc chắn muốn xóa ảnh này?")
                    .setPositiveButton("Xóa", (dialog, which) -> {
                        try {
                            int idx = contentContainer.indexOfChild(view);
                            contentContainer.removeView(view);

                            if (idx < contentContainer.getChildCount()) {
                                View next = contentContainer.getChildAt(idx);
                                if (next instanceof EditText) {
                                    EditText et = (EditText) next;
                                    if (et.getText().toString().trim().isEmpty()) {
                                        contentContainer.removeView(et);
                                    }
                                }
                            }

                            try {
                                File f = new File(path);
                                if (f.exists()) {
                                    boolean deleted = f.delete();
                                    Log.d(TAG, "Deleted image file=" + deleted + ", path=" + path);
                                }
                            } catch (Exception ex) {
                                Log.w(TAG, "Failed deleting image file", ex);
                            }

                            if (existingNote != null) {
                                try {
                                    DataHelper dh = new DataHelper(this);
                                    String curUser = dh.getCurrentUser();
                                    if (curUser != null) {
                                        java.util.List<Note> notes = dh.loadNotes(curUser);
                                        boolean changed = false;
                                        for (Note n : notes) {
                                            if (n.getId() == existingNote.getId()) {
                                                String content = n.getContent();
                                                if (content != null) {
                                                    String filename = new File(path).getName();
                                                    String placeholder = "[IMAGE:" + filename + "]";
                                                    if (content.contains(placeholder)) {
                                                        content = content.replace(placeholder, "");
                                                        n.setContent(content);
                                                        changed = true;
                                                    }
                                                }
                                            }
                                        }
                                        if (changed) {
                                            dh.saveNotes(curUser, notes);
                                            Log.d(TAG, "Updated DB to remove image placeholder for note id=" + existingNote.getId());
                                        }
                                    }
                                } catch (Exception ex) {
                                    Log.w(TAG, "Failed updating DB after image delete", ex);
                                }
                            }

                            Toast.makeText(this, "Ảnh đã được xóa", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {
                            Log.e(TAG, "Error while deleting image block", e);
                            Toast.makeText(this, "Không thể xóa ảnh", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Hủy", (d, w) -> d.dismiss())
                    .show();
            } catch (Exception e) {
                Log.e(TAG, "onLongClick error", e);
            }
            return true;
        });

        return v;
    }

    private void insertImageAtCursor(String imagePath) {
        try {
            View focused = getCurrentFocus();
            int insertIndex = -1;
            EditText focusedEt = null;

            if (focused instanceof EditText) {
                View parent = (View) focused.getParent();
                if (parent == contentContainer || contentContainer.indexOfChild(focused) >= 0) {
                    focusedEt = (EditText) focused;
                    insertIndex = contentContainer.indexOfChild(focusedEt);
                }
            }

            if (focusedEt == null) {
                View v = createImageBlock(imagePath);
                contentContainer.addView(v);
                EditText newEt = createEditText(null);
                contentContainer.addView(newEt);
                return;
            }

            int selStart = Math.max(0, focusedEt.getSelectionStart());
            int selEnd = Math.max(0, focusedEt.getSelectionEnd());
            if (selStart < 0) selStart = 0;
            if (selEnd < 0) selEnd = 0;
            int start = Math.min(selStart, selEnd);
            int end = Math.max(selStart, selEnd);

            String fullText = focusedEt.getText().toString();
            String before = fullText.substring(0, start);
            String after = fullText.substring(end);

            focusedEt.setText(before);

            View imageBlock = createImageBlock(imagePath);
            int idx = contentContainer.indexOfChild(focusedEt);
            contentContainer.addView(imageBlock, idx + 1);

            EditText newEt = createEditText(null);
            if (after != null && !after.isEmpty()) {
                newEt.setText(after);
            }
            contentContainer.addView(newEt, idx + 2);

            newEt.post(() -> {
                newEt.requestFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(newEt, InputMethodManager.SHOW_IMPLICIT);
            });

        } catch (Exception e) {
            Log.e(TAG, "insertImageAtCursor failed", e);
            addImageView(imagePath);
        }
    }

}
