# 发版

发版全部走 GitHub Actions，不再本地打包。

## 一次发版

1. 改 `app/build.gradle.kts` 里的 `versionCode`（+1）和 `versionName`，提交并推送到 main，提交信息写「发布 x.y.z」。
2. 到仓库 Actions → Release → Run workflow，version 留空（用 build.gradle.kts 里的版本），点 Run。
3. 等跑完：JVM 回归、宿主集成测试、两版宿主 DEX 检查、打包、签名、建 tag `vx.y.z` 和 Release。
4. 检查 Release 页面：附件有 `FizzFade-x.y.z.apk`、`QishuiMusic-21.8.0.apk`、`SHA256SUMS`。

## 签名

- 发布证书存在仓库 Secrets（Actions）里：`FIZZFADE_KEYSTORE_BASE64`、`FIZZFADE_KEYSTORE_PASSWORD`、`FIZZFADE_KEY_PASSWORD`、`FIZZFADE_KEY_ALIAS`。
- 证书丢了只能重新生成；换证书后，从旧版升级必须先卸载再装（系统不认不同证书的覆盖安装），要在 release notes 里写明。
- 证书本身不要进仓库、不要贴到聊天记录里。

## Release notes

模板在 `.github/workflows/release.yml` 的 Create GitHub release 一步里；改动列表每次发版前按实际改动更新。
