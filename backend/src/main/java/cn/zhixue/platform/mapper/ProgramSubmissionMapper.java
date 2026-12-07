package cn.zhixue.platform.mapper;
import cn.zhixue.platform.entity.ProgramSubmission;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface ProgramSubmissionMapper extends BaseMapper<ProgramSubmission> {
 @Update("""
 UPDATE program_submission
 SET status='RUNNING', lease_owner=#{owner},
     lease_until=DATE_ADD(UTC_TIMESTAMP(), INTERVAL #{leaseSeconds} SECOND),
     evaluation_attempts=COALESCE(evaluation_attempts,0)+1,
     last_error=NULL, updated_at=UTC_TIMESTAMP()
 WHERE id=(SELECT id FROM (
   SELECT id FROM program_submission
   WHERE status IN ('QUEUED','RUNNING')
     AND (lease_until IS NULL OR lease_until<UTC_TIMESTAMP() OR lease_owner=#{owner})
   ORDER BY id ASC LIMIT 1
 ) AS next_task)
 AND (lease_until IS NULL OR lease_until<UTC_TIMESTAMP() OR lease_owner=#{owner})
 """)
 int claimNext(@Param("owner") String owner,@Param("leaseSeconds") int leaseSeconds);
 @Select("SELECT * FROM program_submission WHERE lease_owner=#{owner} AND status='RUNNING' ORDER BY id ASC LIMIT 1")
 ProgramSubmission findClaimed(@Param("owner") String owner);
 @Update("UPDATE program_submission SET lease_until=DATE_ADD(UTC_TIMESTAMP(), INTERVAL #{leaseSeconds} SECOND) WHERE id=#{id} AND lease_owner=#{owner}")
 int renewLease(@Param("id") Long id,@Param("owner") String owner,@Param("leaseSeconds") int leaseSeconds);
 @Update("""
 UPDATE program_submission
 SET status=CASE WHEN status='RUNNING' THEN 'QUEUED' ELSE status END,
     lease_owner=NULL,lease_until=NULL
 WHERE id=#{id} AND lease_owner=#{owner}
 """)
 int releaseLease(@Param("id") Long id,@Param("owner") String owner);
 @Update("UPDATE program_submission SET last_error=#{message},updated_at=UTC_TIMESTAMP() WHERE id=#{id} AND lease_owner=#{owner}")
 int recordQueueError(@Param("id") Long id,@Param("owner") String owner,@Param("message") String message);
}
