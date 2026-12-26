# 汇率换算 · RMBExchangeApp

一款中文 Android 汇率换算工具。输入金额就能看到结果和单位汇率，支持 31 种货币，可自选常用币种，也能在两种外币之间直接换算。

**[下载 Android 安装包（v2.1）](https://github.com/511430890/RMBExchangeApp/releases/download/v2.1/RMBExchangeApp-2.1.apk)**　·　[版本说明](https://github.com/511430890/RMBExchangeApp/releases/tag/v2.1)　·　[反馈问题](https://github.com/511430890/RMBExchangeApp/issues/new/choose)　·　[参与开发](CONTRIBUTING.md)

手机用户请点上方的 **下载 Android 安装包**，打开下载的 `RMBExchangeApp-2.1.apk`，按系统提示安装。建议使用 Android 8.0 或更高版本。此版本使用项目的调试签名，供试用。

> 在 GitHub 网页里也可以打开 [Releases](https://github.com/511430890/RMBExchangeApp/releases)，在 **Assets** 下选择以 `.apk` 结尾的文件。绿色 **Code → Download ZIP** 下载的是项目源码。

## 第一次换算

1. 打开应用，首次默认显示 **100 美元 → 人民币**。联网后，页面底部会显示本次获取汇率的时间。
2. 在「输入金额」填入数字，例如 `125.50`，或点选 **100、500、1,000、5,000** 中的一个快捷金额。下方会自动显示换算结果和单位汇率。
3. 点中间的 **↕** 交换左右币种。输入框里的数字保持不变，例如 `100 USD → CNY` 会变成 `100 CNY → USD`。

## 怎样选币种

「当前行情」每行的数字表示 **1 单位该货币折合多少人民币**。点某一行，会把它设为左侧的输入币种。要更改右侧的目标币种，先选中它，再点 **↕**。

| 想做什么 | 操作 |
| --- | --- |
| 查 500 美元能换多少人民币 | 首次打开时，直接点快捷金额 **500**。 |
| 查 1,000 人民币能换多少日元 | 从默认方向开始，点「日元 JPY」，再点 **↕**，然后点 **1,000**。 |
| 把美元换算成欧元 | 从默认方向开始，点「欧元 EUR」→ **↕** →「美元 USD」，再输入金额。 |
| 找不到需要的货币 | 点行情列表下方的「＋ 添加币种」，选中后，再点新出现的行情行。 |
| 移除不常用的货币 | 长按对应行情行。人民币是基准币种，始终保留。 |

默认显示人民币、美元、欧元、英镑、日元、菲律宾比索和土耳其里拉。应用会记住常用币种、上次的金额和换算方向。

<details>
<summary>全部 31 种货币</summary>

| 货币 | 货币 | 货币 |
| --- | --- | --- |
| 人民币 CNY | 美元 USD | 欧元 EUR |
| 英镑 GBP | 日元 JPY | 港币 HKD |
| 韩元 KRW | 新加坡元 SGD | 新台币 TWD |
| 澳大利亚元 AUD | 加拿大元 CAD | 瑞士法郎 CHF |
| 泰铢 THB | 马来西亚林吉特 MYR | 菲律宾比索 PHP |
| 印尼盾 IDR | 越南盾 VND | 印度卢比 INR |
| 俄罗斯卢布 RUB | 新西兰元 NZD | 瑞典克朗 SEK |
| 挪威克朗 NOK | 丹麦克朗 DKK | 墨西哥比索 MXN |
| 巴西雷亚尔 BRL | 玻利维亚诺 BOB | 南非兰特 ZAR |
| 阿联酋迪拉姆 AED | 沙特里亚尔 SAR | 土耳其里拉 TRY |
| 哈萨克斯坦坚戈 KZT | | |

</details>

## 查询记录

有效的正数金额在停止输入约 0.9 秒后自动保存，最近 **20 条**记录保存在手机本地。点一条记录可恢复当时的金额和币种，长按删除单条，点「清空」删除全部。

> 记录只保存输入金额、币种和查询时间。再次查看时，应用会按当前可用汇率重新计算，所以结果可能与上次不同。

## 汇率来源和离线使用

- 打开应用时会向 [ExchangeRate-API](https://www.exchangerate-api.com/) 请求[美元基准汇率表](https://open.er-api.com/v6/latest/USD)。换算在手机上完成，请求中不包含输入金额或查询记录。
- 如提示「离线参考汇率 · 实时获取失败」，仅人民币、美元、日元和土耳其里拉有内置参考值。其他币种显示 `--` 时，请联网后重新打开应用。
- 页面底部的时间是手机获取数据的时间。汇率仅供估算，未计入银行点差和手续费。

<details>
<summary>查看早期版本的界面截图</summary>

<img src="app_screen.png" width="270" alt="早期版本的美元兑人民币换算界面，显示输入金额、交换方向和快捷金额">

截图用于演示换算操作。v2.1 增加了币种管理和查询记录，界面以实际安装的版本为准。

</details>

## 从源码构建

用 Android Studio 打开仓库根目录，安装 Android SDK Platform 35 和 Build Tools 34.0.0，使用 JDK 17 和项目自带的 Gradle Wrapper。命令行构建前请配置 `ANDROID_HOME`，或在本地 `local.properties` 中设置 `sdk.dir`。

```powershell
# Windows PowerShell
.\gradlew.bat :app:assembleDebug
```

```sh
# macOS / Linux
./gradlew :app:assembleDebug
```

生成的文件位于 `app/build/outputs/apk/debug/app-debug.apk`。项目声明最低 API 24，币种列表保存使用了 API 26 的 `String.join`，建议在 Android 8.0 及以上设备使用。自行构建的 APK 使用本机签名，可能无法覆盖安装已下载的版本。
