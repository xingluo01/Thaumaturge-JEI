#!/usr/bin/env python3
"""自动化验证本模组的 dev 启动流程。

流程：Gradle build -> runClient -> 监控日志与崩溃报告 -> 关闭客户端 -> 输出判定。
失败判据优先于成功判据，避免客户端在 broken mod state 下误报通过。
"""

from __future__ import annotations

import argparse
import os
import pathlib
import re
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parent
RUN_DIR = ROOT / "run"
LOG_PATH = RUN_DIR / "logs" / "latest.log"
CRASH_DIR = RUN_DIR / "crash-reports"
OUT_DIR = ROOT / "build" / "verify-startup"
GRADLEW = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")

FAIL_MARKERS = (
    "Mod loading has failed",
    "Mod loading had issues",
    "ModLoadingCrashException",
    "Failed to process mod",
    "Failed to load mod",
    "broken mod state",
)
SUCCESS_MARKER = "Sound engine started"
# JEI 的插件加载要等到登录 + 配方同步之后才发生，停在标题界面永远看不到这些行。
RESEARCH_MARKERS = (
    "JEI 研究类别已注册",
    "JEI 研究插件已接入运行时",
    "研究索引重建完成",
    "JEI 要素参考页类别已注册",
)
# 运行期自检：样例物品按 U（INPUT）与 R（OUTPUT）聚焦查询都必须命中研究页。
FOCUS_PATTERN = re.compile(
    r"JEI 研究页查询自检：共 (\d+) 页，样例物品 (\S+) 命中 U=(\d+) / R=(\d+)"
)
# 布局自检：抽查的页面必须全部构建成功，否则玩家看到的是"该配方已崩溃"。
LAYOUT_PATTERN = re.compile(r"研究页布局自检：抽查 (\d+) 页，失败 (\d+) 页")
ASPECT_LAYOUT_PATTERN = re.compile(r"JEI 要素参考页布局自检：抽查 (\d+) 页，失败 (\d+) 页")


def read_property(key: str) -> str:
    props = (ROOT / "gradle.properties").read_text(encoding="utf-8")
    for line in props.splitlines():
        if line.startswith(key + "="):
            return line.split("=", 1)[1].strip()
    raise ValueError(f"gradle.properties 缺少 {key}")


def crash_snapshot() -> set[str]:
    if not CRASH_DIR.exists():
        return set()
    return {path.name for path in CRASH_DIR.glob("crash-*.txt")}


def log_state() -> tuple[int, int]:
    if not LOG_PATH.exists():
        return (0, 0)
    stat = LOG_PATH.stat()
    return (stat.st_mtime_ns, stat.st_size)


def terminate_tree(pid: int) -> None:
    if os.name == "nt":
        subprocess.run(
            ["taskkill", "/PID", str(pid), "/T", "/F"],
            check=False,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )
    else:
        subprocess.run(["kill", "-TERM", str(pid)], check=False)


def gradle_task(task: str, log_name: str, timeout: int) -> tuple[str, str]:
    """同步执行一个 Gradle 任务，返回 (PASS/FAIL/TIMEOUT, 说明)。"""
    command = [str(GRADLEW), task, "--console=plain"]
    print(f"[verify] 执行: {' '.join(command)}", flush=True)
    with (OUT_DIR / log_name).open("w", encoding="utf-8", errors="replace") as stream:
        process = subprocess.Popen(
            command,
            cwd=ROOT,
            stdout=stream,
            stderr=subprocess.STDOUT,
        )
        try:
            code = process.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            terminate_tree(process.pid)
            process.wait(timeout=30)
            return "TIMEOUT", f"超过 {timeout} 秒"
    return ("PASS" if code == 0 else "FAIL"), f"退出码 {code}"


def verify_client(
    timeout: int, poll: float, join_world: str | None, require_research: bool
) -> tuple[str, str, list[str]]:
    mod_id = read_property("mod_id")
    before_crashes = crash_snapshot()
    before_state = log_state()
    command = [str(GRADLEW), "runClient", "--console=plain"]
    if join_world:
        command.append(f"-PquickPlayWorld={join_world}")
    print(f"[verify] 执行: {' '.join(command)}", flush=True)

    with (OUT_DIR / "runclient-gradle.log").open("w", encoding="utf-8", errors="replace") as stream:
        process = subprocess.Popen(
            command,
            cwd=ROOT,
            stdout=stream,
            stderr=subprocess.STDOUT,
        )
        started = time.monotonic()
        result, reason, evidence = "TIMEOUT", f"超过 {timeout} 秒未进入游戏", []
        try:
            while time.monotonic() - started < timeout:
                time.sleep(poll)
                code = process.poll()
                if code is not None:
                    if code != 0:
                        result, reason = "FAIL", f"Gradle 退出码 {code}"
                    else:
                        result, reason = "FAIL", "客户端在判定前自行退出"
                    evidence.append("runclient-gradle.log 最后 40 行")
                    break

                new_crashes = sorted(crash_snapshot() - before_crashes)
                if new_crashes:
                    result, reason = "FAIL", f"新增崩溃报告: {', '.join(new_crashes)}"
                    evidence.extend(f"run/crash-reports/{name}" for name in new_crashes)
                    break

                if log_state() == before_state:
                    continue
                text = LOG_PATH.read_text(encoding="utf-8", errors="replace")

                hits = [marker for marker in FAIL_MARKERS if marker in text]
                if hits:
                    result, reason = "FAIL", "客户端日志出现加载失败标志"
                    evidence.extend(hits)
                    for line in text.splitlines():
                        if "requires " in line and "Currently," not in line and "Mod loading issue" not in line:
                            evidence.append(line.strip())
                        if len(evidence) > 12:
                            break
                    break

                if SUCCESS_MARKER in text and mod_id in text:
                    if require_research:
                        missing = [marker for marker in RESEARCH_MARKERS if marker not in text]
                        if missing:
                            result = "TIMEOUT"
                            reason = "已进入游戏但研究接线日志不全：" + "、".join(missing)
                            continue
                        focus = FOCUS_PATTERN.search(text)
                        if focus is None:
                            result = "TIMEOUT"
                            reason = "已进入游戏但缺少查询键自检日志"
                            continue
                        layout = LAYOUT_PATTERN.search(text)
                        if layout is None:
                            result = "TIMEOUT"
                            reason = "已进入游戏但缺少布局自检日志"
                            continue
                        layout_checked, layout_failed = int(layout.group(1)), int(layout.group(2))
                        if layout_failed > 0:
                            result = "FAIL"
                            reason = f"布局自检失败 {layout_failed}/{layout_checked} 页（JEI 会显示『该配方已崩溃』）"
                            evidence.append(layout.group(0))
                            break
                        aspect_layout = ASPECT_LAYOUT_PATTERN.search(text)
                        if aspect_layout is None:
                            result = "TIMEOUT"
                            reason = "已进入游戏但缺少要素参考页布局自检日志"
                            continue
                        aspect_checked, aspect_failed = int(aspect_layout.group(1)), int(aspect_layout.group(2))
                        if aspect_failed > 0 or aspect_checked <= 0:
                            result = "FAIL"
                            reason = f"要素参考页布局自检失败 {aspect_failed}/{aspect_checked} 页"
                            evidence.append(aspect_layout.group(0))
                            break
                        uses, recipes = int(focus.group(3)), int(focus.group(4))
                        if uses <= 0 or recipes <= 0:
                            result = "FAIL"
                            reason = f"查询键自检未命中：U={uses} R={recipes}（样例 {focus.group(2)}）"
                            evidence.append(focus.group(0))
                            break
                        result = "PASS"
                        reason = "进入世界，研究类别/插件/索引齐全，U 与 R 查询均命中，研究页与要素参考页布局自检无失败"
                        evidence.extend(RESEARCH_MARKERS)
                        evidence.append(focus.group(0))
                        evidence.append(layout.group(0))
                        evidence.append(aspect_layout.group(0))
                        evidence.extend(
                            line.strip()
                            for line in text.splitlines()
                            if "JEI 研究页已注册" in line
                        )
                        break
                    result, reason = "PASS", "音频引擎启动且 Mod List 含本模组，无崩溃报告"
                    evidence.extend([SUCCESS_MARKER, f"Mod List: {mod_id}"])
                    break
        finally:
            if process.poll() is None:
                terminate_tree(process.pid)
                process.wait(timeout=30)

    return result, reason, evidence[:12]


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--build-timeout", type=int, default=300, help="构建阶段超时秒数")
    parser.add_argument("--client-timeout", type=int, default=300, help="启动阶段超时秒数")
    parser.add_argument("--poll", type=float, default=2.0, help="日志轮询间隔秒数")
    parser.add_argument("--skip-build", action="store_true", help="跳过构建阶段，只验证启动")
    parser.add_argument(
        "--join-world",
        metavar="SAVE",
        help="直接进入 run/saves/<SAVE> 世界，验证 JEI 研究类别是否真正注册（需要登录 + 配方同步）",
    )
    parser.add_argument(
        "--require-research",
        action="store_true",
        help="要求日志出现研究类别注册、插件接入、索引重建三条记录",
    )
    args = parser.parse_args()

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    summary: list[tuple[str, str, str]] = []

    if not args.skip_build:
        state, detail = gradle_task("build", "build.log", args.build_timeout)
        summary.append(("build", state, detail))
        print(f"[verify] build: {state} ({detail})", flush=True)
        if state != "PASS":
            print(f"[verify] 详情: {OUT_DIR / 'build.log'}", flush=True)
            return 1

    state, detail, evidence = verify_client(
        args.client_timeout, args.poll, args.join_world, args.require_research
    )
    summary.append(("runClient", state, detail))
    print(f"[verify] runClient: {state} ({detail})", flush=True)
    for item in evidence:
        print(f"[verify]   - {item}", flush=True)
    print(f"[verify] 日志: {OUT_DIR / 'runclient-gradle.log'}", flush=True)
    print(f"[verify] 客户端日志: {LOG_PATH}", flush=True)

    return 0 if state == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())
