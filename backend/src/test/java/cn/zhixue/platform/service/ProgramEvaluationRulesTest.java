package cn.zhixue.platform.service;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ProgramEvaluationRulesTest {
    @Test
    void normalizesLineEndingsAndOuterWhitespaceOnly() {
        assertEquals("alpha  beta\ngamma", ProgramEvaluationRules.normalizeOutput("  alpha  beta\r\ngamma  \r\n"));
        assertEquals("", ProgramEvaluationRules.normalizeOutput(null));
    }

    @Test
    void weightedPointsAlwaysAddUpToQuestionMaximum() {
        List<Integer> allocated = ProgramEvaluationRules.allocatePoints(List.of(1, 2, 1), 10);
        assertEquals(List.of(3, 5, 2), allocated);
        assertEquals(10, allocated.stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void supportsMoreCasesThanAvailablePoints() {
        List<Integer> allocated = ProgramEvaluationRules.allocatePoints(List.of(1, 1, 1, 1), 2);
        assertEquals(2, allocated.stream().mapToInt(Integer::intValue).sum());
        assertTrue(allocated.stream().allMatch(x -> x >= 0));
    }
}
