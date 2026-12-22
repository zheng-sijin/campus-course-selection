# ADR-0003：接口文档使用 springdoc，不使用 Knife4j

- 状态：已采纳
- 日期：2026-12-22
- 相关：`backend/pom.xml`、`OpenApiConfig.java`

## 背景

初始骨架同时引入了 `knife4j-openapi3-jakarta-spring-boot-starter:4.5.0` 与 `springdoc-openapi-starter-webmvc-ui:2.8.13`。

启动后访问 `/v3/api-docs` 抛出：

```
java.lang.NoSuchMethodError:
'java.util.List org.springdoc.core.properties.SpringDocConfigProperties.getGroupConfigs()'
```

原因：Knife4j 4.5.0 依赖 `getGroupConfigs()` 返回 `List`，而 springdoc 2.7+ 已改为返回 `Set<GroupConfig>`，二进制不兼容。

## 决策

**移除 Knife4j，仅使用 springdoc + Swagger UI**：

- Swagger UI：`/api/swagger-ui/index.html`
- OpenAPI JSON：`/api/v3/api-docs`
- 安全白名单只保留 `/swagger-ui/**`、`/swagger-ui.html`、`/v3/api-docs/**`

## 理由

- Spring Boot 3.5.16 需要 springdoc 2.8.x（2.7 起才修复了 Spring Framework 6.2 的兼容问题）；
- Knife4j 4.x 最高只到 4.5.0，与 springdoc 2.8 不兼容；Knife4j 5.x 面向 Spring Boot 4；
- 为一个 UI 降级整个 Spring Boot/springdoc 版本不划算；
- Swagger UI 功能完整，足够答辩演示与联调。

## 后果

- 失去 Knife4j 的中文增强界面（接口调试、离线文档导出等）；
- 如果后续必须使用 Knife4j，需要整体降级到 Spring Boot 3.3 及配套 springdoc 2.3.x，并重新评估（不推荐）；
- 请勿再次引入 Knife4j 依赖，除非同步调整 springdoc 版本并验证 `/v3/api-docs` 不报错。
