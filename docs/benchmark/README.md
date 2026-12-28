# AegisAudit v2 压测证据（Python 审核服务）

> 结论边界：本报告只测 Python AI 服务单接口 `POST /api/ai/text-audit` 的本机顺序请求延迟，**不代表 Java 全链路、MySQL/Redis、并发或生产性能**。

## 环境与时间

- 日期：2026-12-28
- 本机：Windows，Python 3.11.9（详见 `results_20261228.json` 的 `environment` 字段）
- 服务启动（在 `python-ai-service/` 下）：`py -3.11 -m uvicorn app.main:app --host 127.0.0.1 --port 8001`
- 端点：`POST http://127.0.0.1:8001/api/ai/text-audit`
- 样本：`{"text":"今天天气很好，适合散步"}`（无关键词文本，走 v2 确定性低风险兜底；文本 SHA-256 见 JSON）
- 压测命令（仓库根目录）：
  ```powershell
  py -3.11 scripts/benchmark/bench_text_audit.py --requests 200 --warmup 20 --out docs/benchmark/results_20261228.json
  ```
- 原始输出：`docs/benchmark/results_20261228.json`（含 200 个逐次 `latencies_ms` 原始值）

## 实测结果（从原始 JSON 复算）

| 指标 | 值 |
|---|---:|
| 成功请求 / 总请求 | 200 / 200 |
| 非 200 状态 / 错误 | 0 / 0 |
| 预热请求 | 20 |
| min | 1.3188 ms |
| p50（nearest-rank） | 15.3934 ms |
| p95（nearest-rank） | 17.3069 ms |
| p99（nearest-rank） | 28.0048 ms |
| max | 28.9954 ms |
| mean | 14.6876 ms |
| 吞吐（顺序单连接） | 67.82 req/s |

## 复算方式

- 分位数公式：`sorted_latencies[ceil(p / 100 * n) - 1]`（0-based，nearest-rank，`n=200`）。
- 复算校验：用 `results_20261228.json` 的 `latencies_ms` 重算 min/p50/p95/p99/max/mean，与 `summary` 数值误差 < 1e-9（2026-12-28 已核对通过）。
- 若重跑：`--out` 指定新文件，不要手改 JSON 里的数字；如重跑结果不同，以新原始输出为准并在本文件更新。

## 不写什么

- 不引用无原始输出的历史数字（如 44.5ms / 43.8ms / 158.4→13.3ms / 11.9 倍）。
- 不把本结果说成全链路、并发、生产压测；不跨项目复用这组数字。
- 本机环境为 Python 3.11.9，未在 Docker 容器内复测；容器/其他机器的表现需另行留原始输出。