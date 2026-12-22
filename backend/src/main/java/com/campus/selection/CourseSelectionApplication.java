package com.campus.selection;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 校园课程抢选平台 - 后端启动类。
 *
 * <p>说明：本项目采用「模块化单体」架构，所有业务模块在同一个 JVM 内以 package 隔离，
 * 不拆微服务。详见 docs/01-技术方案.md 与 docs/adr/0001-modular-monolith.md。</p>
 */
@EnableAsync
@EnableScheduling
@EnableCaching
@SpringBootApplication
public class CourseSelectionApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseSelectionApplication.class, args);
    }
}
