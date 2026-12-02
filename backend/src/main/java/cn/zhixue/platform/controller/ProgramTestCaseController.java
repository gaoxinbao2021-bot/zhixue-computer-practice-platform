package cn.zhixue.platform.controller;

import cn.zhixue.platform.dto.ProgramDtos.*;
import cn.zhixue.platform.entity.ProgramTestCase;
import cn.zhixue.platform.entity.Question;
import cn.zhixue.platform.mapper.ProgramTestCaseMapper;
import cn.zhixue.platform.mapper.QuestionMapper;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
@RequestMapping("/api/questions/{questionId}/program-test-cases")
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class ProgramTestCaseController {
    private final QuestionMapper questions;
    private final ProgramTestCaseMapper testCases;

    public ProgramTestCaseController(QuestionMapper questions, ProgramTestCaseMapper testCases) {
        this.questions = questions;
        this.testCases = testCases;
    }

    @GetMapping
    public List<ProgramTestCaseView> list(@PathVariable Long questionId,
                                          @AuthenticationPrincipal UserPrincipal user) {
        requireManageAccess(questionId, user);
        return testCases.selectList(new LambdaQueryWrapper<ProgramTestCase>()
                        .eq(ProgramTestCase::getQuestionId, questionId)
                        .orderByAsc(ProgramTestCase::getSortNo))
                .stream().map(this::view).toList();
    }

    @PutMapping
    @Transactional
    public List<ProgramTestCaseView> replace(@PathVariable Long questionId,
            @Valid @RequestBody ReplaceProgramTestCasesRequest request,
            @AuthenticationPrincipal UserPrincipal user) {
        requireManageAccess(questionId, user);
        testCases.delete(new LambdaQueryWrapper<ProgramTestCase>()
                .eq(ProgramTestCase::getQuestionId, questionId));
        int sortNo = 1;
        for (ProgramTestCaseInput input : request.items()) {
            ProgramTestCase item = new ProgramTestCase();
            item.setQuestionId(questionId);
            item.setSortNo(sortNo++);
            item.setInputText(input.inputText() == null ? "" : input.inputText());
            item.setExpectedOutput(input.expectedOutput());
            item.setWeight(input.weight());
            item.setHidden(input.hidden() == null || input.hidden());
            item.setCreatedAt(LocalDateTime.now());
            testCases.insert(item);
        }
        return list(questionId, user);
    }

    private Question requireManageAccess(Long questionId, UserPrincipal user) {
        Question question = questions.selectById(questionId);
        if (question == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "题目不存在");
        if (!"PROGRAM".equals(question.getType()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只有程序设计题可以配置程序测试点");
        if (user == null || (!"ADMIN".equals(user.getRole())
                && !Objects.equals(question.getCreatedBy(), user.getId())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能配置自己创建的程序设计题");
        return question;
    }

    private ProgramTestCaseView view(ProgramTestCase item) {
        return new ProgramTestCaseView(item.getId(), item.getSortNo(), item.getInputText(),
                item.getExpectedOutput(), item.getWeight(), item.getHidden());
    }
}
