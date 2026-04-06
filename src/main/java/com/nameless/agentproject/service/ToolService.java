package com.nameless.agentproject.service;

import com.nameless.agentproject.model.SessionContext;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ToolService {

    private static final List<String> CITIES = List.of("深圳", "合肥", "杭州");

    private final ExternalDataService externalDataService;

    public ToolService(ExternalDataService externalDataService) {
        this.externalDataService = externalDataService;
    }

    public String getWeather(String city) {
        return "城市%s天气为晴天，气温26摄氏度，空气湿度50%%，南风3级，AQI21，未来2小时降雨概率较低。".formatted(city);
    }

    public String getUserLocation(SessionContext sessionContext) {
        if (sessionContext.getCity() == null) {
            int index = Math.floorMod(sessionContext.getSessionId().hashCode(), CITIES.size());
            sessionContext.setCity(CITIES.get(index));
        }
        return sessionContext.getCity();
    }

    public String getUserId(SessionContext sessionContext) {
        if (sessionContext.getUserId() == null) {
            int value = 1001 + Math.floorMod(sessionContext.getSessionId().hashCode(), 10);
            sessionContext.setUserId(String.valueOf(value));
        }
        return sessionContext.getUserId();
    }

    public String getCurrentMonth() {
        String latestMonth = externalDataService.latestMonth();
        if (latestMonth != null && !latestMonth.isBlank()) {
            return latestMonth;
        }
        return YearMonth.now().toString();
    }

    public void fillContextForReport(SessionContext sessionContext) {
        sessionContext.setReportMode(true);
    }
}
