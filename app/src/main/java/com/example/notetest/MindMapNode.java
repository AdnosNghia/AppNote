package com.example.notetest;

import android.graphics.Color;

import java.util.ArrayList;
import java.util.List;

public class MindMapNode {
    public final long id;
    public float x;
    public float y;
    public float radius;
    public String text;
    public MindMapNode parent;
    public final List<MindMapNode> children = new ArrayList<>();
    public String connectorLabel = null;
    public int color = Color.parseColor("#FFB000");
    public int textColor = Color.WHITE;

    public List<String> wrappedLines;
    public float measuredWidth;
    public float measuredHeight;

    public MindMapNode(long id, float x, float y, float radius, String text, MindMapNode parent) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.radius = radius;
        this.text = text;
        this.parent = parent;
        this.wrappedLines = new ArrayList<>();
        this.measuredWidth = 0f;
        this.measuredHeight = 0f;
    }
}
