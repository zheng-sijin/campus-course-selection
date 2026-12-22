package com.campus.selection.module.user.service;

import com.campus.selection.common.web.ClientInfo;
import com.campus.selection.module.user.entity.SysLoginLog;
import com.campus.selection.module.user.mapper.SysLoginLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 登录日志写入。
 *
 * <p>使用 REQUIRES_NEW 独立事务：登录失败抛业务异常/回滚也不会带走日志；
 * 落库异常由调用方（AuthService）catch 后只打 WARN，不影响登录响应。</p>
 */
@Service
@RequiredArgsConstructor
public class LoginLogService {

    private static final int USERNAME_MAX_LENGTH = 64;
    private static final int MESSAGE_MAX_LENGTH = 255;

    private final SysLoginLogMapper loginLogMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void record(Long userId, String username, boolean success, ClientInfo clientInfo, String message) {
        SysLoginLog loginLog = new SysLoginLog();
        loginLog.setUserId(userId);
        // 字段长度按库表上限截断，避免超长输入导致日志写入失败
        loginLog.setUsername(ClientInfo.truncate(username, USERNAME_MAX_LENGTH));
        loginLog.setSuccess(success);
        loginLog.setIp(clientInfo == null ? null : clientInfo.ip());
        loginLog.setUserAgent(clientInfo == null ? null : clientInfo.userAgent());
        loginLog.setMessage(ClientInfo.truncate(message, MESSAGE_MAX_LENGTH));
        loginLogMapper.insert(loginLog);
    }
}
