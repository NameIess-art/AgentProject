package com.nameless.agentproject;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextIntegrityTests {

    @Test
    void criticalFilesShouldContainReadableChineseAnchors() throws IOException {
        assertContains("README.md", "这是原扫地机器人 Agent 项目的 Java 重构版");
        assertContains("prompts/main_prompt.txt", "你是扫地机器人和扫拖一体机器人的专业智能客服");
        assertContains("prompts/rag_summarize.txt", "你是专注于“基于参考资料总结”的 AI 助手");
        assertContains("prompts/report_prompt.txt", "你是专业的扫地/扫拖机器人方面的报告写手");
        assertContains("src/main/resources/agent-prompts/general-answer.txt", "你是扫地机器人和扫拖一体机器人的专业智能客服");
        assertContains("src/main/resources/agent-prompts/report-render.txt", "你是专业的扫地/扫拖机器人报告写手");
        assertContains("src/main/java/com/nameless/agentproject/service/ExternalDataService.java", "外部数据文件不存在");
        assertContains("src/main/java/com/nameless/agentproject/service/PromptService.java", "无法加载 Prompt");
        assertContains("src/main/java/com/nameless/agentproject/model/ExternalRecord.java", "用户画像：");
    }

    @Test
    void criticalFilesShouldNotContainKnownMojibakeMarkers() throws IOException {
        List<String> files = List.of(
                "README.md",
                "prompts/main_prompt.txt",
                "prompts/rag_summarize.txt",
                "prompts/report_prompt.txt",
                "src/main/resources/agent-prompts/general-answer.txt",
                "src/main/resources/agent-prompts/report-render.txt",
                "src/main/java/com/nameless/agentproject/service/ExternalDataService.java",
                "src/main/java/com/nameless/agentproject/service/PromptService.java",
                "src/main/java/com/nameless/agentproject/model/ExternalRecord.java"
        );

        List<String> mojibakeMarkers = List.of(
                "浣犳槸",
                "閺",
                "鍔犺浇",
                "鐢ㄦ埛",
                "澶栭儴",
                "鏃犳硶鍔犺浇",
                "鍩轰簬鍙傝€冭祫鏂欐€荤粨"
        );

        for (String file : files) {
            String content = Files.readString(Path.of(file), StandardCharsets.UTF_8);
            for (String marker : mojibakeMarkers) {
                assertFalse(content.contains(marker), () -> file + " contains mojibake marker: " + marker);
            }
        }
    }

    private void assertContains(String file, String expected) throws IOException {
        String content = Files.readString(Path.of(file), StandardCharsets.UTF_8);
        assertTrue(content.contains(expected), () -> file + " should contain: " + expected);
    }
}
