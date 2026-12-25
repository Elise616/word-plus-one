# 单词 +1 · SUNMI V2s 开发包 0.3.0

一个安卓应用，在带有内置打印服务的商米 V2s 上完成拍照、选主体、抠图、识别中英文、排版和打印。普通模式不依赖 Mac 或 API 密钥。项目主模块在 app。Git 源码与发行版完整开发包的区别只有准备步骤，后者已经包含四份 ONNX 文件。

## 先准备模型

从 Git 克隆或使用 GitHub 自动生成的 Source code 压缩包后，在仓库根目录任选一种方式。需要 Python 3.9 或更新版本，使用标准库即可。Windows 可将 python3 换成 py -3。

- 直接向各模型的上游下载约 205 MiB 权重，运行 `python3 tools/fetch_models.py`。
- 已经下载 0.3.0 的 APK 时，运行 `python3 tools/fetch_models.py --apk "/你的路径/WordPlusOne-V2s.apk"`。只会读取 APK 内的四个模型文件。
- 已解压完整开发包时，进入 04-Developer，直接运行 `python3 tools/fetch_models.py --check` 核对文件。

工具会核对每个文件的 SHA-256。已有本地文件内容不同时会停下来提示，不会覆盖自行训练的权重。已备齐模型后编译，应用运行时不下载权重。只想改样卡时，无需下载权重即可用 Python 运行 tools/export_studio.py。

## 从解压到第一次运行

1. 完整解压到可读写的目录。Android Studio 直接打开含 settings.gradle 的项目根目录。选择 JDK 17，在 SDK Manager 安装 Android SDK Platform 35、Build-Tools 35.0.0 和 Platform-Tools。首次同步要能够访问 Google Maven、Maven Central 与 Gradle 的分发站点。
2. 同步完成后，选择 app 运行，或在项目根目录下执行下面的命令。Gradle Wrapper 已经锁定到 8.9，Android Gradle Plugin 为 8.7.3。命令行构建时让 JAVA_HOME 指向 JDK 17，ANDROID_HOME 指向 Android SDK 根目录。Android Studio 也可以自动生成本机的 local.properties。
3. 安装调试包，打开「单词 +1 开发 → 样卡 → 识别示例照片」。在程序里检查杯柄内孔、马克杯的词条和折叠虚线。实机打印需商米内置服务、普通票据模式和合适的连续热敏纸。

macOS 和 Linux

```sh
./gradlew :app:assembleDebug
./gradlew modelCheck
```

Windows PowerShell

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat modelCheck
```

如果解压软件丢掉了执行权限，可在 macOS 或 Linux 下执行 `chmod +x gradlew`。APK 在 `app/build/outputs/apk/debug/app-debug.apk`。需要 USB 安装时，在可信电脑上启用调试并确认设备授权，运行 `adb -d install -r app/build/outputs/apk/debug/app-debug.apk`。完成后可以关闭 USB 调试。

| 构建 | 应用标识 | 用途 |
|---|---|---|
| 分享包的 02-Install | studio.shici | 试用签名，普通用户直接安装 |
| 从源码编译的 debug | studio.shici.dev | 名称带“开发”，独立的收藏和设置 |
| 自行发行的 release | 默认 studio.shici | 需配置自己的签名，独立发布建议变更应用标识 |

签名不同的 APK 无法直接覆盖同一个应用标识。不要通过卸载旧版来测试，卸载会清空收藏。调整应用标识时也要同步更新 mac/AppleVision.command 中的 app_id。目标为 ARM64 或 ARMv7 设备，最低 Android 8.0，targetSdk 34。普通 Android 设备不一定支持商米内置打印。

## 不连接机器也能测

- `./gradlew modelCheck` 依赖桌面版 ONNX Runtime 1.20.0。首次需联网下载这个依赖。测试读取内置杯子，执行 YOLOX-Tiny 定位、精细与快速抠图、MobileNetV2 分类。在 `build/model-check/` 下生成两张带透明背景的 PNG。检测类别应为 cup，标签 504 是 mug。该自检分别运行两套抠图，不模拟相机、设备内存分支和出纸。
- `python3 tools/export_studio.py` 把当前页面、字典、字体、例子和 JS 合成 `build/Card-Studio.html`。Windows 用 `py -3` 代替 `python3`。直接双击 HTML 可离线修改样卡，检查箭头、虚线、字号及黑白转换。网页不具备原生设备接口。
- `python3 tools/dictionary.py` 重新生成 `app/src/main/assets/words.js`。更改词条应修改生成脚本再运行。保留模型标签顺序，前 1000 行按 ImageNet 索引，后 80 行是检测类别。英文字段和中文译名会合并相近类别，不是 1080 个独立单词。
- 旧工具 `tools/Smoke.java` 用来重建演示素材，会覆盖项目的 mug.jpg 和 mug-mask.png，只建议在工程副本中使用。模型自检不会改动素材。

## 开发路线

Java 文件在 `app/src/main/java/studio/shici/`，页面在 `app/src/main/assets/`。

| 目标 | 文件与逻辑 |
|---|---|
| 拍照、对焦和方向 | Capture.java、MainActivity.readPhoto，工作图长边至多 800 像素 |
| 选主体 | Finder.java 使用 YOLOX-Tiny，对检测分数、主体大小和位置加权。app.js 的选主体页支持点选和拖框 |
| 抠图与修边 | Vision.java 处理输入、推理和蒙版，Matte.java 做取景和分类清理，Adaptive.java 判断是否复查 |
| 词条与例句 | MainActivity.identify 确定候选顺序。app.js 中的 lessons 和 lesson 产生带空格的句子，填空位置使用三个下划线 |
| 卡片和打印 | index.html、style.css 控制界面。ink.js 的 thermal 和 raster 生成 384 点宽的黑白位图。Printer.java 先检查状态，再按每段最多 220 行提交同一个打印事务 |
| 选用 Mac | AppleLink.java、mac/Lift.swift 和 mac/AppleVision.command 通过 USB 通信。默认不传图 |

### 抠图具体做了什么

项目使用上游预训练权重，没有另行训练或微调。应用先检测再抠图，四边各向外留约 13.5% 的上下文，每边至少 9 像素，并限制在照片范围内。检测不到目标时使用整图。主模式为 U²-Net，小模型为 U²-NetP。精细模式遇到低可用内存或结果缺失时可改用轻量版。指定实心类别的蒙版覆盖不足时，会比较两版结果。

清理策略按物体类型区分。笔记本、鼠标、电视、键盘等会清掉窄线、修补内部孔洞。杯子等物品保留把手的空隙，避免一律填平。定位结果优先参与词条排序，必要时 MobileNetV2 增加分类候选。结果不确定时需要用户确认。修改模型文件后请同步检查输入尺寸、归一化和输出格式，并在 MainActivity.model 中更新缓存键前缀，避免沿用旧模型缓存。

### 加一条新例句

在 `app.js` 的 `lessons` 中，为已有词条按小写英文名添加一行以指定例句。

```js
pencil: ['SCHOOL', 'Can I borrow your ___?', '我能借用一下你的铅笔吗？'],
```

保存后导出桌面样卡页，编辑单词为 pencil，点「重新配例句」。修改例句不会自动增加识别模型类别。使用者仍可手动填写任意单词。

## 可选的苹果抠图助手

需要支持 Vision 主体提取的 macOS 14 或更新系统、Xcode 命令行工具、Python 3 和 Android Platform-Tools。首次运行会将 Lift.swift 编译为本机的 MacLift，不随分享包分发已签名的 Mac 应用。

- 同一时间用 USB 连接一台已授权的 V2s。试用版运行 `python3 mac/AppleVision.command`。开发版运行 `python3 mac/AppleVision.command --dev`。
- 在刚拍的照片上点「选主体 → 用 Mac 抠图」，确认后才传输工作副本。苹果处理整张图的全部前景。失败时保留本机结果。可用 Control+C 停止助手。
- 设备端只声明相机权限，没有 INTERNET 权限。USB 助手使用应用专属目录暂存图片和蒙版，正常完成或超时后清除。只在自己的可信电脑上使用调试连接。

## 验收清单

- 打开内置照片，检查马克杯轮廓、杯柄空隙、词条和留空。再拍桌面上的多件物品试试重选目标、修边与箭头。
- 查看「单词 +1」「沿线往后折」以及中英文排版。切换网点、线稿和照片，确认 40 mm 仅能预览。查看设备状态，未就绪时不要重复打印。
- 核对已有收藏与开发版收藏相互独立。可测试关闭再打开后单词本是否仍在。
- 需要真机核验纸卷进纸、打印浓度、撕纸余量、折叠后是否遮住答案以及出纸回执。未对本包进行装纸实印验收。

许可文件和组件来源见 [NOTICES.md](NOTICES.md)。Gradle 配置参考 [Android Gradle Plugin 8.7 的官方兼容表](https://developer.android.com/build/releases/past-releases/agp-8-7-0-release-notes)。设备规格见 [商米 V2s 产品资料](https://file.cdn.sunmi.com/newebsite/products/v2s/stuff/V2s_CH_new.pdf)。
