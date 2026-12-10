# react-native-health-connect-exercise

一个手动封装、可发布到 npm 的 React Native Android 原生库，通过 **TurboModule + Codegen（新架构）** 读取 [Health Connect](https://developer.android.com/health-and-fitness/guides/health-connect) 中的运动记录及关联运动数据。

当前支持：

- 查询 Health Connect SDK 状态；
- 查询、申请运动数据读取权限；
- 按时间范围分页读取运动记录（Exercise Session）；
- 按运动记录 ID 读取该时间区间内的步数、距离、总卡路里和心率；
- 打开 Health Connect 设置页；
- TypeScript 类型、Android 自动链接、完整示例应用。

> 本项目只读取数据，不写入或修改健康数据；不支持 iOS，也不是旧架构 Native Module 实现。

## 1. 架构与版本要求

| 项目 | 要求 / 当前实现 |
| --- | --- |
| React Native | `>= 0.76`，已在 `0.76.9` 验证 |
| 架构 | TurboModule + Codegen，必须开启新架构 |
| React | 示例使用 `18.3.1` |
| Android | `minSdkVersion 26` |
| Android 编译环境 | `compileSdkVersion 36`、JDK 17 |
| Android Gradle Plugin | `8.9.1` 或兼容的更高版本 |
| Gradle | 示例 Wrapper 为 `8.11.1` |
| Health Connect | `androidx.health.connect:connect-client:1.1.0` |
| 原生语言 | Kotlin |

Health Connect 1.1.0 要求 `compileSdk >= 36` 和 `AGP >= 8.9.1`，所以宿主应用也需要满足这两个条件。`compileSdk` 可以高于 `targetSdk`；示例的 `targetSdkVersion` 为 35。

### 为什么使用 TurboModule

React Native 0.76 默认启用新架构。本库没有使用 `ReactContextBaseJavaModule` 的旧式注册方式，而是：

1. 在 `src/NativeHealthConnectExercise.ts` 中定义 TypeScript `Spec`；
2. 通过 `TurboModuleRegistry.get<Spec>()` 获取原生模块；
3. 由 `package.json` 的 `codegenConfig` 生成 Android Java/C++ 接口；
4. Kotlin 的 `HealthConnectExerciseModule` 继承 Codegen 生成的 `NativeHealthConnectExerciseSpec`；
5. `HealthConnectExercisePackage` 继承 `BaseReactPackage`，由 React Native 自动链接注册；
6. 宿主应用设置 `newArchEnabled=true` 后，JS 调用通过新架构进入 Kotlin，再调用 Health Connect Client。

这种方案能获得 Codegen 的跨语言类型约束，也是本项目面向 React Native 0.76+ 的实现基础。它不是 Fabric UI 组件；本项目封装的是原生数据模块，因此没有自定义原生 View。

## 2. 功能与数据范围

| JS 类型名 | 权限标识 | Health Connect 数据 |
| --- | --- | --- |
| `exercise` | `android.permission.health.READ_EXERCISE` | 运动记录 |
| `steps` | `android.permission.health.READ_STEPS` | 步数 |
| `distance` | `android.permission.health.READ_DISTANCE` | 距离，返回米 |
| `totalCalories` | `android.permission.health.READ_TOTAL_CALORIES_BURNED` | 总消耗，返回千卡 |
| `heartRate` | `android.permission.health.READ_HEART_RATE` | 心率记录及采样点 |

运动详情通过运动记录 ID 先读取 Exercise Session，再读取与它的开始、结束时间重叠的其他记录。**这些记录之间不是数据库外键关系**，也可能来自不同应用。业务侧如需只保留某个来源，可根据 `metadata.dataOrigin` 过滤。

`totalCalories` 是总消耗，不等于 Active Calories（活动消耗）。目前未实现写入、删除、后台读取、历史数据特殊权限、聚合查询或 iOS。

## 3. 本次实现思路与实际完成步骤

### 第一步：搭建可发布的库工程

- 使用 npm workspaces 将根目录库与 `example` 示例应用放在同一仓库；
- 配置 `react-native-builder-bob` 输出 ES Module 产物和 TypeScript 声明；
- 配置 `files`，发布时只包含源码、构建产物、Android 源码、README 和 LICENSE，不包含示例与构建缓存；
- 固定示例为 React Native `0.76.9`，并声明库的 `react-native >=0.76` peer dependency。

### 第二步：先定义 Codegen 契约，再实现原生代码

- 在 `NativeHealthConnectExercise.ts` 中定义所有 Promise 方法及跨桥数据类型；
- 在 `src/index.tsx` 提供带默认参数、平台检查和友好错误的公共 API；
- 将模块名固定为 `HealthConnectExercise`，Java 包名固定为 `com.healthconnectexercise`；
- 实际运行 Codegen，并让 Android 构建再次从 TS 规格生成代码，避免维护手写接口副本。

### 第三步：实现 Health Connect 原生能力

- 用 `HealthConnectDataType.kt` 集中管理 JS 类型名、Record 类型和读取权限的映射；
- 用 `HealthConnectClient.getSdkStatus()` 检查可用性；
- 用 `PermissionController.createRequestPermissionResultContract()` 和 `startActivityForResult()` 发起权限请求，并解析用户实际授权结果；
- 用协程在 IO 调度器读取数据，避免阻塞 UI 主线程；
- 列表查询把 Health Connect 的 `pageToken` 返回给 JS；详情查询自动读完每种数据的全部分页；
- 校验时间格式、时间顺序、页大小和空记录 ID，并将原生异常转换为稳定的 JS 错误码；
- 模块销毁时取消协程、移除 Activity 监听器并结束未完成的权限请求。

### 第四步：配置 Android 权限与自动链接

- 库的 Manifest 声明五类健康数据权限和 Health Connect 包可见性，构建宿主 APK 时自动合并；
- 示例 Manifest 添加权限用途说明入口和 `VIEW_PERMISSION_USAGE` activity alias；
- 示例开启 `newArchEnabled=true`，使用自动链接，无需在 `MainApplication` 手动添加 Package；
- 根据 Health Connect 1.1.0 的 AAR 元数据要求，将编译配置升级为 SDK 36、AGP 8.9.1 和 Gradle 8.11.1。

### 第五步：实现可操作的示例应用

`example/src/App.tsx` 已包含：

- SDK 状态展示和 Health Connect 设置入口；
- 全部读取权限申请、授权状态刷新；
- 最近 7 天运动记录查询及下一页加载；
- 点击运动记录读取详情；
- 步数、距离、总卡路里和心率采样数量展示；
- 权限用途说明及错误状态展示。

### 第六步：执行构建验证

当前环境已实际完成：

- TypeScript 类型检查；
- ESLint 与 Prettier 检查；
- Bob 模块和 TypeScript 声明构建；
- Android Codegen；
- 库模块 Kotlin 编译与 Android `lintDebug`；
- 示例 `:app:assembleDebug` 完整 APK 编译，包括自动链接、Manifest 合并、Java/Kotlin 和 C++ 构建；
- 示例 Metro Android JavaScript Bundle 打包；
- `npm pack --dry-run`，确认发布内容不包含示例和构建缓存。

由于当前环境没有连接 Android 真机或模拟器，**尚未执行设备上的权限弹窗和真实健康数据读取测试**。编译成功不能替代真机验收。

## 4. 在现有 React Native 应用中使用

### 4.1 安装

```bash
npm install react-native-health-connect-exercise
```

也可以使用 Yarn：

```bash
yarn add react-native-health-connect-exercise
```

安装后必须重新编译 Android 应用，仅刷新 Metro 不会注册新的原生模块。

### 4.2 检查宿主 Android 配置

宿主应用的 `android/gradle.properties` 必须开启新架构：

```properties
newArchEnabled=true
```

宿主的 `android/build.gradle` 至少需要满足：

```gradle
buildscript {
    ext {
        minSdkVersion = 26
        compileSdkVersion = 36
    }
    dependencies {
        classpath("com.android.tools.build:gradle:8.9.1")
    }
}
```

AGP 需要与宿主 Gradle、JDK 和 Android Studio 版本匹配。示例使用 JDK 17、Gradle 8.11.1。

本库支持 React Native 自动链接，不要重复手动执行 `packages.add(HealthConnectExercisePackage())`。可运行以下命令检查自动链接结果：

```bash
npx react-native config
```

### 4.3 配置权限用途入口

库会自动合并五种 `android.permission.health.READ_*` 权限。宿主还应在 `android/app/src/main/AndroidManifest.xml` 的现有启动 Activity 中添加 Health Connect 权限用途说明 intent filter，并添加以下 activity alias：

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application ...>
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <!-- 保留已有的 MAIN / LAUNCHER intent-filter -->
            <intent-filter>
                <action android:name="androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" />
            </intent-filter>
        </activity>

        <activity-alias
            android:name="ViewPermissionUsageActivity"
            android:exported="true"
            android:targetActivity=".MainActivity"
            android:permission="android.permission.START_VIEW_PERMISSION_USAGE">
            <intent-filter>
                <action android:name="android.intent.action.VIEW_PERMISSION_USAGE" />
                <category android:name="android.intent.category.HEALTH_PERMISSIONS" />
            </intent-filter>
        </activity-alias>
    </application>
</manifest>
```

把 `.MainActivity` 换成应用实际启动 Activity。应用页面应能清楚说明为何需要这些健康数据权限，可参考示例底部的“权限用途说明”。发布到应用商店前，还需按对应商店政策完成健康数据权限申报。

### 4.4 完整调用示例

```tsx
import {
  getGrantedPermissions,
  getSdkStatus,
  getSessionDetails,
  listSessions,
  requestPermissions,
  type HealthPermission,
} from 'react-native-health-connect-exercise';

const permissions: ReadonlyArray<HealthPermission> = [
  'exercise',
  'steps',
  'distance',
  'totalCalories',
  'heartRate',
];

export async function readRecentExercises() {
  const status = await getSdkStatus();
  if (status !== 'available') {
    throw new Error(`Health Connect 当前不可用：${status}`);
  }

  // 建议由按钮点击等用户操作触发，而不是在页面加载时自动弹出。
  const granted = await requestPermissions(permissions);
  if (!granted.includes('exercise')) {
    return [];
  }

  const endTime = new Date();
  const startTime = new Date(endTime.getTime() - 7 * 24 * 60 * 60 * 1000);
  const page = await listSessions({
    startTime: startTime.toISOString(),
    endTime: endTime.toISOString(),
    pageSize: 20,
    ascending: false,
  });

  const firstSession = page.sessions[0];
  if (firstSession) {
    const details = await getSessionDetails(firstSession.metadata.id, [
      'steps',
      'distance',
      'heartRate',
    ]);
    console.log(details.steps, details.distance, details.heartRate);
  }

  console.log('当前已授权类型', await getGrantedPermissions());
  return page.sessions;
}
```

用户可能只授予部分权限，所以必须检查 `requestPermissions()` 的返回值，不能假设传入的所有权限都已获批。权限弹窗需要前台 Activity，推荐在按钮点击回调里调用。

## 5. API

### `getSdkStatus(): Promise<SdkStatus>`

返回：

- `available`：可以创建客户端并请求数据；
- `updateRequired`：未安装或需要更新 Health Connect；
- `unavailable`：当前设备或 Android 版本不支持。

Health Connect 1.1.0 只映射这三种状态，没有额外的 `notInstalled` 或 `disabled` 状态。

### `requestPermissions(types): Promise<HealthPermission[]>`

申请 `exercise`、`steps`、`distance`、`totalCalories`、`heartRate` 中的读取权限，返回用户实际授予的类型。至少传一项；同一时间只允许一个权限请求。

### `getGrantedPermissions(): Promise<HealthPermission[]>`

返回本模块支持且当前已授权的读取类型。Health Connect 被系统撤销授权后，可再次调用此方法刷新。

### `listSessions(options): Promise<ExerciseSessionPage>`

```ts
type ListSessionsOptions = {
  startTime: string;
  endTime: string;
  pageSize?: number;       // 默认 50，整数，范围 1～1000
  ascending?: boolean;     // 默认 false，即倒序
  pageToken?: string | null;
};
```

`startTime` 和 `endTime` 必须是带 `Z` 或明确 UTC offset 的 ISO-8601 时间，例如：

```text
2026-12-10T08:00:00.000Z
2026-12-10T16:00:00+08:00
```

不要传不带时区的 `2026-12-10 16:00:00`。返回结构为：

```ts
{
  sessions: ExerciseSession[];
  nextPageToken: string | null;
}
```

请求下一页时保持其他查询条件不变，只传入上次的 `nextPageToken`；为 `null` 表示没有下一页。

### `getSessionDetails(recordId, dataTypes?): Promise<ExerciseSessionDetails>`

`recordId` 使用 `session.metadata.id`。`dataTypes` 可包含 `steps`、`distance`、`totalCalories`、`heartRate`，默认读取全部四类。

返回：

```ts
{
  session: ExerciseSession;
  steps: StepsRecord[];
  distance: DistanceRecord[];
  totalCaloriesBurned: TotalCaloriesBurnedRecord[];
  heartRate: HeartRateRecord[];
}
```

调用方仍需持有 Exercise Session 及所选数据类型的读取权限。详情读取会自动处理分页。

### `openSettings(): Promise<void>`

打开 Health Connect 设置页，需要前台 Activity。未安装或系统没有对应设置入口时可能抛出 `E_SETTINGS`。

### 常用字段

所有记录都有 `startTime`、`endTime`、对应时区 offset（若存在）和 `metadata`。运动记录另外包含：

- `exerciseType`：Health Connect 原始整数类型；
- `exerciseTypeName`：便于展示的字符串名称；
- `title`、`notes`：可能为 `null`；
- `metadata.id`：读取详情所需 ID；
- `metadata.dataOrigin`：写入该记录的应用包名；
- `metadata.lastModifiedTime`、`clientRecordId`、`clientRecordVersion`、`recordingMethod`。

距离字段为 `meters`，总卡路里字段为 `kilocalories`，心率采样点包含 `time` 和 `beatsPerMinute`。

## 6. 本地搭建并继续开发

### 6.1 准备环境

- Node.js 22（仓库提供 `.nvmrc`，Node >= 18 也可按依赖兼容情况使用）；
- npm 10+；
- JDK 17，不要用不兼容的旧 JDK 或尚未受支持的更新版本；
- 支持 AGP 8.9.1 的 Android Studio；
- Android SDK Platform 36、Build Tools 35.0.0；
- NDK 26.1.10909125 和 CMake 3.22.1（首次 Gradle 构建通常会自动安装）；
- 一台支持 Health Connect 的 Android 真机，用于最终功能验证。

### 6.2 克隆和安装

```bash
git clone https://github.com/oujielong/reactNative_ai_hand_component.git
cd reactNative_ai_hand_component
nvm use
npm install
```

确认 `JAVA_HOME` 指向 JDK 17，`ANDROID_HOME` 指向本机 Android SDK。也可以直接打开 `example/android`，让 Android Studio 使用内嵌 JDK 17 并生成 `example/android/local.properties`：

```properties
sdk.dir=/你的/Android/Sdk 路径
```

`local.properties` 是机器相关配置，不应提交到 Git。

### 6.3 常用命令

在仓库根目录执行：

```bash
# 从 TS Spec 生成 Android Codegen 文件
npm run codegen

# 类型检查
npm run typecheck

# ESLint / Prettier 检查
npm run lint

# 构建 lib/module 与 lib/typescript
npm run build

# 启动示例 Metro
npm run example -- start

# 另开终端，编译并安装示例到已连接设备
npm run example -- android

# 只构建示例 APK，使用 arm64-v8a 减少本地构建量
npm run example -- build:android
```

也可以直接进入 Android 目录：

```bash
cd example/android
./gradlew :app:assembleDebug
```

调试 APK 输出到 `example/android/app/build/outputs/apk/debug/app-debug.apk`。

### 6.4 修改代码后的构建顺序

- 修改 `src/NativeHealthConnectExercise.ts`：重新运行 `npm run codegen`，再重新编译 Android；公共类型发生变化时还要同步 `src/index.tsx`；
- 只修改 `src/index.tsx`：重新运行类型检查和 Bob 构建，示例通过源码条件加载根目录 TS；
- 修改 Kotlin 或 Android Manifest：重新运行 Android 构建；
- 修改 `example/src/App.tsx`：Metro 通常可直接 Fast Refresh；
- 修改 `package.json` 的依赖、Codegen 或自动链接配置：重新安装依赖并重新编译。

建议提交前执行：

```bash
npm run codegen
npm run typecheck
npm run lint
npm run build
cd example/android && ./gradlew :app:assembleDebug :react-native-health-connect-exercise:lintDebug
```

不要把 `android/generated`、各模块 `build`、`.gradle`、`.cxx` 或 `local.properties` 提交为手写源码。

## 7. 真机验收清单

1. 在设备上安装或启用 Health Connect；Android 14 及以上通常已集成在系统中，其他设备以官方支持情况和 `getSdkStatus()` 为准；
2. 用支持 Health Connect 的运动应用准备一条包含步数、距离、消耗或心率的测试运动记录；
3. 安装 example，确认 SDK 状态为 `available`；
4. 点击“申请全部读取权限”，分别验证全部允许、部分允许和拒绝；
5. 查询最近 7 天运动，确认时间、来源和运动类型正确；
6. 验证分页：缩小时间范围或使用较小 `pageSize`，加载下一页；
7. 读取运动详情，确认只返回所选数据类型且心率采样完整；
8. 在系统设置中撤销权限，再次读取，确认返回权限错误而不是静默返回伪造数据；
9. 验证未安装/需要更新、无前台 Activity、不支持的时间格式和连续点击权限按钮等异常路径；
10. 如面向正式发布，在 Release 包上重复测试，并完成隐私政策和商店权限申报。

## 8. 本地试装与发布 npm

### 先在其他应用中试装

```bash
npm run typecheck
npm run lint
npm pack
```

命令会生成 `react-native-health-connect-exercise-<version>.tgz`。在另一个 React Native 应用中安装这个压缩包：

```bash
npm install /绝对路径/react-native-health-connect-exercise-<version>.tgz
```

然后按第 4 节配置宿主并重新构建 Android。

### 发布前检查

```bash
npm run codegen
npm run typecheck
npm run lint
npm run build
npm pack --dry-run
```

检查 dry-run 文件列表应包含 `src`、`lib`、`android/src/main`、README 和 LICENSE，不应包含 `example`、`node_modules`、APK、`.gradle`、`.cxx` 或构建产物缓存。

更新 `package.json` 的 `version`，确认 npm 包名和仓库信息后，由维护者登录自己的 npm 账号并发布：

```bash
npm login
npm publish
```

`publishConfig` 已指定公共包和官方 npm registry。不要提交 npm token，也不要把示例应用一起发布。

## 9. 错误码与排查

| 错误码 | 含义 / 处理方式 |
| --- | --- |
| `E_UNSUPPORTED_PLATFORM` | 在非 Android 平台调用；本库仅支持 Android |
| `E_MODULE_NOT_LINKED` | 原生模块未链接或未启用新架构；检查配置并重新编译 APK |
| `E_UPDATE_REQUIRED` | 安装或更新 Health Connect 后重试 |
| `E_SDK_UNAVAILABLE` | 当前设备或 Android 版本不支持 Health Connect |
| `E_NO_ACTIVITY` | 没有前台 Activity；从可见页面的用户操作触发 |
| `E_BUSY` | 已有权限请求正在进行，避免连续点击 |
| `E_PERMISSION` | 缺少所需读取权限；检查实际授权结果 |
| `E_INVALID_ARGUMENT` | 类型名、时间格式、时间范围、页大小或记录 ID 不合法 |
| `E_READ` | Health Connect I/O 或跨进程读取失败 |
| `E_SETTINGS` | 系统无法打开 Health Connect 设置页 |
| `E_CANCELLED` | 原生模块销毁，未完成权限请求已取消 |
| `E_INTERNAL` | 其他原生异常，保留原始 message 继续定位 |

常见问题：

- **安装后显示 `E_MODULE_NOT_LINKED`**：确认 `newArchEnabled=true`、自动链接能发现本库，并执行全新 Android 构建；
- **`checkDebugAarMetadata` 报错**：确认 `compileSdk >= 36`、AGP >= 8.9.1，并使用 JDK 17；
- **查不到记录但不报错**：先检查查询时区和时间范围，再确认 Health Connect 中确实有数据；无权限和无数据是不同情况；
- **只得到部分权限**：这是合法结果，逐项检查返回数组；
- **详情包含其他应用的记录**：按时间区间读取是预期行为，使用 `metadata.dataOrigin` 过滤来源；
- **真机正常、旧设备不可用**：以 `getSdkStatus()` 为准，不要仅按 Android 版本推断。

## 10. 目录结构

```text
.
├── src/
│   ├── NativeHealthConnectExercise.ts  # TurboModule Codegen Spec 与跨桥类型
│   └── index.tsx                       # 对使用者暴露的 TypeScript API
├── android/
│   ├── build.gradle                    # Android 库及 Health Connect 依赖
│   └── src/main/
│       ├── AndroidManifest.xml         # 自动合并的健康权限
│       └── java/com/healthconnectexercise/
│           ├── HealthConnectDataType.kt
│           ├── HealthConnectExerciseModule.kt
│           ├── HealthConnectExercisePackage.kt
│           └── HealthConnectSerialization.kt
├── example/                            # RN 0.76.9 新架构示例应用
├── package.json                        # npm、Bob、Codegen、workspaces 配置
└── README.md
```

## License

MIT
