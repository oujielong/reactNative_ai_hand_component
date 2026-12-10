# React Native Health Connect 运动数据库实施计划

## Context

当前 `/workspace` 是 Git 仓库，但仅有占位的 [README.md](file:///workspace/README.md)，没有 React Native、Android 或 npm 工程。目标是从零手动封装一个可发布到 npm、供其他 React Native 项目自动链接使用的 **Android 原生模块库**，连接 Health Connect 并读取运动数据；同时提供可运行示例和完整中文文档。这里的“组件”按原生功能库实现，不是 UI 组件。

## 推荐实现

采用 `TypeScript 公共 API → React Native NativeModules/Promise → Kotlin 协程 → Health Connect Jetpack Client`。使用 Classic Native Module 以兼容 RN 旧架构及新架构 interop，不包装第三方 Health Connect RN 库，也不引入 Expo Modules/TurboModule codegen。初版仅支持 Android，其他平台明确报不支持。

### 1. 建立可发布的库工程

- 根目录新增 `package.json`、`tsconfig.json`、构建配置和 `.gitignore`，包名暂用 `react-native-health-connect-exercise`，版本 `0.1.0`。
- 使用 `react-native-builder-bob` 产出 CommonJS、ES Module 和类型声明；声明 `react`/`react-native` peer dependencies、`files` 白名单及 npm 发布信息。
- 添加 `LICENSE`、Android library Gradle 工程和标准 `example/` React Native 应用。示例通过本地根包引用和 Metro `watchFolders` 支持源码联调。
- 依赖版本以可复现验证为准：示例锁定一个 RN 版本；Android 继承宿主的 compileSdk/AGP/Kotlin 配置，`minSdk 26`，Health Connect 依赖锁定实施时验证的稳定版，文档不宣称未测试的 RN/Android 全版本兼容。

### 2. 定义稳定的 TypeScript API 与数据模型

在 `src/types.ts`、`src/index.ts` 实现：

- `getSdkStatus()`：返回 `available`、`notInstalled`、`updateRequired`、`disabled`、`unsupported` 或 `unavailable`。
- `getGrantedPermissions()`：返回本库支持且已授权的权限类型。
- `requestPermissions(types)`：显式申请所需读取权限，返回实际授权集合，允许部分授权。
- `listSessions(query)`：按 ISO-8601 时间区间分页读取 `ExerciseSessionRecord`，支持 `pageSize` 和不透明 `pageToken`。
- `getSessionDetails(recordId, dataTypes)`：以 `metadata.id` 读取一条运动 session，再读取请求的时间重叠数据：步数、距离、总消耗卡路里、心率（含 samples）。
- `openSettings()`：打开 Health Connect 设置。

统一导出权限、分页、session、metadata、步数、距离、能量、心率等类型。时间仅接受带 `Z` 或显式偏移的 ISO-8601 字符串，并校验开始时间早于结束时间；距离统一为米、能量统一为千卡、心率为 bpm。非 Android 平台给出明确错误，不返回伪造空数据。

### 3. 手动实现 Android 原生模块

关键文件：

- `android/src/main/java/com/rnhealthconnect/HealthConnectPackage.kt`：向 RN 注册模块。
- `HealthConnectModule.kt`：Promise、协程、权限 Activity 回调及公共 native 方法。
- `HealthConnectDataType.kt`：TS 权限类型到 Health Connect 权限字符串、record class 的映射。
- `HealthConnectSerialization.kt`：record 到 RN `ReadableMap/Array` 的转换、单位和运动类型处理。
- `android/src/main/AndroidManifest.xml`：合并 EXERCISE、STEPS、DISTANCE、TOTAL_CALORIES_BURNED、HEART_RATE 的 `android.permission.health.READ_*` 权限及 Health Connect package query；不加入写入、后台或历史数据权限。
- `android/build.gradle`：Android library、React Android 和 `androidx.health.connect:connect-client` 依赖。

原生行为：

1. 每次需要 client 时重新检查 `HealthConnectClient.getSdkStatus`，只在 `SDK_AVAILABLE` 时调用 `getOrCreate`；不可用状态映射成稳定错误码。
2. session 使用 `ReadRecordsRequest(ExerciseSessionRecord::class, ...)` 查询，原样处理分页 token；详情先 `readRecord`，再对请求的数据类型分页读完该 session 起止时间内重叠的记录，不静默丢页。
3. 权限申请复用 `PermissionController.createRequestPermissionResultContract()`，通过 `createIntent + startActivityForResult` 启动，在 `BaseActivityEventListener` 中 `parseResult`；不在 `@ReactMethod` 中违规调用 `registerForActivityResult`。固定 requestCode，只保留一个 pending Promise，并处理无 Activity、重复申请、取消、异常和模块销毁。
4. 使用 `record.metadata.id` 作为详情标识，不使用 `clientRecordId`。详情中的“关联数据”文档明确为时间区间重叠查询，不是 Health Connect 的外键关系；跨区间记录不能直接当严格包含数据求和。
5. 统一错误码，如 `E_UNSUPPORTED`、`E_SDK_UNAVAILABLE`、`E_UPDATE_REQUIRED`、`E_NO_ACTIVITY`、`E_BUSY`、`E_PERMISSION`、`E_INVALID_ARGUMENT`、`E_NOT_FOUND`、`E_SETTINGS`。不持久化、联网或打印健康数据日志。

### 4. 提供可运行示例和宿主配置

- `example/App.tsx` 展示 SDK 状态、申请权限、查询两页运动记录、选择记录读取详情及打开设置，展示授权被拒绝/部分授权和错误信息。
- 在示例 Android Manifest/MainActivity 中配置 Health Connect 权限说明入口：旧版处理 `ACTION_SHOW_PERMISSIONS_RATIONALE`，Android 14+ 配置 `VIEW_PERMISSION_USAGE`/隐私政策说明；补充必要 intent/query 配置。
- 示例只读取并显示当前页面所需健康数据，不加入网络上传。

### 5. 中文 Markdown 文档

重写 [README.md](file:///workspace/README.md)，至少包含：

1. 项目能力、支持范围和架构图（`TS → RN Bridge → Kotlin → Health Connect`）。
2. **实现思路及每一步实际完成内容**：工程搭建、TS 门面、Kotlin bridge、SDK 状态、权限、分页查询、详情映射、错误处理、示例、测试与发布配置。
3. npm 安装、自动链接、宿主 Manifest/隐私政策配置、各 API 与完整调用示例、权限部分授权说明。
4. 本地开发：环境要求、安装依赖、启动 Metro、编译运行 example、真机安装/更新 Health Connect、准备运动测试数据、修改 TS/Kotlin 后如何联调。
5. 测试与发布命令：`typecheck`、测试、构建、Android assemble/lint、`npm pack --dry-run`、安装 tgz 验证和 `npm publish`；说明 npm 包名占用及发布账号需由使用者处理。
6. 限制与排错：仅 Android、无真后台任务、时间区间语义、数据只取决于用户授权及设备已有数据、未安装/待更新/撤权/无 Activity 的处理。

## 验证

1. 运行 JS/TS 格式检查、类型检查、单元测试和 Bob 构建，验证导出类型、平台保护、参数校验和权限结果处理。
2. 为纯 Kotlin 的映射、时间校验、单位/序列化边界添加可独立运行的单元测试；执行 Android library lint/assemble。
3. 构建 example Android APK，执行 TypeScript/Gradle 编译，确认自动链接和清单合并不报错。
4. 若环境具备 Android SDK/模拟器则执行可用自动化；真机专项列出并尽可能验证 API 28–33 Health Connect APK、API 34+ 系统版，覆盖未安装、更新、取消/部分授权、撤权、分页、无数据、跨时区和五类数据读取。环境无法完成的部分会明确标注，不声称通过。
5. 执行 `npm pack --dry-run`，检查包只含运行所需 `lib`、`src`、`android`、README/LICENSE 等；再用生成的 tgz 做一次消费端安装/构建验证，不实际发布、不提交或推送 Git，除非用户另行要求。
