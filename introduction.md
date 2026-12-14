# Create Probability Tuning

## English

Create Probability Tuning (CPT) gives Create modpack developers and datapack authors a focused way to tune the outcomes of selected Create recipes. Instead of replacing a recipe or writing a custom processing machine, you can identify a recipe by its full ID and configure how often it succeeds, how a failed attempt is handled, and how the odds change after repeated misses. Players can simply enjoy a pack that uses CPT; the JSON and probability settings are intended for the people building the pack.

CPT keeps the original Create recipe as the source of ingredients, outputs, stack counts, and output chances. Its configured success probability acts as an overall gate. When that gate succeeds, ordinary processing recipes still roll each configured output according to Create's own output chance. Sequenced Assembly keeps its mutually exclusive weighted result pool. When the gate misses, CPT uses the configured conditional failure probability to decide whether the input is consumed as a failure or returned with its miss history so it can be tried again.

### Processing paths

CPT hooks the shared Create recipe application path and adds dedicated handling for processing paths that roll their results directly. In Forge 1.20.1, the current integration covers common recipe application, basin processing, Sequenced Assembly, player-applied recipes such as right-click block applications, and dedicated result rolls for the Crushing Wheels, Millstone, and Mechanical Saw. Support depends on a machine using one of these hooked paths; CPT does not claim compatibility with every Create or addon machine. The Mechanical Crafter is not supported in version 1.0.0.

Miss history is stored in item NBT and kept separately for each recipe ID. For basin recipes, including basin steps within Sequenced Assembly, CPT scans item ingredients from left to right and selects the first ingredient that requires exactly one item as the NBT carrier. If no item ingredient requires exactly one item, the recipe is not supported by CPT 1.0.0. A recipe with fluid inputs can still be tuned when it also has a supported item carrier; fluids and gases are not NBT carriers. Recipes with fluid inputs only are not supported. For block processing in the world, CPT stores history against the placed block and restores it to the dropped block item when applicable.

### Probability settings

Each rule is keyed by a complete recipe ID, such as `create:crushing/raw_iron`. `success_probability` and `failure_probability` each contain an initial probability and a progression setting. Probabilities are written from `0` to `1`.

- Use a JSON array for discrete increments. CPT applies one increment per retained miss, then repeats the last increment after it reaches the end of the list.
- Use a string for a continuous expression. The variable `n` is the number of retained misses before the current attempt. For example, `"0.01 * n"` adds one percentage point per miss.

The JSON value type selects the progression mode, so there is no extra mode field. The success and conditional failure curves use the same miss count. A retained miss returns the input and records the next miss. A conditional failure is a separate outcome: by default it consumes the input. If `max_n` is greater than zero, the attempt at that limit still gets its success roll; if it misses, CPT forces the failure outcome. Set `max_n` to `0` for no forced limit.

For example, a success probability of `0.20` and a conditional failure probability of `0.25` produce, before Create's output rolls, 20% success, 20% consumed failure, and 60% retained miss. The failure probability is conditional on the success roll missing; it is not an additional independent chance applied to all attempts.

### Failure handling and addon API

The optional `failure_handler` field selects what happens on the conditional failure outcome. CPT includes `cpt:consume` (the default behavior) and `cpt:retain_input`. The public API lets addon mods register additional handlers that consume, retain, or replace the input and can perform contextual effects. Handlers receive the recipe ID, a copy of the input stack, the current attempt number, machine type, and available level and position. A retained failure-handler result returns the input without adding a retained-miss increment; only the retained-miss outcome advances the probability curves. If a handler is missing, returns `null`, or throws, CPT logs a diagnostic and safely uses the default consume behavior.

An addon can bind its own recipe-to-handler entries at runtime without copying its recipe list into CPT's configuration. Addons can also call the dispatch API when their own processing path handles a failure. See [`configuration.md`](configuration.md) for the JSON format, exact API signatures, and examples.

### Configuration

The active file is `config/create_probability_tuning.json` in the Minecraft instance or server directory. It is strict JSON and does not allow comments. Rules can be disabled individually with `enabled: false`; an empty `recipes` object leaves Create recipes unchanged. Start with the packaged example and replace its recipe IDs with IDs that exist in the loaded datapacks. CPT reports invalid rules and missing recipes in the log instead of treating them as valid configuration.

CPT is a Forge 1.20.1 mod and requires Create for that Minecraft version. A separate NeoForge 1.21.1 project exists in the repository; its jar is for that loader and version only. CPT adds no player-operated machine and does not require players to edit configuration.

## 中文

Create Probability Tuning（CPT，机械动力概率调校）为机械动力整合包开发者和数据包作者提供了一套专门的配方结果调校方式。开发者可以用完整配方 ID 指定目标配方，设置成功率、失败后的处理方式，以及连续未命中后概率如何变化，无需替换原配方或另写加工机器。玩家只需游玩使用 CPT 的整合包；JSON 和概率曲线主要供整合包制作者配置。

CPT 仍以 Create 原配方作为原料、产物、堆叠数量和产物概率的来源。配置的成功率会作为整体判定。普通加工配方通过整体判定后，仍由 Create 按原设置分别投掷各项产物概率；序列组装仍使用互斥的加权结果池。整体成功判定未命中时，CPT 再按条件失败率决定消耗输入并失败，或保留输入和未命中记录以供再次加工。

### 加工路径

CPT 接入了 Create 共用的配方应用路径，并为直接投掷产物的加工路径增加了专门适配。Forge 1.20.1 当前接入的路径包括：共用配方应用、工作盆加工、序列组装、玩家右键方块应用配方，以及粉碎轮、石磨和动力锯各自的直接产物判定。是否受支持取决于机器是否经过这些接入路径；CPT 不宣称兼容所有 Create 或附属 Mod 的机器。CPT 1.0.0 暂不支持动力合成器（Mechanical Crafter）。

未命中记录保存在物品 NBT 中，并按配方 ID 分开记录。对于工作盆配方（包括序列组装中使用工作盆的步骤），CPT 会从左向右检查物品原料，并选择第一个需求数量恰好为 1 的原料作为 NBT 主物品。若没有任何物品原料只需 1 个，该配方在 CPT 1.0.0 中暂不支持。配方可以同时包含流体和符合条件的物品原料，此时仍可调校概率，但流体和气体不会作为 NBT 载体；只有流体输入的配方暂不支持。世界中的方块加工会将记录绑定到已放置方块，并在适用时恢复到方块掉落物品上。

### 概率设置

每条规则都用完整配方 ID 指定，例如 `create:crushing/raw_iron`。`success_probability`（成功率）和 `failure_probability`（条件失败率）都包含初始概率与变化设置，概率值范围为 `0` 到 `1`。

- 第二项使用 JSON 数字数组时，采用**离散增量**。每次保留输入的未命中应用一个增量；数组用完后重复最后一个增量。
- 第二项使用字符串时，采用**连续表达式**。`n` 表示本次加工前记录的保留未命中次数。例如 `"0.01 * n"` 表示每次未命中增加 1 个百分点。

CPT 根据 JSON 类型自动识别变化方式，不需要额外的模式字段。成功率和条件失败率共用同一个未命中计数。保留未命中会退回输入并记录一次新的未命中；条件失败是另一种结果，默认会消耗输入。`max_n` 大于 0 时，到达该次数的那次加工仍会先判定成功；若未命中，才强制进入失败结果。设为 `0` 表示不设置强制失败上限。

例如，成功率为 `0.20`、条件失败率为 `0.25` 时，在 Create 投掷具体产物之前，整体结果为 20% 成功、20% 消耗输入的条件失败、60% 保留输入的未命中。失败率只在成功判定未命中后计算，不是对所有加工独立应用的额外概率。

### 失败处理与附属 Mod 接口

可选字段 `failure_handler` 用于指定条件失败时的处理方式。CPT 内置 `cpt:consume`（默认行为）和 `cpt:retain_input`。公开 API 允许附属 Mod 注册自己的处理器，选择消耗、保留或替换输入，也可以根据上下文执行其他效果。处理器可获取配方 ID、输入物品副本、当前尝试次数、机器类型，以及可用的世界和位置。失败处理器选择保留输入时会退回物品，但不会增加保留未命中计数；只有“保留未命中”结果会推进概率曲线。处理器未注册、返回 `null` 或抛出异常时，CPT 会记录诊断信息并安全回退为默认的消耗输入行为。

附属 Mod 可以在自己的运行时配置中绑定配方与处理器，无需把自己的配方列表复制进 CPT 配置；也可以在自己的加工逻辑判定失败后调用分发接口。JSON 格式、准确 API 签名和示例请查看 [`configuration.md`](configuration.md)。

### 配置

生效配置位于 Minecraft 实例或服务器目录的 `config/create_probability_tuning.json`。配置必须是严格 JSON，不支持注释。每条规则可以使用 `enabled: false` 单独停用；`recipes` 为空对象时不会修改 Create 配方。建议从随 Mod 提供的示例开始，并将示例配方 ID 替换为当前数据包实际加载的 ID。配置错误和未找到的配方会记录在日志中，不会被当成有效规则使用。

CPT 面向 Forge 1.20.1，并依赖相同 Minecraft 版本的 Create。仓库中另有独立的 NeoForge 1.21.1 工程，其 jar 仅用于对应加载器和版本。CPT 不新增需要玩家操作的机器，也不要求玩家自行编辑配置。
