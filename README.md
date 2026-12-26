# 开屏轻跳 · LaunchSkip

**[下载开屏轻跳 2.1 安卓安装包（APK，约 61 KB）](https://github.com/MengLi0311/LaunchSkip/releases/download/v2.1/LaunchSkip-2.1.apk)** · [版本说明与 SHA-256 校验值](https://github.com/MengLi0311/LaunchSkip/releases/tag/v2.1)

开屏轻跳是一款离线 Android 无障碍工具。它在用户选定的应用中寻找可以点击的广告跳过按钮。它不修改其他应用，也无法隐藏没有关闭入口的信息流推广或强制播放的视频。

版本 2.1 采用原生 Java 编写，开发过程中使用了 AI 编程助手。包名为 `local.launchskip`。最低 Android API 为 26，目标 API 为 34。不同系统、应用版本和界面布局会影响识别效果。

## 开始使用

1. 下载安装上方的 APK，或[从源码构建](#构建)。打开「开屏轻跳」，先检查应用列表中的默认选择，关闭不需要的项目。
2. 在「打开无障碍设置」中找到「开屏轻跳」，阅读系统提示。无障碍服务具备读取界面和执行点击的能力，请只对自己信任的构建启用该权限。
3. 返回首页，点「测试跳过」，让测试页保持在前台，等待自动点击。
4. 需要处理应用内广告时，打开默认关闭的「应用内总开关」，按应用选择范围。点「测试应用内」后等待约 15 至 20 秒。测试会先显示模拟弹窗，再显示模拟视频广告。请勿手动点击。

可以随时在系统无障碍设置中停用服务。若某个应用出现误点，请先关闭该应用对应的开关。关闭「应用内总开关」会保留各应用的选择。

## 点击范围

| 模式 | 触发条件 | 限制 |
| --- | --- | --- |
| 开屏 | 识别到启动页面后的 8 秒内 | 检查角落里的跳过控件，结合大小、位置、文字和页面线索判断 |
| 应用内 | 已选应用的窗口或内容发生变化 | 只尝试点击明确写有“跳过广告”“关闭广告”等文字的小控件 |

应用内规则会忽略普通的 ×、“跳过片头”和“开通会员跳过广告”等按钮。部分应用只支持开屏模式。视频画面内绘制的按钮、不可读控件或很快消失的提示可能无法识别。首页计数代表系统接受了点击请求，无法证明广告已成功关闭。

2.1 将两种检查分开计时。同一窗口连续变化时，开屏检查间隔从 250 毫秒放宽至 400 毫秒，应用内检查间隔从 1 秒放宽至 2 秒。静止后只完成待处理的检查。这样能减少重复查询，有些短暂出现的按钮也可能被错过。

## 隐私和安全

- 项目未申请联网权限，未启用无障碍截图或模拟手势。点击使用控件自身的无障碍操作。
- `AndroidManifest.xml` 和 `Config.java` 列出支持的候选应用。服务根据本机可用应用和用户选择设置监听范围，另包含本工具自己的测试页。微信、银行、支付应用和系统设置不在候选范围内。
- 工具在本机保存开关与点击总数，不保存界面文字、截图或浏览记录。检查时仍需临时读取当前窗口中的控件信息。
- 规则会避开可识别的登录、支付、权限请求和网页等界面。第三方页面可能变更，无法排除误点。请勿在反馈中附上私人截图、完整界面转储、账号信息或签名文件。

## 构建

需要 Bash、JDK 17、Android SDK Platform 35、Android SDK Build Tools 35.0.0、zip 和 openssl。无需 Gradle。先设置 `JAVA_HOME` 和 `ANDROID_SDK_ROOT`，分别指向 JDK 和 Android SDK 的绝对路径。在项目根目录运行以下命令。

```bash
export ANDROID_JAR="$ANDROID_SDK_ROOT/platforms/android-35/android.jar"
export BT="$ANDROID_SDK_ROOT/build-tools/35.0.0"
bash build.sh
```

脚本会运行规则测试和调度测试，再编译、签名和校验 APK。产物为 `build/LaunchSkip.apk`。

**整个 `build/` 目录都应保密。** 首次构建会在其中创建本地签名密钥和密码文件。请离线备份并妥善保管，切勿上传至代码仓库。其他人自行构建的安装包使用不同签名，通常无法覆盖已安装的同包名版本。测试时建议使用单独的模拟器或测试设备。

## 只运行本地测试

有 JDK 17 和 Bash 即可执行以下命令。测试不需要连接手机。

```bash
mkdir -p build/test
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d build/test \
  src/local/launchskip/{Rules,AdRule,ScanPacer}.java \
  test/local/launchskip/{Checks,PaceChecks}.java
"$JAVA_HOME/bin/java" -cp build/test local.launchskip.Checks
"$JAVA_HOME/bin/java" -cp build/test local.launchskip.PaceChecks
```

`Checks` 覆盖文字、位置和敏感页面等判断。`PaceChecks` 使用虚拟时钟，测试窗口切换、超时、合并事件以及停止变化后不再轮询等行为。模拟查询次数不能直接换算为手机帧率或续航改善。

## 参与改进

入口与应用范围见 `Config.java`，识别逻辑见 `Rules.java` 和 `AdRule.java`，检查频率见 `ScanPacer.java`，实际点击前的核验见 `SkipService.java`。新增规则时，请同时添加一个应点击的样例和一个容易误点的反例。贡献示例请使用虚构界面和脱敏文字。

## 许可证

[MIT License](LICENSE)
