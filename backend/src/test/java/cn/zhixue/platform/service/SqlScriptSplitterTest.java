package cn.zhixue.platform.service;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SqlScriptSplitterTest {
    @Test
    void splitsSimpleStatementsAndKeepsSemicolonsInsideStrings() {
        assertEquals(List.of("SELECT ';' AS marker", "SELECT 2"),
                SqlScriptSplitter.split("SELECT ';' AS marker; SELECT 2;", 10));
    }

    @Test
    void supportsDelimiterForStoredProceduresAndTriggers() {
        String script = """
                DELIMITER $$
                CREATE PROCEDURE p_demo()
                BEGIN
                  INSERT INTO t_demo VALUES (1);
                  UPDATE t_demo SET id = 2;
                END$$
                DELIMITER ;
                CALL p_demo();
                """;
        List<String> parts = SqlScriptSplitter.split(script, 10);
        assertEquals(2, parts.size());
        assertTrue(parts.get(0).contains("INSERT INTO t_demo"));
        assertTrue(parts.get(0).contains("UPDATE t_demo"));
        assertEquals("CALL p_demo()", parts.get(1));
    }

    @Test
    void ignoresCommentsAndEnforcesStatementLimit() {
        assertEquals(List.of("SELECT 1", "SELECT 2"),
                SqlScriptSplitter.split("-- hello\nSELECT 1; # next\nSELECT 2;", 2));
        assertThrows(IllegalArgumentException.class,
                () -> SqlScriptSplitter.split("SELECT 1; SELECT 2;", 1));
    }
}
