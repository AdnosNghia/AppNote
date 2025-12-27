package com.example.notetest;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.content.pm.PackageManager;
import androidx.core.content.ContextCompat;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.nio.charset.StandardCharsets;

public class NotificationReceiver extends BroadcastReceiver {
    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final String EXTRA_TASK_TEXT = "extra_task_text";
    public static final String EXTRA_TASK_TIME = "extra_task_time";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        // If boot completed, log and return (alarms should be re-registered by app if needed)
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            try {
                java.io.File lf = new java.io.File(context.getFilesDir(), "notif_received.txt");
                java.io.FileOutputStream fos = new java.io.FileOutputStream(lf, true);
                try {
                    String line = new java.util.Date() + " | BOOT_COMPLETED received\n";
                    fos.write(line.getBytes(StandardCharsets.UTF_8));
                } finally { try { fos.close(); } catch (java.io.IOException ignored) {} }
            } catch (Exception ignored) {}
            return;
        }

        long taskId = intent.getLongExtra(EXTRA_TASK_ID, -1);
        String text = intent.getStringExtra(EXTRA_TASK_TEXT);
        if (text == null) text = "Nhiệm vụ";
        long when = intent.getLongExtra(EXTRA_TASK_TIME, 0L);
        String timeLabel = "";
        try {
            if (when > 0) {
                java.text.DateFormat df = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
                timeLabel = df.format(new java.util.Date(when)) + " ";
            }
        } catch (Exception ignored) {}

        String channelId = "tasks_channel";
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(channelId, "Tasks", NotificationManager.IMPORTANCE_DEFAULT);
            nm.createNotificationChannel(ch);
        }

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pi = PendingIntent.getActivity(context, (int) (taskId & 0xfffffff), open, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT>=Build.VERSION_CODES.M?PendingIntent.FLAG_IMMUTABLE:0));

        String content = "Tới giờ thực hiện nhiệm vụ: " + text;
        if (!timeLabel.isEmpty()) {
            content = "Tới giờ (" + timeLabel.trim() + ") thực hiện nhiệm vụ: " + text;
        }

        NotificationCompat.Builder b = new NotificationCompat.Builder(context, channelId)
                .setContentTitle("Nhắc nhiệm vụ")
                .setContentText(content)
                .setSmallIcon(R.drawable.launcher_app)
                .setContentIntent(pi)
                .setAutoCancel(true);

        try {
            java.io.File lf = new java.io.File(context.getFilesDir(), "notif_received.txt");
            java.io.FileOutputStream fos = new java.io.FileOutputStream(lf, true);
            try {
                String line = new java.util.Date() + " | received taskId=" + taskId + " | text=" + (text==null?"":text) + "\n";
                fos.write(line.getBytes(StandardCharsets.UTF_8));
            } finally { try { fos.close(); } catch (java.io.IOException ignored) {} }
        } catch (Exception ignored) {}

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        NotificationManagerCompat.from(context).notify((int) (taskId & 0xfffffff), b.build());
    }
}
