package cn.zhixue.platform.controller;

import cn.zhixue.platform.dto.SqlDtos.*;
import cn.zhixue.platform.entity.Question;
import cn.zhixue.platform.entity.SqlTestCase;
import cn.zhixue.platform.mapper.QuestionMapper;
import cn.zhixue.platform.mapper.SqlTestCaseMapper;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/questions/{questionId}/sql-test-cases")
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class SqlTestCaseController {
    private final QuestionMapper questions;
    private final SqlTestCaseMapper testCases;
    private final ObjectMapper json;

    public SqlTestCaseController(QuestionMapper questions, SqlTestCaseMapper testCases, ObjectMapper json) {
        this.questions = questions;
        this.testCases = testCases;
        this.json = json;
    }

    @GetMapping
    public List<SqlTestCaseView> list(@PathVariable Long questionId,
                                      @AuthenticationPrincipal UserPrincipal user) {
        requireManageAccess(questionId, user);
        return testCases.selectList(new LambdaQueryWrapper<SqlTestCase>()
                .eq(SqlTestCase::getQuestionId, questionId)
                .orderByAsc(SqlTestCase::getSortNo)).stream().map(this::view).toList();
    }

    @PutMapping
    @Transactional
    public List<SqlTestCaseView> replace(@PathVariable Long questionId,
            @Valid @RequestBody ReplaceSqlTestCasesRequest request,
            @AuthenticationPrincipal UserPrincipal user) {
        requireManageAccess(questionId, user);
        testCases.delete(new LambdaQueryWrapper<SqlTestCase>().eq(SqlTestCase::getQuestionId, questionId));
        int sort = 1;
        for (SqlTestCaseInput input : request.items()) {
            validate(input);
            SqlTestCase row = new SqlTestCase();
            row.setQuestionId(questionId);
            row.setSortNo(sort++);
            row.setSetupSql(input.setupSql() == null ? "" : input.setupSql());
            row.setValidationSql(input.validationSql().trim());
            row.setExpectedResultJson(input.expectedResultJson());
            row.setWeight(input.weight());
            row.setHidden(input.hidden() == null || input.hidden());
            row.setCreatedAt(LocalDateTime.now());
            testCases.insert(row);
        }
        return list(questionId, user);
    }

    private void validate(SqlTestCaseInput input) {
        try {
            JsonNode expected = json.readTree(input.expectedResultJson());
            if (expected == null || !expected.isArray())
                throw new IllegalArgumentException("期望结果必须是 JSON 二维数组");
            for (JsonNode row : expected) if (!row.isArray())
                throw new IllegalArgumentException("期望结果必须是按行排列的二维数组");
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "期望结果 JSON 格式无效：" + ex.getMessage());
        }
        if (!input.validationSql().trim().matches("(?is)^(SELECT|WITH)\\b.*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "验证 SQL 只能使用 SELECT 或 WITH 查询");
    }

    private Question requireManageAccess(Long questionId, UserPrincipal user) {
        Question question = questions.selectById(questionId);
        if (question == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "题目不存在");
        if (!"SQL".equals(question.getType()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只有 SQL 题可以配置 SQL 测试点");
        if (user == null || (!"ADMIN".equals(user.getRole())
                && !Objects.equals(question.getCreatedBy(), user.getId())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能配置自己创建的 SQL 题");
        return question;
    }

    private SqlTestCaseView view(SqlTestCase item) {
        return new SqlTestCaseView(item.getId(), item.getSortNo(), item.getSetupSql(),
                item.getValidationSql(), item.getExpectedResultJson(), item.getWeight(), item.getHidden());
    }
}
