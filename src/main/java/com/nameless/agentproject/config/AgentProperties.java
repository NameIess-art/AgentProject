package com.nameless.agentproject.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "agent")
public class AgentProperties {

    private final Llm llm = new Llm();
    private final Rag rag = new Rag();
    private final Prompts prompts = new Prompts();

    public Llm getLlm() {
        return llm;
    }

    public Rag getRag() {
        return rag;
    }

    public Prompts getPrompts() {
        return prompts;
    }

    public static class Llm {
        private String baseUrl;
        private String apiKey;
        private String chatModel;
        private String embeddingModel;
        private double temperature = 0.3D;

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getChatModel() {
            return chatModel;
        }

        public void setChatModel(String chatModel) {
            this.chatModel = chatModel;
        }

        public String getEmbeddingModel() {
            return embeddingModel;
        }

        public void setEmbeddingModel(String embeddingModel) {
            this.embeddingModel = embeddingModel;
        }

        public double getTemperature() {
            return temperature;
        }

        public void setTemperature(double temperature) {
            this.temperature = temperature;
        }
    }

    public static class Rag {
        private String knowledgePath;
        private String externalDataPath;
        private int topK = 3;
        private int chunkSize = 200;
        private int chunkOverlap = 20;
        private List<String> allowedFileTypes = new ArrayList<>();

        public String getKnowledgePath() {
            return knowledgePath;
        }

        public void setKnowledgePath(String knowledgePath) {
            this.knowledgePath = knowledgePath;
        }

        public String getExternalDataPath() {
            return externalDataPath;
        }

        public void setExternalDataPath(String externalDataPath) {
            this.externalDataPath = externalDataPath;
        }

        public int getTopK() {
            return topK;
        }

        public void setTopK(int topK) {
            this.topK = topK;
        }

        public int getChunkSize() {
            return chunkSize;
        }

        public void setChunkSize(int chunkSize) {
            this.chunkSize = chunkSize;
        }

        public int getChunkOverlap() {
            return chunkOverlap;
        }

        public void setChunkOverlap(int chunkOverlap) {
            this.chunkOverlap = chunkOverlap;
        }

        public List<String> getAllowedFileTypes() {
            return allowedFileTypes;
        }

        public void setAllowedFileTypes(List<String> allowedFileTypes) {
            this.allowedFileTypes = allowedFileTypes;
        }
    }

    public static class Prompts {
        private String mainPath;
        private String ragPath;
        private String reportPath;
        private String answerRenderPath;
        private String reportRenderPath;

        public String getMainPath() {
            return mainPath;
        }

        public void setMainPath(String mainPath) {
            this.mainPath = mainPath;
        }

        public String getRagPath() {
            return ragPath;
        }

        public void setRagPath(String ragPath) {
            this.ragPath = ragPath;
        }

        public String getReportPath() {
            return reportPath;
        }

        public void setReportPath(String reportPath) {
            this.reportPath = reportPath;
        }

        public String getAnswerRenderPath() {
            return answerRenderPath;
        }

        public void setAnswerRenderPath(String answerRenderPath) {
            this.answerRenderPath = answerRenderPath;
        }

        public String getReportRenderPath() {
            return reportRenderPath;
        }

        public void setReportRenderPath(String reportRenderPath) {
            this.reportRenderPath = reportRenderPath;
        }
    }
}

