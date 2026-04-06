package com.nameless.agentproject.model;

public class KnowledgeChunk {

    private final String id;
    private final String source;
    private final String content;
    private volatile float[] embedding;

    public KnowledgeChunk(String id, String source, String content) {
        this.id = id;
        this.source = source;
        this.content = content;
    }

    public String getId() {
        return id;
    }

    public String getSource() {
        return source;
    }

    public String getContent() {
        return content;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(float[] embedding) {
        this.embedding = embedding;
    }
}

