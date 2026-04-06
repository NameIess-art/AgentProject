package com.nameless.agentproject.model;

public record ExternalRecord(
        String userId,
        String feature,
        String efficiency,
        String consumables,
        String comparison,
        String month
) {

    public String toPromptText() {
        return """
                用户画像：%s
                使用表现：%s
                耗材状态：%s
                同类对比：%s
                """.formatted(
                normalize(feature),
                normalize(efficiency),
                normalize(consumables),
                normalize(comparison)
        ).trim();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.replace("\\n", "\n");
    }
}
