package com.spring.restaurantdishes.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.restaurantdishes.model.ai.AspectAnalysisRaw;
import com.spring.restaurantdishes.model.ai.AspectResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 模型输出只作为候选，所有证据必须能在原评价中逐字定位。 */
@Component
@RequiredArgsConstructor
public class ReviewAspectParser {
    public static final Set<String> DIMENSIONS = Set.of("TASTE", "PORTION", "PRICE", "HYGIENE", "SERVICE", "QUEUE");
    private static final Set<String> SENTIMENTS = Set.of("POSITIVE", "NEUTRAL", "NEGATIVE");
    private final ObjectMapper objectMapper;

    public List<AspectResult> parse(String rawText, String reviewContent) {
        try {
            String json = rawText == null ? "" : rawText.strip();
            if (json.startsWith("```")) {
                json = json.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
            }
            AspectAnalysisRaw raw = objectMapper.readValue(json, AspectAnalysisRaw.class);
            if (raw.getAspects() == null || raw.getAspects().size() > DIMENSIONS.size()) {
                throw new IllegalArgumentException("维度数量不合法");
            }
            Set<String> seen = new HashSet<>();
            List<AspectResult> results = new ArrayList<>();
            for (AspectAnalysisRaw.Item item : raw.getAspects()) {
                if (item == null || !DIMENSIONS.contains(item.getDimension())
                        || !SENTIMENTS.contains(item.getSentiment())
                        || !seen.add(item.getDimension())) {
                    throw new IllegalArgumentException("维度、情感或维度唯一性校验失败");
                }
                String evidence = item.getEvidenceText();
                if (evidence == null || evidence.isBlank()) {
                    throw new IllegalArgumentException("证据不能为空");
                }
                int start = reviewContent.indexOf(evidence);
                if (start < 0) {
                    throw new IllegalArgumentException("模型证据不在评价原文中: " + item.getDimension());
                }
                results.add(new AspectResult(item.getDimension(), item.getSentiment(), evidence,
                        start, start + evidence.length()));
            }
            return List.copyOf(results);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("AI 输出不是合法的结构化 JSON", e);
        }
    }
}
