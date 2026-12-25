# 单词 +1 · Word +1

**用商米 V2s 拍一件身边的东西，打印一张可以折起来自测的中英单词卡。**

An offline Android flashcard maker for SUNMI V2s. Photograph an object, check the word, then print and fold the answer behind the picture.

<p align="center">
  <img src="docs/images/wordcard.png" width="236" alt="马克杯照片在单词卡上的贴纸效果">
  &nbsp;&nbsp;
  <img src="docs/images/KITCHEN-003.png" width="243" alt="同一只马克杯的填空纸卡与折线">
  &nbsp;&nbsp;
  <img src="docs/images/GAMING-001.png" width="243" alt="游戏手柄上的箭头指向摇杆">
</p>

在桌上拍一个杯子，应用会尝试把它从背景里抠出来，配上单词 **mug** 和一句 **My ___ is full of coffee.** 沿虚线把答案折到纸背面，先看图说词，再展开核对。想学一个小部件？可以把箭头指向游戏手柄的摇杆，自己填入 **thumbstick**。

[图文教程 PDF](docs/WordPlusOne-Guide.pdf) · [使用手册](docs/guide.md) · [开发说明](DEVELOPMENT.md) · [参与改进](CONTRIBUTING.md) · [第三方组件](NOTICES.md)

## 怎么开始

在 GitHub 的 **Releases → v0.3.0** 中，按用途拿一份文件即可。

| 我想做什么 | 选择文件 | 第一步 |
| --- | --- | --- |
| 在商米上拍照做卡 | `WordPlusOne-V2s.apk` | 在允许安装本地应用的 V2s 上打开，点「样卡 → 识别示例照片」 |
| 先在电脑上试排版 | `WordPlusOne-Preview-0.3.0.zip` | 解压并打开 03-Examples 中的 Card-Studio.html，可以改词、标箭头、导出 PNG |
| 修改应用，研究抠图和打印 | `WordPlusOne-Complete-0.3.0.zip` | 解压后用 Android Studio 打开 04-Developer，里面已有四个模型 |
| 本地核对下载文件 | `SHA256SUMS.txt` | 用系统的 SHA-256 工具比较文件摘要 |

直接克隆仓库的开发者请看下方构建步骤。GitHub 自动生成的 Source code 压缩包不含模型。浏览器样卡编辑器不调用相机、识别模型或打印机。

### 第一张实体卡

1. 准备一卷 **纸宽 57 或 58 mm、整卷外径不超过 40 mm** 的连续热敏票据纸。商米设为普通票据模式，应用选 58 mm。40 mm 排版仅供预览。
2. 打开「拍照做卡」。保留物品四周的空隙，轻点贴纸可以回看照片。多件东西入镜时，用「选主体」点选或框住物件，然后「重新抠图」。
3. 边缘不准就用「修边」擦除或补回。核对候选词和例句，点「编辑」可用三个下划线留空。需要保存时点「收藏」。
4. 点「打印预览」对比网点、线稿、照片，再点「打印一张」。把答案沿虚线往后折。

**当前是 0.3.0 试用版。** 图中为数字预览。实际进纸、浓度和折叠留白仍需在不同机器与纸卷上验证。欢迎反馈试印结果。

## 抠图为什么先找物体

同一张桌面照里，键盘、鼠标和电脑都可能被当成前景。做单词卡时，我们希望只保留正在学的那一件。

- **找目标。** YOLOX-Tiny 结合位置、面积和检测分数选出主体。在检测框四周各多取约 13.5% 的范围，给轮廓留余量。
- **抠轮廓。** 精细模式用 U²-Net，快速模式用 U²-NetP。电脑一类的实心物体会做细线清理和补洞，杯子则要保住杯柄里的空隙。部分目标覆盖不足时会再试一次轻量模型。
- **确认词条。** 检测类别配合 MobileNetV2 补充候选，再查本地中英词表和例句模板。模型拿不准时，使用者可以自己改。
- **印成纸卡。** 将预览转换为同一张 384 点宽黑白位图，交给商米内置打印服务。

沿用上游预训练模型，没有重新训练权重。应用默认在 Android 本机工作，不需要 API 密钥，没有声明联网权限。另附可选的 Mac 助手，只有用户明确确认后才经 USB 发送当前工作图给自己的 Mac。收藏在本机，卸载或清除数据会丢失。

## 从源码运行

需要 JDK 17、Android SDK 35、Build-Tools 35.0.0 和 Python 3.9+。首次构建需联网取 Gradle 和依赖。在项目根目录执行以下命令。

```sh
python3 tools/fetch_models.py
./gradlew modelCheck :app:assembleDebug
```

模型脚本从上游取回四个文件并逐一核对 SHA-256。已经下载本项目试用 APK 时，可改用 `python3 tools/fetch_models.py --apk /path/to/WordPlusOne-V2s.apk` 提取模型。Windows 请用 `py -3` 和 `.\gradlew.bat`。

`modelCheck` 用随包的马克杯图跑完两种抠图模式和识别，PNG 保存在 `build/model-check/`。调试包位于 `app/build/outputs/apk/debug/app-debug.apk`，名称为「单词 +1 开发」，可以与试用版共存。只改排版时，用 `python3 tools/export_studio.py` 生成 `build/Card-Studio.html` 即可。

## 一起优化

我们特别想知道三个问题。抠图时哪种东西最容易被切掉？同一张图在不同 V2s 上等多久？哪种打印方式能让细节更好认？

欢迎提交 Issue 或 Pull Request。请使用能公开的测试图，遮掉人脸、姓名、位置和屏幕内容。详细步骤见 [贡献指南](CONTRIBUTING.md)。

原创代码与文档使用 [Apache-2.0](LICENSE)，请保留 [NOTICE](NOTICE)。预训练权重、字体与依赖按各自条款使用，详见 [NOTICES.md](NOTICES.md)。本项目独立开发，与商米及 Apple 无隶属关系。
