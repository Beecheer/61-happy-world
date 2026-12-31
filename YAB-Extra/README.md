# 棋盘奇遇 · YAB Extra

适用 Minecraft Java 26.4.1、Fabric Loader 0.20.1、Fabric API 0.170.0、Yet Another Bingo 3.0.0～3.0.1、Java 25。共 57 项中文任务。用 [任务表](TASKS.md) 查条件和任务 ID。

### 1.2.0 新增任务

参考 [Draftout 的任务设计](https://github.com/draftout/draftout-wiki/tree/main/content/docs/goals)，新增 12 个目标，无需安装 Draftout。

| 难度 | 新任务 |
|---|---|
| D | 营火满座、一饮而尽 |
| C | 框中有框、袋中有袋、样样都有、雪地误伤、甜蜜陷阱 |
| B | 火锅大会、临时马戏团、拼装骑士、钟乳石从天降 |
| A | 四色时装 |

## 开一局

关闭游戏或服务端后，将 `mods` 里的旧版扩展移出，再放入 `yab-extra-1.2.0+mc26.4.1.jar`。重启后，在启用 YAB 的世界生成新棋盘即可。原有的物品、进度、挑战都会保留。默认简单难度只抽 C 和 D，本次新增任务中有 7 项可抽到。想直接玩 A 档任务，可以手动指定格子或选有 A 档的难度。

多人游戏以房主或服务器为准。局域网由开世界的房主安装。独立服务器需把同一份 JAR 放入匹配版本的服务端 `mods` 并重启。只在自己的客户端安装无法给远程服务器添加任务。扩展不需要额外资源包，也不会修改原 YAB JAR。

### 默认混合池与分组

1.2.0 沿用 YAB 的原生分组算法。53 项任务按玩法分成 [17 组](groups.json)，每组在同一张随机棋盘上最多出现一项。例如 9 种死亡方式共享一份基础权重，各为 1/9。“病上加病”“冻到发抖”“水果沙拉”和“下界巡猎”各自独立。新增营火烹饪、嵌套物品、背包与穿戴、生物互动四组。两种新死因并入死亡方式组，一饮而尽并入状态效果组。组内可以跨难度。手动指定格子不受随机抽取规则约束。

分组只影响新生成的棋盘。默认混合池会同时加载任务表 `yab_extra` 和只定义分组的 `yab_extra_groups`。若用加号自行指定多个任务池，需同时包含这两张表，例如 `+items +yab_extra +yab_extra_groups -tedious -unobtainable`。仅指定 `+yab_extra` 时可在同一张棋盘放入多项相似任务，保证纯扩展玩法有足够的候选格。

要恢复混合抽取，在开局前用管理权限执行以下命令。重新抽卡会清掉手动指定的格子。

```mcfunction
/bingo options filter -tedious -unobtainable
/bingo card reroll
```

要排除新任务，在第一行末尾加上 ` -yab_extra`。要保留新任务但恢复 1.0.1 的独立抽取方式，加上 ` -yab_extra_groups`。筛选器可能会跨局保留。

### 只玩新任务

在开局前用有管理权限的账号依次执行。第二条会重新随机生成棋盘，清掉此前手动指定的格子。

```mcfunction
/bingo options filter +yab_extra -unobtainable
/bingo card reroll
```

### 直接体验四项示例

下面四条会替换第一行的前四格。建议先用混合棋盘，若目标已经出现在别的格子，直接保留已有格子即可。列名是 b、i、n、g、o，行号从 1 到 5。确认棋盘后使用 `/bingo start`。

```mcfunction
/bingo card set b1 yab_extra:effects_three
/bingo card set i1 yab_extra:compost
/bingo card set n1 yab_extra:creeper_fall
/bingo card set g1 yab_extra:lava
```

### 抽取频率对照

使用 Minecraft 26.4.1 和 YAB 3.0.0，在默认混合筛选下，每种难度取 2,000 个种子，各生成一张启用分组和一张关闭分组的棋盘。下表显示每张棋盘平均包含的新任务数。等概率参考值按各难度的格数乘以新任务在该档过滤后候选项中的占比，再把五档相加。实际抽取还会受到同组互斥和任务冲突的影响。

| 难度分布（S、A、B、C、D） | 关闭分组 | 启用分组 | 同档等概率参考 |
|---|---:|---:|---:|
| 0、0、0、9、16 | 3.08 | 1.07 | 1.11 |
| 7、8、6、4、0 | 1.94 | 0.88 | 0.89 |

上表统计全部 57 项扩展任务。调平的目标是让同档扩展任务的**平均**抽中率接近原有任务。每局不设保底或固定名额。候选表、筛选条件和版本变化都会影响结果。

## 判定细节

- **营火满座 / 火锅大会** 认成功补上最后一格的玩家。其他人可以先放前三份。满座允许重复，火锅大会要求四种不同原料，无需等烤熟。普通和灵魂营火都算。
- **一饮而尽 / 雪地误伤** 分别要求喝奶成功清除效果、雪傀儡的雪球直接命中。没有效果时喝奶、被其他玩家扔的雪球打中都不算。雪球不必造成伤害。
- **框中有框 / 袋中有袋** 展示框要求内外都是普通框，旋转已有物品无效。收纳袋允许任意颜色，外袋须在主背包或快捷栏中。
- **临时马戏团** 在拴上生物时统计当前直接牵在自己手中的生物类型。牛、羊、猪各一只即可，三种颜色的羊只算一种。
- **样样都有 / 拼装骑士 / 四色时装** 物品栏和装备每 5 游戏刻检查一次，维持约 0.25 秒即可。36 格按物品 ID 去重，改名、附魔、耐久差异不算新种类。拼装骑士可用皮、铜、铁、金各一件。四色时装按实际染色值去重。
- **钟乳石从天降 / 甜蜜陷阱** 只认致死伤害。前者要求掉落的滴水石锥砸中玩家，后者要求甜浆果丛造成最后一击。

- 每格都要求同一个人满足条件。任意队员完成后，按 YAB 当前模式为该队计分。状态、连续动作、堆肥与死亡检测在 PLAYING 阶段为非创造、非旁观的玩家运行。食物、击杀、繁殖沿用原版进度触发器和 YAB 的进度重置机制。
- **三效合一** 按每游戏刻末仍生效的不同效果种类计算。等级和重复刷新不叠加，夜视等规则赋予的效果也算。可以先吃腐肉触发饥饿，再吃金苹果得到生命恢复和伤害吸收。
- **三样入肥** 在本局亲手把小麦、胡萝卜、马铃薯、甜菜根、南瓜、西瓜片、甜浆果、发光浆果中的任意三种投进堆肥桶。允许换桶，随机未涨层也算。重复材料、满桶、漏斗、村民和队友的投入不计入本人的种数。
- **逃离苦力怕时摔死** 认原版的短摔归因和高坠助攻。短摔要求 `death.attack.fall.player` 的归因对象为苦力怕。高坠要求 `death.fell.assist` 或其物品变体，且引发坠落的战斗记录来自苦力怕。可以尝试在高处边缘用护甲扛过爆炸，被击落后摔死。只在附近有苦力怕、被直接炸死、被别的生物击落均不算。
- **试图在熔岩里游泳** 只认 `death.attack.lava`。有追击者、离开熔岩后着火烧死均不算。死亡任务不会改变死亡掉落规则，本实例默认不保留物品。
- 连续动作按 20 游戏刻折算 1 秒，动作中断、重生、重新登录后重新计时。若服务器卡顿，实际耗时会相应变长。

## 修改、验证与卸载

- [tasks.tsv](tasks.tsv) 每列依次为难度、短 ID、图标、中文标题、说明、规则。以制表符分隔。新增食物组合可用 `eat apple bread`，击杀组合可用 `kill skeleton spider`，繁殖组合可用 `breed cow pig`。每项都要求完成所列全部条件。自定义事件逻辑在 [Tasks.java](src/Tasks.java) 和 [注入点](src) 中。添加或删除任务后同步更新测试中的任务数和所需难度数量。
- [groups.json](groups.json) 的每个数组填写同一组的任务短 ID。同一个 ID 只能出现一次。未列入任何组的任务保留独立权重。
- 从 GitHub 取源码时，将仓库里的 `YAB-Extra` 目录复制到本地游戏版本目录下，命名为 `yab-extra`。在版本目录用 Python 3.10+ 运行 `python yab-extra/build.py`，输出在 `yab-extra/build`。默认使用官方启动器的 java-runtime-epsilon，可通过环境变量 `YAB_JDK` 指定 JDK 25 根目录。游戏关闭后用新构建的 JAR 替换 mods 下旧版扩展。请勿把 build 内的测试文件和依赖复制到 mods。
- `python yab-extra/test.py` 在临时目录启动本地 GameTest，加载 Fabric API、YAB 和扩展，验证抽卡、效果、堆肥、死亡及红队计分。加上 `--sample` 可复现 8,000 张混合棋盘的对照测试。日志写入 `build/test-<YAB版本>.log`。不使用现有世界。测试采用模拟玩家和构造的伤害记录，未覆盖全部任务的人工游玩或完整客户端界面。
- 卸载前恢复默认混合池并结束本局。关服或关闭游戏后移走扩展 JAR。若 YAB 已在 `config/yet-another-minecraft-bingo/tierlists/` 生成 `yab_extra.tierlist.json` 和 `yab_extra_groups.tierlist.json`，也将它们移出 tierlists 目录。下次开局重新抽卡即可。模组仅针对以上版本构建，升级前需要核对注入点。

## 扩展依据

[YAB 自定义任务](https://horrific.dev/bingo/custom-objectives/) · [难度表](https://horrific.dev/bingo/custom-tier-lists/) · [API](https://horrific.dev/bingo/api/overview/) · [Minecraft 进度定义](https://minecraft.wiki/w/Advancement_definition) · [死亡消息](https://minecraft.wiki/w/Death_messages)

JAR 内的 `data/yab_extra/advancement` 提供进度，`data/yab_extra/yet-another-minecraft-bingo/tierlists/yab_extra.tierlist.json` 把 57 项进度放入 YAB 抽取池。另有一个无展示的内部进度仅负责记录堆肥材料。使用本地 3.0.0 实测命令，官网速查表的旧版参数顺序可能不同。
