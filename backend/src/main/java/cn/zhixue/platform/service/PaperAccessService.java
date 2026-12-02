package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.ExamPaper;
import cn.zhixue.platform.mapper.ExamPaperMapper;
import cn.zhixue.platform.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.Objects;

/** Restricts exam-paper detail and publication to its creator or an administrator. */
@Service
public class PaperAccessService {
    private final ExamPaperMapper papers;

    public PaperAccessService(ExamPaperMapper papers) {
        this.papers = papers;
    }

    public ExamPaper requireManageAccess(Long paperId, UserPrincipal actor) {
        ExamPaper paper = papers.selectById(paperId);
        if (paper == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "试卷不存在");
        }
        if (actor == null || (!"ADMIN".equals(actor.getRole())
                && !Objects.equals(paper.getCreatedBy(), actor.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能管理自己创建的试卷");
        }
        return paper;
    }
}
