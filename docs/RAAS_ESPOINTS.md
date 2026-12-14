# RAAS / AAS — ESPoints 权威约定

ESPoints 拥有占点与战术地图权威，模式仅 **AAS** / **RAAS**。

## 目录

```text
EsWorld/<map>/
  EsConfig/game.json          # game.objectiveMode = AAS|RAAS
  EsConfig/TacticalMap.json
  EsConfig/spawn_points.json  # 主基地出生（不在争夺点集合内）
  Points/*.json               # 据点预设池（权威）
```

每个 Points 文件可在 `modes` 中声明 AAS、RAAS 或两者。Espetro 对同图的不同模式分别计票，ESPoints 按胜出模式过滤并用本局种子随机抽一份，RAAS 路线由派生种子抽取。无匹配时回退 `EsConfig/CapturePoints.json`。

## RAAS 规则（对向推线）

1. 本局全部争夺点 **中立开局**，按 lane/stages 生成；`batch` = 阶段号；缩减结果带 `raasFrontline: true`（不再使用旧的「对称全 batch1 / 全占即胜」）。
2. 阵营A（ATTACK）前线从阶段 1 向最大阶段推进；阵营B（DEFEND）从最大阶段向 1 推进。
3. 各队开局探明己方起始阶段。占齐当前阶段后探明下一阶段。已探明点在本局持续显示实时归属和状态，包括失守和前线回退后。
4. 双方前线相遇或交叉时，各队仍独立探明。RAAS 据点语音来自本阵营已可见据点的状态变化；首次收到据点状态时静音。
5. 据点预设顶层的 `neutralCaptureReinforcement` 和 `enemyCaptureReinforcement` 分别设置首次占白点、夺敌点的票数。未设置时分别取 AAS 进攻奖励的一半（向下取整）和全额。原持有方重新升旗发 0 票。双方的开局票数和载具首次部署延迟均采用攻方标准。
6. 一方占齐 **全部争夺点** → 对方每秒 `-ticketBleedPerSecond`（默认 1），全占中断或换方清零本秒计数；兵力归零走既有胜负。
7. 失守可导致前线回退到最早未占齐阶段。

阶段内多点（如 `["b","c"]`）全部进入该阶段前线，须 **全部占齐** 才能推进。

## AAS

仍为批次推进 + 守方初始占点；从 Points 池抽 `modes` 含 AAS 的预设。无前线雾。

## 耦合

Espetro 提供胜出模式、EsConfig 路径和本局 seed；ESPoints 自读 Points / TacticalMap，并回写 `setResolvedObjectiveMode` / 兵力 API。

## 战术地图

AAS 和 RAAS 共用升降旗速度。点内有资格参与占领的两方人数相减，平手暂停；净优势 1–3、4–7、8–11、12 人及以上分别按 1、2、3、4 倍推进。步兵 HUD 在进度条中每倍显示一个箭头，箭头朝向表示升旗或降旗。进入本阵营地图上已锁定的点位时，HUD 在旗面中央显示锁。RAAS 在据点实际失去归属时回退前线。

旗帜中央叠加观察方的剑盾。RAAS 在可攻敌占点标剑、敌方可攻的己占点标盾。前线白旗可占领并显示进点 HUD，已探明的非前线点显示锁。AAS 中攻方已拿下的点锁定。地图只连相邻可见阶段，地图总览和据点 HUD 使用相同的观察方数据。完整双模式示例见 Espetro 项目的 `docs/RAAS_ADAPTER.md`。
