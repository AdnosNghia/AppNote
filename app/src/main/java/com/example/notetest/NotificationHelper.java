package com.example.notetest;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Date;
import java.util.concurrent.TimeUnit;

public class NotificationHelper {
    // Unique work name prefix used to schedule/cancel work for a task
    private static String uniqueWorkNameFor(long taskId) {
        return "task_reminder_" + taskId;
    }

    public static void scheduleTaskReminder(Context ctx, long taskId, String text, long whenMillis) {
        try {
            if (text == null) text = "Nhiệm vụ";

            long now = System.currentTimeMillis();
            if (whenMillis <= 0 || whenMillis <= now) {
                // If scheduled time is not in the future, post immediately
                showNotificationNow(ctx, taskId, text, whenMillis);
                return;
            }

            long delay = whenMillis - now;

            // Prepare input data for worker
            Data input = new Data.Builder()
                    .putLong("taskId", taskId)
                    .putString("text", text)
                    .putLong("whenMillis", whenMillis)
                    .build();

            OneTimeWorkRequest w = new OneTimeWorkRequest.Builder(TaskReminderWorker.class)
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(input)
                    .build();

            // Enqueue unique work so repeated scheduling replaces previous for same taskId
            WorkManager wm = WorkManager.getInstance(ctx);
            wm.enqueueUniqueWork(uniqueWorkNameFor(taskId), ExistingWorkPolicy.REPLACE, w);

            // write a small scheduling log
            try {
                java.io.File lf = new java.io.File(ctx.getFilesDir(), "notif_scheduled.txt");
                java.io.FileOutputStream fos = new java.io.FileOutputStream(lf, true);
                try {
                    String line = new java.util.Date() + " | scheduled taskId=" + taskId + " | text=" + text + " | at=" + whenMillis + "\n";
                    fos.write(line.getBytes("UTF-8"));
                } finally { try { fos.close(); } catch (java.io.IOException ignored) {} }
            } catch (Exception ignored) {}

        } catch (Exception e) {
            try {
                String msg = new Date() + " | scheduleTaskReminder error: " + e.getClass().getSimpleName() + ": " + e.getMessage() + "\n";
                java.io.File f = new java.io.File(ctx.getFilesDir(), "notif_errors.txt");
                FileOutputStream fos = new FileOutputStream(f, true);
                try { fos.write(msg.getBytes()); } finally { try { fos.close(); } catch (IOException ignored) {} }
            } catch (Exception ignored) {}
        }
    }

    public static void cancelTaskReminder(Context ctx, long taskId) {
        try {
            // Cancel any visible notification
            androidx.core.app.NotificationManagerCompat.from(ctx).cancel((int) (taskId & 0xfffffff));

            // Cancel scheduled WorkManager work by unique name
            try {
                WorkManager wm = WorkManager.getInstance(ctx);
                wm.cancelUniqueWork(uniqueWorkNameFor(taskId));
            } catch (Exception ignored) {}

        } catch (Exception e) {
            try {
                String msg = new Date() + " | cancelTaskReminder error: " + e.getClass().getSimpleName() + ": " + e.getMessage() + "\n";
                java.io.File f = new java.io.File(ctx.getFilesDir(), "notif_errors.txt");
                FileOutputStream fos = new FileOutputStream(f, true);
                try { fos.write(msg.getBytes()); } finally { try { fos.close(); } catch (IOException ignored) {} }
            } catch (Exception ignored) {}
        }
    }

    // Public helper to display the notification now (Worker will call this)
    public static void showNotificationNow(Context ctx, long taskId, String text, long whenMillis) {
        try {
            String channelId = "tasks_channel";

            // Create channel on O+
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                android.app.NotificationManager nm = (android.app.NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    android.app.NotificationChannel ch = new android.app.NotificationChannel(channelId, "Tasks", android.app.NotificationManager.IMPORTANCE_DEFAULT);
                    nm.createNotificationChannel(ch);
                }
            }

            // Prepare intent to open the app when tapping the notification (optional)
            Intent open = new Intent(ctx, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            PendingIntent pi = PendingIntent.getActivity(ctx, (int) (taskId & 0xfffffff), open,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0));

            String content = "Tới giờ thực hiện nhiệm vụ: " + text;
            if (whenMillis > 0) {
                try {
                    java.text.DateFormat df = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
                    String timeLabel = df.format(new java.util.Date(whenMillis));
                    content = "Tới giờ (" + timeLabel + ") thực hiện nhiệm vụ: " + text;
                } catch (Exception ignored) {}
            }

            androidx.core.app.NotificationCompat.Builder b = new androidx.core.app.NotificationCompat.Builder(ctx, channelId)
                    .setContentTitle("Nhắc nhiệm vụ")
                    .setContentText(content)
                    .setSmallIcon(R.drawable.launcher_app)
                    .setContentIntent(pi)
                    .setAutoCancel(true);

            // write a small received log
            try {
                java.io.File lf = new java.io.File(ctx.getFilesDir(), "notif_received.txt");
                java.io.FileOutputStream fos = new java.io.FileOutputStream(lf, true);
                try {
                    String line = new java.util.Date() + " | received taskId=" + taskId + " | text=" + (text==null?"":text) + "\n";
                    fos.write(line.getBytes("UTF-8"));
                } finally { try { fos.close(); } catch (java.io.IOException ignored) {} }
            } catch (Exception ignored) {}

            // Check notification runtime permission on Android 13+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    return;
                }
            }

            androidx.core.app.NotificationManagerCompat.from(ctx).notify((int) (taskId & 0xfffffff), b.build());

        } catch (Exception ignored) {}
    }
}
