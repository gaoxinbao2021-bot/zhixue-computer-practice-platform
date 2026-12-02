package cn.zhixue.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.Iterator;

/** Compares ordered SQL result rows while treating numerically equal JSON numbers as equal. */
public final class SqlResultComparator {
    private SqlResultComparator() {}

    public static boolean equivalent(JsonNode expected, JsonNode actual) {
        if (expected == null || actual == null) return expected == actual;
        if (expected.isNumber() && actual.isNumber())
            return expected.decimalValue().compareTo(actual.decimalValue()) == 0;
        if (expected.isArray() && actual.isArray()) {
            if (expected.size() != actual.size()) return false;
            for (int i = 0; i < expected.size(); i++)
                if (!equivalent(expected.get(i), actual.get(i))) return false;
            return true;
        }
        if (expected.isObject() && actual.isObject()) {
            if (expected.size() != actual.size()) return false;
            Iterator<String> fields = expected.fieldNames();
            while (fields.hasNext()) {
                String field = fields.next();
                if (!actual.has(field) || !equivalent(expected.get(field), actual.get(field))) return false;
            }
            return true;
        }
        return expected.equals(actual);
    }
}
