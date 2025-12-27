package com.example.notetest;

import java.io.Serializable;
import java.util.List;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Note implements Serializable {

    private long id;
    private String title;
    private String content;
    private String timestamp;
    private boolean isSelected = false;

    private List<String> audioPaths = new ArrayList<>();

    private String backgroundPath = null;
    // Folder/topic name (nullable). Empty or null = no folder
    private String folder = null;

    public Note(String title, String content, String timestamp) {
        this.id = System.currentTimeMillis();
        this.title = title;
        this.content = content;
        this.timestamp = timestamp;
    }

    public Note(String title, String content, String timestamp, List<String> audioPaths) {
        this.id = System.currentTimeMillis();
        this.title = title;
        this.content = content;
        this.timestamp = timestamp;
        if (audioPaths != null) this.audioPaths = new ArrayList<>(audioPaths);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        this.isSelected = selected;
    }


    public List<String> getAudioPaths() {
        return new ArrayList<>(audioPaths);
    }

    public void setAudioPaths(List<String> paths) {
        this.audioPaths.clear();
        if (paths != null) this.audioPaths.addAll(paths);
    }

    public void addAudioPath(String path) {
        if (path != null) this.audioPaths.add(path);
    }


    public void removeAudioPath(String path) {
        if (path != null) this.audioPaths.remove(path);
    }


    public String getBackgroundPath() {
        return backgroundPath;
    }


    public void setBackgroundPath(String path) {
        this.backgroundPath = path;
    }


    public void clearBackgroundPath() {
        this.backgroundPath = null;
    }

    public String getFolder() {
        return folder;
    }

    public void setFolder(String folder) {
        this.folder = folder == null ? null : (folder.isEmpty() ? null : folder);
    }

    public static String audioPlaceholder(String filename) {
        if (filename == null) return "";
        return "[AUDIO:" + filename + "]";
    }

    private static final Pattern AUDIO_PLACEHOLDER_PATTERN = Pattern.compile("\\[AUDIO:([^\\]]+)\\]");

    public static List<String> extractAudioFilenamesFromContent(String content) {
        List<String> results = new ArrayList<>();
        if (content == null) return results;
        Matcher m = AUDIO_PLACEHOLDER_PATTERN.matcher(content);
        while (m.find()) {
            String fname = m.group(1);
            if (fname != null && !fname.isEmpty()) results.add(fname);
        }
        return results;
    }

}
