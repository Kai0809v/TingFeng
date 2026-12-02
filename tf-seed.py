#!/usr/bin/env python3
"""TingFeng 测试数据注入脚本（模拟器 / 已 root 或 debug 包均可）。

向已安装的 debug 版 TingFeng 注入一批通知记录，便于验收卡片样式、统计页等界面。
可选地写入卡片样式 / 主题偏好，并重启应用。

用法示例：
    python tf-seed.py                     # 注入 14 条示例通知并启动应用
    python tf-seed.py --clear             # 只清空通知记录
    python tf-seed.py --style glass       # 注入数据 + 卡片样式切到毛玻璃
    python tf-seed.py --style dynamic --theme plain
    python tf-seed.py --serial emulator-5554 --no-launch

依赖：adb 在 PATH 中、Python 3；应用为 debug 包（依赖 run-as）。
注意：脚本会 force-stop 应用、覆盖 Room 数据库，请勿在正式数据上运行。
"""
import argparse
import os
import sqlite3
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET

PKG = "com.dreamct.tingfeng"
DB_REMOTE = "databases/app_database"
PREFS_REMOTE = "shared_prefs/ting_config.xml"
MINUTE = 60_000
HOUR = 3_600_000
DAY = 24 * HOUR


def adb(serial):
    return ["adb"] + (["-s", serial] if serial else [])


def run(base, args, **kwargs):
    return subprocess.run(base + args, capture_output=True, **kwargs)


def shell(base, command):
    """整条命令作为单个字符串传给 adb shell。

    关键坑：多参数形式会被 adb 拼接后丢失引号（例如 run-as pkg sh -c rm -f ...），
    必须由调用方拼成一条完整命令。
    """
    return run(base, ["shell", command])


def detect_serial(base):
    out = run(base, ["devices"]).stdout.decode(errors="ignore")
    for line in out.splitlines()[1:]:
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device":
            return parts[0]
    raise SystemExit("没有在线的 Android 设备（adb devices 为空）")


def pull_file(base, remote, local):
    """adb exec-out 拉取（二进制安全；PowerShell 重定向会损坏文件，故走 Python）。"""
    result = run(base, ["exec-out", "run-as", PKG, "cat", remote])
    if result.returncode != 0:
        return False
    with open(local, "wb") as f:
        f.write(result.stdout)
    return True


def push_file(base, local, remote):
    """stdin 管道回写（二进制安全），先确保目录存在。"""
    shell(base, f"run-as {PKG} mkdir -p {os.path.dirname(remote)}")
    with open(local, "rb") as f:
        result = subprocess.run(
            base + ["exec-in", "run-as", PKG, "sh", "-c", f"cat > {remote}"],
            stdin=f,
            capture_output=True,
        )
    return result.returncode == 0


SAMPLE_ROWS = [
    ("张伟", "晚上一起吃饭吗？老地方见，我六点半到。", "信息", "com.google.android.apps.messaging", 8 * MINUTE),
    ("快递驿站", "您的快递已到 3 号柜，取件码 8-2-1024，今日 22:00 前领取。", "信息", "com.google.android.apps.messaging", 25 * MINUTE),
    ("李婷", "文件已经发到邮箱了，记得查收并确认一下版本号。", "信息", "com.google.android.apps.messaging", 52 * MINUTE),
    ("未接来电", "王小明 来电 2 次，点击回拨。", "电话", "com.google.android.dialer", 2 * HOUR),
    ("项目周会", "10 分钟后开始：项目周会 · 会议室 A，议题：版本发布计划。", "日历", "com.google.android.calendar", 3 * HOUR),
    ("下载完成", "TingFeng-v0.1.2.apk 下载完成，点击安装。", "Chrome", "com.android.chrome", 5 * HOUR),
    ("应用更新", "有 5 个应用可更新，建议在 Wi-Fi 环境下完成。", "Play 商店", "com.android.vending", 7 * HOUR),
    ("闹钟", "07:00 该起床啦，今天有 3 个日程安排。", "时钟", "com.google.android.deskclock", 9 * HOUR),
    ("系统更新", "新版本系统更新可用，包含安全补丁，建议尽快安装。", "设置", "com.android.settings", DAY + 2 * HOUR),
    ("备份完成", "设备备份已完成，最近一次备份时间为今天凌晨。", "Google Play 服务", "com.google.android.gms", DAY + 6 * HOUR),
    ("习惯打卡", "今日习惯打卡提醒：阅读 30 分钟，已连续坚持 12 天。", "习惯日历", "kai.dreamct.habitcalendar", 2 * DAY),
    ("SIM 卡应用", "SIM 卡工具包已就绪，可查看运营商服务。", "SIM 工具包", "com.android.stk", 3 * DAY),
    ("张伟", "周末爬山吗？天气预报说晴，带上相机。", "信息", "com.google.android.apps.messaging", 4 * DAY),
    ("日历", "明天 09:30 产品评审，材料请在会前上传。", "日历", "com.google.android.calendar", 5 * DAY),
]


def seed_database(base, clear_only):
    tmpdir = tempfile.mkdtemp(prefix="tf_seed_")
    local_db = os.path.join(tmpdir, "app_database")
    try:
        # Room 使用 WAL：建表/数据可能还在 -wal 中，必须连同 wal/shm 一起拉取，
        # 否则本地 sqlite 打开会报 no such table
        for name in ("app_database", "app_database-wal", "app_database-shm"):
            ok = pull_file(base, f"databases/{name}", os.path.join(tmpdir, name))
            if not ok and name == "app_database":
                raise SystemExit("拉取数据库失败：请先启动一次应用（需为 debug 包）")

        con = sqlite3.connect(local_db)
        cur = con.cursor()
        cur.execute("DELETE FROM notification_logs")
        if not clear_only:
            now = int(time.time() * 1000)
            cur.executemany(
                "INSERT INTO notification_logs(time,title,content,appName,packageName,intent) "
                "VALUES(?,?,?,?,?,NULL)",
                [(now - offset, title, content, app, pkg)
                 for title, content, app, pkg, offset in SAMPLE_ROWS],
            )
        con.commit()
        # 把 WAL 内容合并回主库，回写时只需传主库文件
        cur.execute("PRAGMA wal_checkpoint(TRUNCATE)")
        con.close()

        if not push_file(base, local_db, DB_REMOTE):
            raise SystemExit("回写数据库失败")
        # 必须删除设备上的旧 wal/shm，否则应用启动会重放旧帧覆盖刚写入的数据
        shell(base, f"run-as {PKG} rm -f {DB_REMOTE}-wal {DB_REMOTE}-shm")

        # 回读校验
        check = os.path.join(tmpdir, "check.db")
        if pull_file(base, DB_REMOTE, check):
            con = sqlite3.connect(check)
            count = con.execute("SELECT COUNT(*) FROM notification_logs").fetchone()[0]
            con.close()
            print(f"数据库写入完成，当前记录数：{count}")
    finally:
        for name in os.listdir(tmpdir):
            try:
                os.remove(os.path.join(tmpdir, name))
            except OSError:
                pass
        try:
            os.rmdir(tmpdir)
        except OSError:
            pass


def seed_prefs(base, style, theme, tmpdir):
    """合并写入卡片样式 / 主题（不覆盖其他已有配置）。"""
    if not style and not theme:
        return
    local = os.path.join(tmpdir, "ting_config.xml")
    has_prefs = pull_file(base, PREFS_REMOTE, local)
    if has_prefs:
        tree = ET.parse(local)
        root = tree.getroot()
    else:
        root = ET.Element("map")
        tree = ET.ElementTree(root)

    def set_value(tag, name, value):
        node = root.find(f"{tag}[@name='{name}']")
        if node is None:
            node = ET.SubElement(root, tag, {"name": name})
        node.text = value

    if style:
        set_value("string", "card_style_type", style)
    if theme:
        set_value("string", "app_theme", theme)
    tree.write(local, encoding="utf-8", xml_declaration=True)
    if push_file(base, local, PREFS_REMOTE):
        print(f"偏好已写入：card_style_type={style or '(不变)'} app_theme={theme or '(不变)'}")


def main():
    parser = argparse.ArgumentParser(description="TingFeng 测试数据注入")
    parser.add_argument("--serial", help="adb 设备序列号（默认取第一台在线设备）")
    parser.add_argument("--clear", action="store_true", help="只清空通知记录，不写入示例数据")
    parser.add_argument("--style", help="卡片样式：dynamic / gradient / liquid / glass / custom")
    parser.add_argument("--theme", help="主题 id：plain / deep_ocean / soft_focus / warm_sunset / fresh_mint / soft_rose")
    parser.add_argument("--no-launch", action="store_true", help="写入后不启动应用")
    args = parser.parse_args()

    base = adb(args.serial or detect_serial(adb(None)))
    print(f"设备：{base[-1]}，应用：{PKG}")

    # 写数据库/偏好前必须停进程（SharedPreferences 有进程内缓存，运行中改文件无效）
    shell(base, f"am force-stop {PKG}")

    seed_database(base, args.clear)

    tmpdir = tempfile.mkdtemp(prefix="tf_prefs_")
    try:
        seed_prefs(base, args.style, args.theme, tmpdir)
    finally:
        for name in os.listdir(tmpdir):
            try:
                os.remove(os.path.join(tmpdir, name))
            except OSError:
                pass
        try:
            os.rmdir(tmpdir)
        except OSError:
            pass

    if not args.no_launch:
        shell(base, f"am start -n {PKG}/.MainActivity")
        print("已启动应用")
    print("完成")


if __name__ == "__main__":
    sys.exit(main())
