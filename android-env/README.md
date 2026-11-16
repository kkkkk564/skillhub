# android-env — 免 Android Studio 的安卓构建环境（全部在 D 盘）

一套纯命令行可用的 Android 构建 / 装机环境。不依赖 Android Studio，
也不用 Gradle 图形界面，`build.cmd` + `install.cmd` 两条命令走完
「写代码 → 出 APK → 装进手机」。

## 一、目录结构

```
android-env\
├─ dist\gradle-8.14.3-bin.zip       Gradle 发行包原件（131 MB，已校验 SHA256）
├─ gradle-8.14.3\                  解压后的 Gradle 8.14.3
├─ gradle-home\                    GRADLE_USER_HOME：AGP / Kotlin / AndroidX 依赖缓存（约 750 MB）
├─ user-home\                      ANDROID_USER_HOME：debug.keystore 等（不再写 C:\Users\...\.android）
├─ logs\                           构建日志
├─ project\hello\                  Hello 工程（模板 + 冒烟验证用）
├─ build.cmd                       构建
└─ install.cmd                     装到手机并启动
```

## 二、这套环境用的版本

| 组件 | 版本 | 说明 |
|---|---|---|
| Gradle | 8.14.3 | 8.x 最后一版，支持 JDK 17 |
| AGP | 8.13.2 | 8.x 最后的稳定版，不引入 AGP 9 的破坏性改动 |
| Kotlin | 2.2.21 | 稳定版 |
| JDK | 17.0.12 | `D:\an2\Installation Package\JDK`，AGP 8.x 要求 17 |
| compileSdk / targetSdk | 34 | 本机 `D:\Androidsdk\platforms` 只有 33 / 34 / 36.1，没有 36 |
| minSdk | 24 | Android 7.0 起，覆盖面够 |
| build-tools | 34.0.0 | 已装 |
| Android SDK | `D:\Androidsdk` | 原有，未改动 |

依赖：`androidx.core:core-ktx:1.13.1`、`appcompat:1.7.0`、`activity-ktx:1.9.3`、
`constraintlayout:2.2.1`、`recyclerview:1.3.2`、`material:1.12.0`。
这些都要求 compileSdk 34，别再往上换大版本（1.17+ 的 core-ktx 要 35/36）。

## 三、中文路径的坑（已经绕过，别删这三行）

这套环境最初建在中文路径（`工作区一`）下验证：AGP 默认直接拒绝构建，Kotlin
还会把路径转义成 `u5DE5u4F5Cu533Au4E00` 导致源码「找不到」。
现在已整体搬到 `D:\an\dsh-data\skill-project`（纯 ASCII，不会触发），但三行仍然保留——
零成本，将来目录改成中文名或挪到中文路径下就不用重新踩坑。
`project\hello\gradle.properties` 里这三项是必需的，新建工程也要照抄：

```properties
android.overridePathCheck=true                                   # 放行非 ASCII 路径
org.gradle.jvmargs=-Xmx3072m -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8
kotlin.compiler.execution.strategy=in-process                     # Kotlin 不再走独立 daemon，避开转义 bug
```

实测：加上之后 `assembleDebug` 全流程（aapt2 / kotlinc / D8 / 打包 / 签名）通过。

## 四、环境变量（脚本里已自动设好）

```
GRADLE_USER_HOME = <本目录>\gradle-home        # 依赖缓存，必须在 D 盘
ANDROID_USER_HOME = <本目录>\user-home         # debug.keystore 落在这里
ANDROID_HOME      = D:\Androidsdk
JAVA_HOME         = D:\an2\Installation Package\JDK
```

`local.properties` 里 `sdk.dir=D:/Androidsdk`。整条链路实测**零字节写入 C 盘**。

## 五、怎么用

```bat
:: 构建（默认 assembleDebug，默认工程 hello）
D:\an\dsh-data\skill-project\android-env\build.cmd

:: 指定任务 / 指定工程
build.cmd assembleRelease
build.cmd assembleDebug myapp
```

产物：`project\<工程>\app\build\outputs\apk\debug\app-debug.apk`

```bat
:: 装到手机并启动（默认 hello 工程）
D:\an\dsh-data\skill-project\android-env\install.cmd

:: 指定 apk 与组件
install.cmd "D:\path\app-debug.apk" com.example.app/.MainActivity
```

## 六、手机这一侧要先做的

1. 设置 → 关于手机 → 连点「版本号」7 次，打开开发者选项。
2. 开发者选项 → 打开「USB 调试」。
3. 部分国产 ROM 还要打开「USB 安装」（小米：开发者选项 → USB 安装；需要在登录小米账号 + 插卡）。
4. 数据线插电脑，手机上弹出「允许 USB 调试吗？」→ 勾选「一律允许」→ 允许。
5. 电脑端确认：`D:\Androidsdk\platform-tools\adb.exe devices` 出现一行 `xxxx device`。
   - 显示 `unauthorized` = 手机上还没点允许；
   - 什么都不显示 = 线是纯充电线 / 驱动没装 / 换个 USB 口再试。

## 七、没下载的东西（按需再加）

- **Jetpack Compose**：会额外拉几百 MB，且要单独对齐 Kotlin 编译器插件版本。需要时说一声再下。
- **模拟器 AVD**：本机 system-image 有 android-36 x86_64，但没建 AVD；走真机不需要。
- **NDK / CMake**：纯 Kotlin/Java 不需要。

## 八、验证记录

- `gradle-8.14.3-bin.zip` SHA256 = `bd71102213493060956ec229d946beee57158dbd89d0e62b91bca0fa2c5f3531`（与官方发布一致），zip 完整性测试通过。
- `app-debug.apk` 5.67 MB，`aapt2 dump badging` 正常：package `com.example.hello`，
  minSdk 24，targetSdk 34，launchable activity `com.example.hello.MainActivity`。
- `apksigner verify` 通过，签名证书 `CN=Android Debug`，keystore 位于 `user-home\debug.keystore`（D 盘）。
