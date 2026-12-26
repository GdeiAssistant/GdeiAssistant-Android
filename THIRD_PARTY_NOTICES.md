# Third-Party Notices

本项目包含 Android 客户端应用、构建脚本与本地化基础数据层面的第三方开源组件及数据。实际依赖集合以仓库源码、`gradle/libs.versions.toml`、`app/build.gradle.kts` 以及最终发布产物为准。

## 关键组件与数据归属

- **AndroidX / Jetpack Compose / Material 3 / Navigation / Lifecycle / DataStore / Security Crypto**：Apache License 2.0
- **Kotlin / Kotlinx Coroutines / Kotlinx Collections Immutable**：Apache License 2.0
- **Dagger Hilt**：Apache License 2.0
- **OkHttp / Retrofit / Coil / Gson / Apache Commons Codec**：Apache License 2.0
- **Auth0 JWTDecode（`com.auth0.android:jwtdecode`）**：MIT License
- **Noto Serif SC（思源宋体，已裁剪字符集）**：SIL Open Font License 1.1，见 [`design/NOTO-SERIF-OFL.txt`](design/NOTO-SERIF-OFL.txt)
- **Lucide 图标**：ISC License，见 [`design/LUCIDE-LICENSE`](design/LUCIDE-LICENSE)
- **GeoNames 地名快照数据**：[Creative Commons Attribution 4.0](https://creativecommons.org/licenses/by/4.0/)，署名 GeoNames（`https://www.geonames.org/`），详情见 [`docs/location-names.md`](docs/location-names.md)

## 依赖核对命令

正式构建或发行衍生版本前，可通过以下命令导出完整依赖树，核对具体版本与许可证义务：

```bash
./gradlew :app:dependencies
```

## 课表导入适配器

ShiGuangSchedule/shiguang_warehouse 采用 MIT License。客户端按需从公开上游下载固定版本的目录和适配器脚本，校验文件大小和 SHA-256 后使用。仅调试版本内置组件测试脚本。详见 [课表导入说明](docs/schedule-import.md)。

```text
MIT License

Copyright (c) 2025 星河欲转

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
