#!/usr/bin/env python3
"""TingFeng 连续通知测试脚本（模拟新通知持续到达）。

通过 adb 的 `cmd notification post` 让设备连续发出通知，用于验收主页
「新增卡片入场」动画：单条间隔发送、突发多条、持续刷屏等场景。

用法示例：
    python tf-notify.py                                # 每 1.5s 发 1 条，Ctrl+C 停止
    python tf-notify.py --count 20 --interval 0.6      # 共 20 条，间隔 0.6s
    python tf-notify.py --burst 3 --interval 2         # 每 2s 突发 3 条（堆叠展开）
    python tf-notify.py --burst 4 --count 4 --interval 0   # 一次连发 4 条

依赖：adb（PATH，或 local.properties 中的 sdk.dir）、Python 3。
注意：tag 从固定小池子里轮换，而不是每条都用唯一 tag。同 tag 的后一条会替换前一条，
但系统仍会回调监听服务、应用仍会记录（内容带序号，不会命中去重）；而唯一 tag 会让
通知栏里 com.android.shell 的活跃通知不断累积，达到系统的 50 条上限后，
后续通知会被系统直接丢弃（日志：Package has already posted or enqueued 50
notifications. Not showing more. package=com.android.shell），表现为应用突然不再记录。
"""
import argparse
import os
import shlex
import shutil
import subprocess
import sys
import time

# 轮换使用的通知标题 / 内容，尽量贴近真实通知
CONTENT_POOL = [
    ("张伟", "晚上一起吃饭吗？老地方见，我六点半到。"),
    ("快递驿站", "您的快递已到 3 号柜，取件码 8-2-1024，今日 22:00 前领取。"),
    ("李婷", "文件已经发到邮箱了，记得查收并确认一下版本号。"),
    ("项目周会", "10 分钟后开始：项目周会 · 会议室 A，议题：版本发布计划。"),
    ("下载完成", "TingFeng 安装包下载完成，点击查看。"),
    ("闹钟", "07:00 该起床啦，今天有 3 个日程安排。"),
    ("习惯打卡", "今日习惯打卡提醒：阅读 30 分钟，已连续坚持 12 天。"),
    ("系统更新", "新版本系统更新可用，包含安全补丁，建议尽快安装。"),
]

# 通知 tag 轮换池大小：远小于系统单包 50 条活跃通知上限
TAG_POOL_SIZE = 8


def find_adb():
    """优先使用 PATH 中的 adb；否则从 local.properties / 环境变量推断 SDK。"""
    exe = shutil.which("adb")
    if exe:
        return exe

    sdk = None
    props = os.path.join(os.path.dirname(os.path.abspath(__file__)), "local.properties")
    if os.path.isfile(props):
        with open(props, encoding="utf-8") as f:
            for line in f:
                if line.startswith("sdk.dir="):
                    # 解码 Java properties 转义：sdk.dir=D\:\\AndroidSdk
                    sdk = line.split("=", 1)[1].strip()
                    sdk = sdk.replace("\\:", ":").replace("\\\\", "\\")
                    break
    sdk = sdk or os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")

    if sdk:
        name = "adb.exe" if os.name == "nt" else "adb"
        candidate = os.path.join(sdk, "platform-tools", name)
        if os.path.isfile(candidate):
            return candidate
    raise SystemExit("找不到 adb：请把 platform-tools 加入 PATH，或配置 local.properties 的 sdk.dir")


def run(base, args):
    return subprocess.run(base + args, capture_output=True)


def detect_serial(adb_path):
    out = run([adb_path], ["devices"]).stdout.decode(errors="ignore")
    for line in out.splitlines()[1:]:
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device":
            return parts[0]
    raise SystemExit("没有在线的 Android 设备（adb devices 为空）")


def post_notification(base, seq):
    """发送一条通知；返回 (标题, 内容)，失败返回 None。"""
    title, text = CONTENT_POOL[(seq - 1) % len(CONTENT_POOL)]
    body = f"{text}（#{seq} · {time.strftime('%H:%M:%S')}）"
    # tag 从固定池轮换：通知栏最多保留 TAG_POOL_SIZE 条，避免触发系统 50 条上限；
    # 同 tag 替换仍会触发监听回调，内容带序号所以不会被应用去重。
    tag = f"tf-test-{seq % TAG_POOL_SIZE}"
    command = (
        "cmd notification post "
        f"-t {shlex.quote(title)} {shlex.quote(tag)} {shlex.quote(body)}"
    )
    result = run(base, ["shell", command])
    if result.returncode != 0:
        err = (result.stderr or result.stdout).decode(errors="ignore").strip()
        print(f"[{seq}] 发送失败：{err}")
        return None
    return title, body


def main():
    parser = argparse.ArgumentParser(description="TingFeng 连续通知测试")
    parser.add_argument("--serial", help="adb 设备序列号（默认取第一台在线设备）")
    parser.add_argument("--count", type=int, default=0, help="总发送条数，0 = 无限（默认）")
    parser.add_argument("--interval", type=float, default=1.5, help="批次间隔秒数（默认 1.5）")
    parser.add_argument("--burst", type=int, default=1,
                        help="每批连续发送的条数（默认 1；>1 用于测试多卡堆叠展开）")
    args = parser.parse_args()

    if args.count < 0 or args.burst < 1 or args.interval < 0:
        raise SystemExit("参数不合法：count >= 0、burst >= 1、interval >= 0")

    adb_path = find_adb()
    serial = args.serial or detect_serial(adb_path)
    base = [adb_path, "-s", serial]
    limit = "无限" if args.count == 0 else args.count
    print(f"设备：{serial}，计划发送：{limit} 条，间隔 {args.interval}s，每批 {args.burst} 条")
    print("Ctrl+C 停止\n")

    sent = 0
    try:
        while args.count == 0 or sent < args.count:
            for _ in range(args.burst):
                if args.count and sent >= args.count:
                    break
                sent += 1
                posted = post_notification(base, sent)
                if posted is None:
                    raise SystemExit(1)
                title, body = posted
                print(f"[{sent}] {title}：{body}")
            if args.count and sent >= args.count:
                break
            time.sleep(args.interval)
    except KeyboardInterrupt:
        print("\n已手动停止")
    print(f"\n共发送 {sent} 条通知")


if __name__ == "__main__":
    sys.exit(main())
