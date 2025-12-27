package com.example.notetest;

import java.io.Serializable;

public class Task implements Serializable {

    private long id;
    private String content;
    private boolean isCompleted;
    private boolean isSelected;
    private long scheduledTime;

    public Task(String content) {
        this.id = System.currentTimeMillis();
        this.content = content;
        this.isCompleted = false;
        this.isSelected = false;
        this.scheduledTime = 0L;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public boolean isCompleted() {
        return isCompleted;
    }

    public void setCompleted(boolean completed) {
        isCompleted = completed;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        isSelected = selected;
    }

    public long getScheduledTime() {
        return scheduledTime;
    }

    public void setScheduledTime(long scheduledTime) {
        this.scheduledTime = scheduledTime;
    }
}
