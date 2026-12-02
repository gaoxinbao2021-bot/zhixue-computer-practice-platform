package cn.zhixue.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SqlResultComparisonTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void sqlResultComparisonIgnoresNumericScaleButPreservesRowAndColumnOrder() throws Exception {
        var expected = mapper.readTree("[[1, 1.0, \"A\"], [2, 2.00, null]]");
        var actual = mapper.readTree("[[1, 1.00, \"A\"], [2, 2, null]]");
        assertTrue(SqlResultComparator.equivalent(expected, actual));
        assertFalse(SqlResultComparator.equivalent(expected,
                mapper.readTree("[[2, 2, null], [1, 1.00, \"A\"]]")));
        assertFalse(SqlResultComparator.equivalent(expected,
                mapper.readTree("[[1, 1.00, \"B\"], [2, 2, null]]")));
    }

    @Test
    void teacherExpectedResultMustBeAnArrayOfRows() throws Exception {
        var expected = mapper.readTree("[[1,\"张三\"],[2,\"李四\"]]");
        assertTrue(expected.isArray());
        assertTrue(expected.get(0).isArray());
        assertFalse(mapper.readTree("{\"row\":1}").isArray());
    }
}
