# react-native-health-connect-exercise

一个可发布到 npm 的 React Native Android 原生库，通过 **TurboModule + Codegen（新架构）** 读取 Health Connect 中的运动记录，以及运动时间区间内的步数、距离、总卡路里和心率。

> 仅支持 Android，只读健康数据，不写入或删除数据，不支持旧架构 Native Module。

## 功能

- 查询 Health Connect SDK 状态；
- 查询和申请运动数据读取权限；
- 按时间范围分页读取 Exercise Session；
- 按运动记录 ID 读取步数、距离、总卡路里和心率详情；
- 打开 Health Connect 设置；
- 提供 TypeScript 类型、Android 自动链接和完整示例应用。

## 版本与环境

| 项目 | 要求 / 当前版本 |
| --- | --- |
| React Native | `>= 0.76`，示例使用 `0.76.9` |
| 架构 | TurboModule + Codegen，必须开启新架构 |
| React | 示例使用 `18.3.1` |
| Node.js | 推荐 22，仓库提供 `.nvmrc` |
| Android | `minSdkVersion 26` |
| 编译环境 | JDK 17、`compileSdkVersion 36` |
| Android Gradle Plugin | `8.9.1` 或兼容的更高版本 |
| Gradle | Wrapper `8.11.1` |
| Health Connect | `connect-client:1.1.0` |

Health Connect 1.1.0 要求 `compileSdk >= 36`、AGP `>= 8.9.1`。示例的 `targetSdkVersion` 为 35，NDK 为 26.1.10909125。

## 实现思路

1. `src/NativeHealthConnectExercise.ts` 定义 TurboModule Spec 和跨桥类型；
2. `package.json` 的 `codegenConfig` 让 RN Codegen 生成 Java/C++ 接口；
3. Kotlin `HealthConnectExerciseModule` 继承生成的 `NativeHealthConnectExerciseSpec`；
4. `HealthConnectExercisePackage` 继承 `BaseReactPackage`，通过 RN 自动链接注册；
5. 原生层调用 Health Connect Client，通过 Promise 将结果返回 JS；
6. 宿主设置 `newArchEnabled=true`，JS 调用通过新架构进入 Kotlin。

本项目是原生数据模块，不是 Fabric UI 组件，因此没有自定义原生 View。

## 实际实现步骤

### 1. 库工程

- 使用 npm workspaces 管理根目录库和 `example`；
- 使用 Bob 生成 ES Module 与 TypeScript 声明；
- 配置 npm `files`，发布时不带示例、Codegen 输出和构建缓存；
- 声明 `react-native >=0.76` peer dependency。

### 2. TypeScript 契约

- 定义 SDK 状态、权限类型、运动记录、分页及详情类型；
- `src/index.tsx` 提供默认页大小、默认详情类型、平台检查和模块未链接错误；
- 时间参数要求带 `Z` 或明确 UTC offset 的 ISO-8601 字符串。

### 3. Kotlin 原生模块

- 集中映射 JS 类型、Health Connect Record 和读取权限；
- 使用 `PermissionController.createRequestPermissionResultContract()` 请求权限；
- 使用协程在 IO 调度器读取，避免阻塞主线程；
- 列表查询返回 `nextPageToken`，详情查询自动读完全部分页；
- 将参数、权限、IO 和 SDK 状态异常转换为稳定的 JS 错误码；
- 模块销毁时取消协程并移除 Activity 监听器。

### 4. Android 配置

- 库的 Manifest 自动合并五种健康读取权限和 Health Connect 包可见性；
- 示例 Manifest 包含权限用途说明入口和 `VIEW_PERMISSION_USAGE` alias；
- 示例开启 `newArchEnabled=true`，不需要在 `MainApplication` 手动添加 Package；
- 使用 SDK 36、AGP 8.9.1、Gradle 8.11.1 满足 Health Connect 1.1.0 要求。

### 5. 示例应用

`example/src/App.tsx` 包含 SDK 状态、设置入口、权限申请与刷新、最近 7 天运动分页、详情展示、错误状态和权限用途说明。

## 已执行验证

当前源码已实际通过：

- TypeScript 类型检查、ESLint / Prettier；
- Android Codegen、Kotlin 编译；
- Bob 模块和类型声明构建；
- 示例 Metro Android Bundle；
- 示例 arm64-v8a `:app:assembleDebug`；
- `npm pack --dry-run`，发布内容不包含 example 或构建缓存。

当前没有可连接的 Android 设备，权限弹窗与真实数据读取仍需按下方清单在本地真机验收。

## 在现有应用中安装

```bash
npm install react-native-health-connect-exercise
```

安装后必须重新编译 Android，不能只刷新 Metro。

### 宿主配置

`android/gradle.properties`：

```properties
newArchEnabled=true
```

`android/build.gradle` 至少满足：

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

本库支持自动链接，不要重复手动添加 Package。可以运行 `npx react-native config` 检查。

### 权限用途入口

库会自动合并 `android.permission.health.READ_*` 权限。宿主还需在 `android/app/src/main/AndroidManifest.xml` 的启动 Activity 中添加权限用途 intent filter，并添加 alias：

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application ...>
        <activity android:name=".MainActivity" android:exported="true">
            <!-- 保留已有 MAIN / LAUNCHER intent-filter -->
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

将 `.MainActivity` 替换为实际启动 Activity。应用页面应说明健康数据用途；发布商店前还需完成健康权限申报。

## 使用示例

```tsx
import {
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
  if ((await getSdkStatus()) !== 'available') return [];

  // 推荐由按钮点击等用户操作触发权限弹窗。
  const granted = await requestPermissions(permissions);
  if (!granted.includes('exercise')) return [];

  const endTime = new Date();
  const startTime = new Date(endTime.getTime() - 7 * 24 * 60 * 60 * 1000);
  const page = await listSessions({
    startTime: startTime.toISOString(),
    endTime: endTime.toISOString(),
    pageSize: 20,
    ascending: false,
  });

  const first = page.sessions[0];
  if (first) {
    const details = await getSessionDetails(first.metadata.id, [
      'steps',
      'distance',
      'heartRate',
    ]);
    console.log(details);
  }

  return page.sessions;
}
```

用户可能只授予部分权限，必须检查 `requestPermissions()` 的返回数组。

## API

### `getSdkStatus(): Promise<SdkStatus>`

- `available`：可以使用；
- `updateRequired`：未安装或需要更新 Health Connect；
- `unavailable`：设备或 Android 版本不支持。

Health Connect 1.1.0 只映射这三种状态，没有额外的 `notInstalled` 或 `disabled`。

### `requestPermissions(types): Promise<HealthPermission[]>`

可申请 `exercise`、`steps`、`distance`、`totalCalories`、`heartRate`，至少一项。返回实际获得授权的类型；同时只能有一个权限请求。

### `getGrantedPermissions(): Promise<HealthPermission[]>`

返回本库支持且当前已授权的读取类型。

### `listSessions(options): Promise<ExerciseSessionPage>`

```ts
type ListSessionsOptions = {
  startTime: string;
  endTime: string;
  pageSize?: number;       // 默认 50，整数，1～1000
  ascending?: boolean;     // 默认 false
  pageToken?: string | null;
};
```

时间示例：

```text
2026-12-10T08:00:00.000Z
2026-12-10T16:00:00+08:00
```

返回 `{ sessions, nextPageToken }`。加载下一页时保持其他条件不变，仅传入上次的 `nextPageToken`；`null` 表示没有下一页。

### `getSessionDetails(recordId, dataTypes?): Promise<ExerciseSessionDetails>`

`recordId` 使用 `session.metadata.id`。`dataTypes` 可包含 `steps`、`distance`、`totalCalories`、`heartRate`，默认读取全部四类。

返回 `{ session, steps, distance, totalCaloriesBurned, heartRate }`。调用方需要 Exercise Session 和所选数据类型的权限。

详情数据按与运动开始、结束时间的重叠关系读取，**不是外键关联**，可能包含其他应用的记录。可使用 `metadata.dataOrigin` 过滤来源。

### `openSettings(): Promise<void>`

打开 Health Connect 设置，需要前台 Activity。

### 常用字段

记录包含开始/结束时间、时区 offset 和 `metadata`。运动记录另有 `exerciseType`、`exerciseTypeName`、`title`、`notes`。距离单位为米（`meters`），总卡路里单位为千卡（`kilocalories`），心率采样包含 `time` 和 `beatsPerMinute`。

`totalCalories` 是总消耗，不是 Active Calories。

## 本地运行本项目

### 1. 准备

- Node.js 22、npm；
- JDK 17；
- 支持 AGP 8.9.1 的 Android Studio；
- Android SDK Platform 36、Build Tools 35.0.0；
- NDK 26.1.10909125、CMake 3.22.1，首次 Gradle 构建通常会自动安装；
- 支持 Health Connect 的 Android 真机。

确认 `JAVA_HOME` 指向 JDK 17，`ANDROID_HOME` 指向 Android SDK。也可以在 `example/android/local.properties` 写入：

```properties
sdk.dir=/你的/Android/Sdk 路径
```

该文件不提交 Git。

### 2. 安装依赖

在项目根目录：

```bash
nvm use
npm install
```

### 3. 连接手机

USB 调试最简单。无线 ADB 需要电脑与手机网络互通，在手机的“无线调试”页面完成配对：

```bash
adb pair 手机IP:配对端口
adb connect 手机IP:连接端口
adb devices -l
```

配对端口和连接端口通常不同。`adb devices` 必须显示 `device`，不能是 `unauthorized` 或空列表。

### 4. 启动

终端一：

```bash
npm run example -- start
```

终端二：

```bash
npm run example -- android
```

也可用 Android Studio 打开 `example/android` 后运行，或执行：

```bash
cd example/android
./gradlew :app:assembleDebug
```

APK 输出到 `example/android/app/build/outputs/apk/debug/app-debug.apk`。

### 5. 真机验收

1. 安装或启用 Health Connect，SDK 状态应为 `available`；
2. 用支持 Health Connect 的运动应用准备一条测试运动记录；
3. 在示例中申请权限，分别验证全部允许、部分允许和拒绝；
4. 查询最近 7 天运动，检查时间、来源和类型；
5. 加载下一页并读取详情，核对步数、距离、卡路里和心率；
6. 在系统设置撤销权限，确认再次读取返回权限错误；
7. 验证未安装 Health Connect、无数据和不合法时间等情况。

## 继续开发

常用命令：

```bash
npm run codegen       # 修改 TurboModule Spec 后生成 Android 接口
npm run typecheck
npm run lint
npm run build
npm run example -- build:android
```

- 修改 `src/NativeHealthConnectExercise.ts`：重新 Codegen 并编译 Android；
- 修改 `src/index.tsx`：运行类型检查和 Bob 构建；
- 修改 Kotlin / Manifest：重新编译 Android；
- 修改 `example/src/App.tsx`：Metro 通常可 Fast Refresh；
- 修改依赖、Codegen 或自动链接配置：重新安装依赖并编译。

不要提交 `android/generated`、各模块 `build`、`.gradle`、`.cxx`、`node_modules` 或 `local.properties`。

## 发布 npm

先在其他应用中试装：

```bash
npm run typecheck
npm run lint
npm pack
npm install /路径/react-native-health-connect-exercise-0.1.0.tgz
```

发布前：

```bash
npm run codegen
npm run typecheck
npm run lint
npm run build
npm pack --dry-run
```

确认文件列表不包含 example、node_modules、APK 和缓存。更新版本后，由维护者使用自己的账号执行：

```bash
npm login
npm publish
```

不要提交 npm token。

## 错误码

| 错误码 | 含义 |
| --- | --- |
| `E_UNSUPPORTED_PLATFORM` | 非 Android 平台 |
| `E_MODULE_NOT_LINKED` | 未自动链接、未开启新架构或未重新编译 |
| `E_UPDATE_REQUIRED` | 安装或更新 Health Connect |
| `E_SDK_UNAVAILABLE` | 当前设备不支持 |
| `E_NO_ACTIVITY` | 没有前台 Activity |
| `E_BUSY` | 已有权限请求进行中 |
| `E_PERMISSION` | 缺少读取权限 |
| `E_INVALID_ARGUMENT` | 类型、时间、页大小或 ID 不合法 |
| `E_READ` | Health Connect IO/跨进程读取失败 |
| `E_SETTINGS` | 无法打开设置页 |
| `E_CANCELLED` | 模块销毁，权限请求取消 |
| `E_INTERNAL` | 其他原生异常 |

如果查不到记录但不报错，先检查时区、时间范围、Health Connect 是否有数据，以及实际权限；无权限和无数据不是同一种情况。

## 目录

```text
src/                         # TS 公共 API 与 Codegen Spec
android/src/main/            # Manifest、Kotlin Module/Package/序列化
example/                     # RN 0.76.9 新架构示例
package.json                 # npm、Bob、Codegen、workspaces
README.md                    # 实现、使用、本地开发和发布文档
```

## License

MIT
