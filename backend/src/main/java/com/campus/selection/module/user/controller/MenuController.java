package com.campus.selection.module.user.controller;

import com.campus.selection.common.Result;
import com.campus.selection.module.user.service.MenuService;
import com.campus.selection.module.user.vo.MenuTreeVO;
import com.campus.selection.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 我的菜单：独立于 AuthController（A 负责），避免并行开发冲突；路径与契约保持 GET /auth/menus。
 */
@Tag(name = "菜单")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class MenuController {

    private final MenuService menuService;

    @Operation(summary = "当前登录用户可见菜单树")
    @GetMapping("/menus")
    public Result<List<MenuTreeVO>> menus() {
        return Result.ok(menuService.getMenuTree(SecurityUtils.currentUserId()));
    }
}
