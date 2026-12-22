package com.campus.selection.module.user.service;

import com.campus.selection.module.user.entity.SysOperationLog;
import com.campus.selection.module.user.mapper.SysOperationLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 操作日志落库：使用 REQUIRES_NEW 独立事务，保证业务事务回滚时日志仍能写入。
 *
 * <p>由 {@code OperationLogAspect} 通过 Spring 代理调用（非同类自调用），因此独立事务生效；
 * 落库异常由切面捕获并只打 WARN，不影响主流程。</p>
 */
@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final SysOperationLogMapper operationLogMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void save(SysOperationLog operationLog) {
        operationLogMapper.insert(operationLog);
    }
}
