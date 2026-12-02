package cn.zhixue.platform.service;

import java.util.ArrayList;
import java.util.List;

public final class ProgramEvaluationRules {
    private ProgramEvaluationRules() {}

    /** Normalize platform line endings and ignore only leading/trailing output whitespace. */
    public static String normalizeOutput(String value) {
        if (value == null) return "";
        return value.replace("\r\n", "\n").replace('\r', '\n').strip();
    }

    /**
     * Allocate the question score to ordered test cases by integer weights.
     * Cumulative rounding guarantees that the allocated points add up exactly to maxScore.
     */
    public static List<Integer> allocatePoints(List<Integer> weights, int maxScore) {
        if (weights == null || weights.isEmpty()) return List.of();
        if (maxScore < 0) throw new IllegalArgumentException("maxScore must not be negative");
        long totalWeight = 0;
        for (Integer weight : weights) {
            if (weight == null || weight <= 0) throw new IllegalArgumentException("test case weights must be positive");
            totalWeight += weight;
        }
        List<Integer> points = new ArrayList<>(weights.size());
        long cumulative = 0;
        int allocated = 0;
        for (Integer weight : weights) {
            cumulative += weight;
            int next = (int) Math.round((double) cumulative * maxScore / totalWeight);
            points.add(next - allocated);
            allocated = next;
        }
        return List.copyOf(points);
    }
}
