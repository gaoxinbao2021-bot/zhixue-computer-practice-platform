package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("practice_task_class")
public class PracticeTaskClass {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long classId;
}