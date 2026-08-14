# 第三方声明 / Third-Party Notices

本项目的部分素材来自第三方开源项目，按其许可证条款使用。

## Lawnicons（账户图标）

以下四个账户图标源自 Lawnicons：

- 项目地址：https://github.com/LawnchairLauncher/lawnicons
- 许可证：Apache License 2.0（https://www.apache.org/licenses/LICENSE-2.0）

对应文件：

| 本仓库文件 | 上游文件 |
| --- | --- |
| `app/src/main/res/drawable/ic_account_wechat.xml` | `svgs/wechat.svg` |
| `app/src/main/res/drawable/ic_account_alipay.xml` | `svgs/alipay.svg` |
| `app/src/main/res/drawable/ic_account_qq.xml` | `svgs/qq.svg` |
| `app/src/main/res/drawable/ic_account_digital_yuan.xml` | `svgs/e_cny.svg` |

修改说明：上述文件由上游 SVG 转换为 Android VectorDrawable（XML）格式，图形路径数据未改动。

版权：© Lawnicons 贡献者（LawnchairLauncher 团队与社区）。Apache License 2.0 全文见本仓库根目录的 `LICENSE` 文件。

### 商标说明

微信、支付宝、QQ、数字人民币（e-CNY）的名称与图形标识分别归腾讯、蚂蚁集团、中国人民银行等各自权利人所有。本软件仅在“标识对应账户类型”的范围内使用上述图形，不表示与相关权利人存在合作、授权或背书关系。

## Salt UI / Salt Player（设计参考）

本应用的界面风格参考了 Moriafly 的开源项目：

- Salt UI：https://github.com/Moriafly/SaltUI（Apache License 2.0）
- Salt Player：https://github.com/Moriafly/SaltPlayerSource

本项目未引入、复制或修改 Salt UI / Salt Player 的任何代码与素材，界面全部为自行实现。“Salt”“Salt Player”为原作者名称/商标，本软件与 Salt Player 官方无任何关联。

## 其他运行时依赖

Kotlin、Jetpack Compose、AndroidX、kotlinx.coroutines 等依赖均以 Apache License 2.0（或同等宽松许可证）发布，通过 Maven 仓库获取，未在本仓库内捆绑其源代码。

## 应用图标（设计参考）

应用图标中的人民币符号“￥”的图形比例参考了 Tabler Icons 的 `currency-yen` 图标（MIT License，https://github.com/tabler/tabler-icons），线条为本项目自行绘制，未复制其源文件。
