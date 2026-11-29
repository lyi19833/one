@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo [1/3] 正在暂存所有改动...
git add .

echo [2/3] 正在提交本地记录...
git commit -m "auto update %date% %time%"

echo [3/3] 正在推送到 GitHub...
git push -u origin main --force

if %errorlevel% == 0 (
    echo.
    echo 推送成功！正在打开 GitHub Actions 页面...
    start https://github.com/lyi19833/one/actions
) else (
    echo.
    echo 推送失败，请检查网络连接或 VPN 状态。
)

echo.
pause