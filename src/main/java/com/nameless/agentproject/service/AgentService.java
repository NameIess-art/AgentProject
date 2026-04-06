package com.nameless.agentproject.service;

import com.nameless.agentproject.model.ChatMessage;
import com.nameless.agentproject.model.ChatRequest;
import com.nameless.agentproject.model.ChatResponse;
import com.nameless.agentproject.model.ExternalRecord;
import com.nameless.agentproject.model.SessionContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AgentService {

    private static final Pattern YEAR_MONTH_PATTERN = Pattern.compile("(20\\d{2}-\\d{2})");
    private static final Pattern MONTH_ONLY_PATTERN = Pattern.compile("(\\d{1,2})月");
    private static final Pattern CITY_PATTERN = Pattern.compile("(北京|上海|深圳|广州|杭州|合肥|苏州|南京|成都|重庆|武汉|西安|天津|长沙)");

    private final PromptService promptService;
    private final OpenAiCompatibleChatClient chatClient;
    private final RagService ragService;
    private final ToolService toolService;
    private final ExternalDataService externalDataService;
    private final Map<String, SessionContext> sessions = new ConcurrentHashMap<>();

    public AgentService(
            PromptService promptService,
            OpenAiCompatibleChatClient chatClient,
            RagService ragService,
            ToolService toolService,
            ExternalDataService externalDataService
    ) {
        this.promptService = promptService;
        this.chatClient = chatClient;
        this.ragService = ragService;
        this.toolService = toolService;
        this.externalDataService = externalDataService;
    }

    public ChatResponse chat(ChatRequest request) {
        String sessionId = StringUtils.hasText(request.sessionId()) ? request.sessionId() : UUID.randomUUID().toString();
        SessionContext session = sessions.computeIfAbsent(sessionId, SessionContext::new);
        session.getHistory().add(ChatMessage.user(request.message()));

        String answer = generateAnswer(session, request.message().trim());
        session.getHistory().add(new ChatMessage("assistant", answer));
        return new ChatResponse(sessionId, answer);
    }

    public void streamChat(ChatRequest request, Consumer<String> chunkConsumer) {
        String sessionId = StringUtils.hasText(request.sessionId()) ? request.sessionId() : UUID.randomUUID().toString();
        SessionContext session = sessions.computeIfAbsent(sessionId, SessionContext::new);
        session.getHistory().add(ChatMessage.user(request.message()));

        StringBuilder answerBuilder = new StringBuilder();
        Consumer<String> cachingConsumer = chunk -> {
            answerBuilder.append(chunk);
            chunkConsumer.accept(chunk);
        };

        generateAnswerStream(session, request.message().trim(), cachingConsumer);
        session.getHistory().add(new ChatMessage("assistant", answerBuilder.toString()));
    }

    private String generateAnswer(SessionContext session, String message) {
        if (isReportIntent(message)) {
            return handleReport(session, message);
        }
        if (isWeatherIntent(message)) {
            return handleWeatherQuestion(session, message);
        }
        return ragService.summarize(message);
    }

    private void generateAnswerStream(SessionContext session, String message, Consumer<String> chunkConsumer) {
        if (isReportIntent(message)) {
            handleReportStream(session, message, chunkConsumer);
            return;
        }
        if (isWeatherIntent(message)) {
            handleWeatherQuestionStream(session, message, chunkConsumer);
            return;
        }
        ragService.streamSummarize(message, chunkConsumer);
    }

    private String handleReport(SessionContext session, String message) {
        String userId = toolService.getUserId(session);
        String month = extractMonth(message).orElseGet(toolService::getCurrentMonth);
        toolService.fillContextForReport(session);
        Optional<ExternalRecord> recordOptional = externalDataService.find(userId, month);

        if (recordOptional.isEmpty()) {
            return "我查到了当前用户ID是 %s，但 %s 暂时没有对应的使用记录，换一个月份试试会更稳妥。".formatted(userId, month);
        }

        ExternalRecord record = recordOptional.get();
        String knowledge = ragService.retrieveContext(record.feature() + " " + record.consumables() + " 保养建议");

        if (chatClient.isAvailable()) {
            String prompt = promptService.render(promptService.loadReportRenderPrompt(), Map.of(
                    "userId", userId,
                    "month", month,
                    "record", record.toPromptText(),
                    "knowledge", knowledge
            ));
            return chatClient.chat(List.of(ChatMessage.user(prompt)));
        }

        return buildLocalReport(userId, month, record);
    }

    private void handleReportStream(SessionContext session, String message, Consumer<String> chunkConsumer) {
        String userId = toolService.getUserId(session);
        String month = extractMonth(message).orElseGet(toolService::getCurrentMonth);
        toolService.fillContextForReport(session);
        Optional<ExternalRecord> recordOptional = externalDataService.find(userId, month);

        if (recordOptional.isEmpty()) {
            streamText("我查到了当前用户ID是 %s，但 %s 暂时没有对应的使用记录，换一个月份试试会更稳妥。".formatted(userId, month), chunkConsumer);
            return;
        }

        ExternalRecord record = recordOptional.get();
        String knowledge = ragService.retrieveContext(record.feature() + " " + record.consumables() + " 保养建议");

        if (chatClient.isAvailable()) {
            String prompt = promptService.render(promptService.loadReportRenderPrompt(), Map.of(
                    "userId", userId,
                    "month", month,
                    "record", record.toPromptText(),
                    "knowledge", knowledge
            ));
            chatClient.chatStream(List.of(ChatMessage.user(prompt)), chunkConsumer);
            return;
        }

        streamText(buildLocalReport(userId, month, record), chunkConsumer);
    }

    private String handleWeatherQuestion(SessionContext session, String message) {
        String city = extractCity(message).orElseGet(() -> toolService.getUserLocation(session));
        String weather = toolService.getWeather(city);
        String knowledge = ragService.retrieveContext("天气 湿度 雨天 拖地 晾干 防潮 " + message);

        if (chatClient.isAvailable()) {
            String prompt = promptService.render(promptService.loadAnswerRenderPrompt(), Map.of(
                    "question", message,
                    "weather", weather,
                    "knowledge", knowledge
            ));
            return chatClient.chat(List.of(ChatMessage.user(prompt)));
        }

        return """
                %s

                结合当前天气，建议你在拖地后保持通风，避免机器人底盘和拖布长期处于潮湿状态；如果家里灰尘较多或空气湿度偏高，记得更频繁地清理尘盒和滤网。
                """.formatted(weather).trim();
    }

    private void handleWeatherQuestionStream(SessionContext session, String message, Consumer<String> chunkConsumer) {
        String city = extractCity(message).orElseGet(() -> toolService.getUserLocation(session));
        String weather = toolService.getWeather(city);
        String knowledge = ragService.retrieveContext("天气 湿度 雨天 拖地 晾干 防潮 " + message);

        if (chatClient.isAvailable()) {
            String prompt = promptService.render(promptService.loadAnswerRenderPrompt(), Map.of(
                    "question", message,
                    "weather", weather,
                    "knowledge", knowledge
            ));
            chatClient.chatStream(List.of(ChatMessage.user(prompt)), chunkConsumer);
            return;
        }

        streamText("""
                %s

                结合当前天气，建议你在拖地后保持通风，避免机器人底盘和拖布长期处于潮湿状态；如果家里灰尘较多或空气湿度偏高，记得更频繁地清理尘盒和滤网。
                """.formatted(weather).trim(), chunkConsumer);
    }

    private String buildLocalReport(String userId, String month, ExternalRecord record) {
        return """
                # 黑马程序员扫地机器人使用情况报告与保养建议

                ## 用户概况
                - 用户ID：%s
                - 统计月份：%s
                - 画像：%s

                ## 使用表现
                %s

                ## 耗材与维护
                %s

                ## 建议
                - 结合当前记录，优先处理耗材余量偏低和高频故障项，避免清洁效率继续下滑。
                - 如果家里有地毯、宠物毛发或复杂家具区域，建议提高主刷清理频率，并定期检查缠绕。
                - 若近期计划提升清洁体验，可以围绕当前短板补充针对性设置，例如增压、沿边清扫或定时任务。
                """.formatted(
                userId,
                month,
                record.feature().replace("\\n", "；"),
                normalizeBullet(record.efficiency()),
                normalizeBullet(record.consumables())
        ).trim();
    }

    private boolean isReportIntent(String message) {
        return message.contains("报告") || message.contains("使用记录") || message.contains("统计") || message.contains("月报");
    }

    private boolean isWeatherIntent(String message) {
        return message.contains("天气")
                || message.contains("湿度")
                || message.contains("下雨")
                || message.contains("空气")
                || message.contains("城市")
                || message.contains("环境");
    }

    private Optional<String> extractMonth(String message) {
        Matcher yearMonthMatcher = YEAR_MONTH_PATTERN.matcher(message);
        if (yearMonthMatcher.find()) {
            return Optional.of(yearMonthMatcher.group(1));
        }

        Matcher monthMatcher = MONTH_ONLY_PATTERN.matcher(message);
        if (monthMatcher.find()) {
            int monthValue = Integer.parseInt(monthMatcher.group(1));
            if (monthValue >= 1 && monthValue <= 12) {
                String latestMonth = externalDataService.latestMonth();
                String inferredYear = latestMonth != null && latestMonth.length() >= 4
                        ? latestMonth.substring(0, 4)
                        : String.valueOf(java.time.Year.now().getValue());
                return Optional.of("%s-%02d".formatted(inferredYear, monthValue));
            }
        }
        return Optional.empty();
    }

    private Optional<String> extractCity(String message) {
        Matcher matcher = CITY_PATTERN.matcher(message);
        if (matcher.find()) {
            return Optional.of(matcher.group(1));
        }
        return Optional.empty();
    }

    private String normalizeBullet(String value) {
        return value.replace("\\n", "\n- ").replaceFirst("^", "- ");
    }

    private void streamText(String text, Consumer<String> chunkConsumer) {
        for (int index = 0; index < text.length(); index += 16) {
            int end = Math.min(text.length(), index + 16);
            chunkConsumer.accept(text.substring(index, end));
        }
    }
}
