# 单词 +1 0.3.0 · 第三方组件与来源

本包提供试用 APK、项目代码和复现说明。各第三方项目、权重、字体和数据的条款分别适用。原创代码和文档采用 [Apache-2.0](LICENSE)，上游代码、权重、字体等仍适用各自条款。计划商用或再次发布时，请按具体组件核对许可和署名要求。

| 组件 | 用途与来源 |
|---|---|
| [U²-Net](https://github.com/xuebinqin/U-2-Net) | 主体分割。上游代码采用 Apache-2.0。精细与轻量 ONNX 文件来自 [rembg](https://github.com/danielgatis/rembg/releases/tag/v0.0.0) 的发布资产，未重训 |
| [YOLOX-Tiny](https://github.com/Megvii-BaseDetection/YOLOX) | 80 类定位。上游 Apache-2.0，模型下载地址见 SOURCES.txt |
| [MobileNetV2](https://github.com/onnx/models/tree/main/validated/vision/classification/mobilenet) | 候选词分类，详见 MobileNet.md。词表参考 [ImageNet 标签顺序](https://github.com/pytorch/hub/blob/master/imagenet_classes.txt)，项目中简化并配中文 |
| [ONNX Runtime 1.20.0](https://github.com/microsoft/onnxruntime) | 安卓和桌面推理，MIT，附第三方声明 |
| [SUNMI printerlibrary 1.0.18](https://central.sonatype.com/artifact/com.sunmi/printerlibrary/1.0.18) | 内置小票打印机，发布元数据标明 Apache-2.0 |
| [Nunito](https://github.com/google/fonts/tree/main/ofl/nunito) | 词卡英文字体，SIL Open Font License 1.1 |
| [Gradle Wrapper 8.9](https://github.com/gradle/gradle/tree/v8.9.0/gradle/wrapper) | 官方启动脚本与 JAR。授权文本见 notices/Gradle-LICENSE.txt |
| [Apple Vision](https://developer.apple.com/documentation/vision/vngenerateforegroundinstancemaskrequest) | 自选的 Mac 端调用操作系统框架，未包含苹果模型或框架 |

具体模型下载地址、项目说明与许可文本在 [app/src/main/assets/notices](app/src/main/assets/notices/SOURCES.txt)。该目录也内嵌在试用 APK 中。马克杯为生成的测试图，游戏手柄由程序绘制。样卡中的句子可在编辑器中更换。外部比较用的 BiRefNet、RMBG、SAM、云端接口和私人照片未打入包中。
