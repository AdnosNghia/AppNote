package com.example.notetest;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.TimeUnit;

public class TaskReminderWorker extends Worker {
    public TaskReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Data input = getInputData();
        long taskId = input.getLong("taskId", -1);
        String text = input.getString("text");
        long whenMillis = input.getLong("whenMillis", 0L);

        long now = System.currentTimeMillis();
        // If worker runs early for some reason, reschedule for remaining time
        if (whenMillis > 0 && now < whenMillis) {
            long delay = whenMillis - now;
            OneTimeWorkRequest w = new OneTimeWorkRequest.Builder(TaskReminderWorker.class)
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                    .setInputData(input)
                    .build();
            WorkManager.getInstance(getApplicationContext()).enqueueUniqueWork("task_reminder_" + taskId, ExistingWorkPolicy.REPLACE, w);
            return Result.success();
        }

        // Show notification now
        try {
            NotificationHelper.showNotificationNow(getApplicationContext(), taskId, text, whenMillis);
        } catch (Exception ignored) {}

        return Result.success();
    }
}

