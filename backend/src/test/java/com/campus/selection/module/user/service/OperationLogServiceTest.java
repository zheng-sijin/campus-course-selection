package com.campus.selection.module.user.service;

import com.campus.selection.module.user.entity.SysOperationLog;
import com.campus.selection.module.user.mapper.SysOperationLogMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;

/**
 * 操作日志落库服务：委托 Mapper 插入 + REQUIRES_NEW 独立事务（反射校验注解，不启动 Spring）。
 */
@ExtendWith(MockitoExtension.class)
class OperationLogServiceTest {

    @Mock
    private SysOperationLogMapper operationLogMapper;

    @Test
    void saveShouldInsertOperationLog() {
        OperationLogService service = new OperationLogService(operationLogMapper);
        SysOperationLog entity = new SysOperationLog();
        entity.setAction("创建用户");
        entity.setResource("user");
        entity.setSuccess(1);

        service.save(entity);

        verify(operationLogMapper).insert(entity);
    }

    @Test
    void saveShouldUseRequiresNewTransaction() throws Exception {
        Method save = OperationLogService.class.getMethod("save", SysOperationLog.class);

        Transactional transactional = save.getAnnotation(Transactional.class);

        assertNotNull(transactional, "save 必须标注 @Transactional");
        assertEquals(Propagation.REQUIRES_NEW, transactional.propagation());
        assertEquals(Exception.class, transactional.rollbackFor()[0]);
    }
}
