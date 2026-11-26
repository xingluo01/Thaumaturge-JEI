#!/usr/bin/env python3
"""自动化验证本模组的 dev 启动流程。

流程：Gradle build -> runClient -> 监控日志与崩溃报告 -> 关闭客户端 -> 输出判定。
失败判据优先于成功判据，避免客户端在 broken mod state 下误报通过。
"""

from __future__ import annotations

import argparse
import os
import pathlib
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


def verify_client(timeout: int, poll: float) -> tuple[str, str, list[str]]:
    mod_id = read_property("mod_id")
    before_crashes = crash_snapshot()
    before_state = log_state()
    command = [str(GRADLEW), "runClient", "--console=plain"]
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
                if code is not None and code != 0:
                    result, reason = "FAIL", f"Gradle 退出码 {code}"
                    evidence.append(f"runclient-gradle.log 最后 40 行")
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

    state, detail, evidence = verify_client(args.client_timeout, args.poll)
    summary.append(("runClient", state, detail))
    print(f"[verify] runClient: {state} ({detail})", flush=True)
    for item in evidence:
        print(f"[verify]   - {item}", flush=True)
    print(f"[verify] 日志: {OUT_DIR / 'runclient-gradle.log'}", flush=True)
    print(f"[verify] 客户端日志: {LOG_PATH}", flush=True)

    return 0 if state == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())
