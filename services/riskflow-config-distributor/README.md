# riskflow-config-distributor

运行时快照分发服务，当前为 Phase 2/3 预留目录。

责任边界：接收 Release 事件、校验 RuntimeProfile、分发不可变快照、维护版本 ACK 和 fencing。
