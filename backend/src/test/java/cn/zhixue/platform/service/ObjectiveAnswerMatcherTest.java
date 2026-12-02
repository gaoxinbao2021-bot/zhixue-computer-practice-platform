package cn.zhixue.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ObjectiveAnswerMatcherTest {
    private final ObjectiveAnswerMatcher matcher = new ObjectiveAnswerMatcher(new ObjectMapper());

    @Test void recognizesObjectiveQuestionTypes() {
        assertTrue(matcher.isObjective("SINGLE_CHOICE"));
        assertTrue(matcher.isObjective("MULTIPLE_CHOICE"));
        assertFalse(matcher.isObjective("PROGRAM"));
        assertFalse(matcher.isObjective("SQL"));
    }

    @Test void matchesSingleChoiceTextAgainstJsonString() {
        assertTrue(matcher.matches("A", "\"A\"", "SINGLE_CHOICE"));
        assertFalse(matcher.matches("B", "\"A\"", "SINGLE_CHOICE"));
    }

    @Test void multipleChoiceComparisonIgnoresOrder() {
        assertTrue(matcher.matches("[\"C\",\"A\"]", "[\"A\",\"C\"]", "MULTIPLE_CHOICE"));
        assertFalse(matcher.matches("[\"A\"]", "[\"A\",\"C\"]", "MULTIPLE_CHOICE"));
    }

    @Test void fillBlankComparisonTrimsAndIgnoresCase() {
        assertTrue(matcher.matches("  mysql  ", "\"MySQL\"", "FILL_BLANK"));
    }

    @Test void trueFalseSupportsTextAndJsonBoolean() {
        assertTrue(matcher.matches("true", "true", "TRUE_FALSE"));
        assertTrue(matcher.matches("false", "\"false\"", "TRUE_FALSE"));
        assertFalse(matcher.matches("true", "false", "TRUE_FALSE"));
    }
}