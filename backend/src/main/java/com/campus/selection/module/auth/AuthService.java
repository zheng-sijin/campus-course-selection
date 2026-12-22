package com.campus.selection.module.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import com.campus.selection.module.user.entity.SysUser;
import com.campus.selection.module.user.mapper.SysUserMapper;
import com.campus.selection.security.JwtProperties;
import com.campus.selection.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final JwtProperties jwtProperties;

    public LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, request.getUsername()));

        // 统一提示「用户名或密码错误」，不暴露账号是否存在
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }

        List<String> roles = userMapper.selectRoleCodes(user.getId());
        String token = tokenProvider.createToken(user.getId(), user.getUsername(), roles);

        // 记录最近登录时间（异步化可作为后续优化点）
        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(update);

        return new LoginResponse(
                token,
                "Bearer",
                jwtProperties.getAccessTokenTtl().toSeconds(),
                new LoginResponse.UserInfo(user.getId(), user.getUsername(), user.getRealName(), user.getUserType()),
                roles);
    }
}
