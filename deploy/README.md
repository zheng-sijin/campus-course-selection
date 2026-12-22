# deploy 目录

这里放**部署与监控**相关的可选文件，避免和根目录的 `docker-compose.yml` 混在一起。

当前为空（骨架阶段），Step 8「可观测性」会在此新增：

- `prometheus.yml`：抓取 `http://backend:8080/api/actuator/prometheus`
- `alert-rules.yml`：失败率、P99、Stream pending、连接池使用率等告警规则
- `grafana-dashboard.json`：选课链路看板（QPS / RT / 错误率 / 选课成功失败分布 / 缓存命中 / MQ 积压）

使用方式（计划）：在 `docker-compose.yml` 增加 `monitor` profile，运行

```powershell
docker compose --profile monitor up -d prometheus grafana
```

> 未实现前，请以 `docs/05-测试与压测方案.md` 中的指标采集方式手工查看 `/api/actuator/prometheus`。
