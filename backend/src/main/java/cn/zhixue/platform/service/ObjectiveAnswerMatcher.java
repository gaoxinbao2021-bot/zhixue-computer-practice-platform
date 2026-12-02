package cn.zhixue.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class ObjectiveAnswerMatcher {
    private static final Set<String> OBJECTIVE_TYPES = Set.of(
        "SINGLE_CHOICE", "MULTIPLE_CHOICE", "TRUE_FALSE", "FILL_BLANK"
    );
    private final ObjectMapper objectMapper;

    public ObjectiveAnswerMatcher(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public boolean isObjective(String type) {
        return OBJECTIVE_TYPES.contains(type);
    }

    public boolean matches(String submitted, String expected, String type) {
        if (submitted == null || expected == null) return false;
        if ("FILL_BLANK".equals(type)) {
            String expectedValue = expected.trim();
            try {
                JsonNode parsed = objectMapper.readTree(expectedValue);
                if (parsed.isTextual()) expectedValue = parsed.asText();
            } catch (Exception ignored) {
                // The configured answer may be plain text rather than JSON.
            }
            return submitted.trim().equalsIgnoreCase(expectedValue);
        }
        try {
            JsonNode actual = parseJsonOrText(submitted);
            JsonNode target = parseJsonOrText(expected);
            if (actual.isArray() && target.isArray()) {
                List<String> left = new ArrayList<>();
                List<String> right = new ArrayList<>();
                actual.forEach(n -> left.add(n.asText()));
                target.forEach(n -> right.add(n.asText()));
                Collections.sort(left);
                Collections.sort(right);
                return left.equals(right);
            }
            if (actual.isTextual() && target.isBoolean()) {
                return Boolean.toString(Boolean.parseBoolean(actual.asText())).equals(target.asText());
            }
            if (actual.isBoolean() && target.isTextual()) {
                return Boolean.toString(actual.asBoolean()).equals(target.asText());
            }
            return actual.equals(target);
        } catch (Exception ignored) {
            return submitted.trim().equals(expected.trim());
        }
    }

    private JsonNode parseJsonOrText(String value) throws Exception {
        try {
            return objectMapper.readTree(value);
        } catch (Exception ignored) {
            return objectMapper.getNodeFactory().textNode(value.trim());
        }
    }
}