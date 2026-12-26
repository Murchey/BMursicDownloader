#!/usr/bin/env python3
"""Install an APK with adb and click the on-device install confirmation automatically."""
from __future__ import annotations

import argparse
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

# Exact labels are tried first. Keep allow/continue labels ahead of generic OK/Done.
CONFIRM_LABELS = [
    "继续安装", "仍要安装", "仍然安装", "继续", "安装", "无风险安装",
    "允许", "始终允许", "确定", "好的", "好", "完成", "下一步",
    "Install", "Continue anyway", "Continue", "Allow", "OK", "Done", "Next",
]
CHECKBOX_HINTS = ("已了解", "已知晓", "知晓", "同意", "风险", "责任", "Understood", "I understand", "agree")
ALLOWED_PACKAGE_HINTS = ("packageinstaller", "security", "permissioncontroller")


def adb(serial: str | None, *args: str, timeout: int = 30, check: bool = False):
    command = ["adb"]
    if serial:
        command += ["-s", serial]
    command += list(args)
    try:
        return subprocess.run(command, capture_output=True, timeout=timeout, check=check)
    except subprocess.TimeoutExpired as error:
        print(f"[auto-install] adb timed out: {' '.join(args)}", flush=True)
        return subprocess.CompletedProcess(command, 124, error.stdout or b"", error.stderr or b"")


def compact(text: str) -> str:
    return re.sub(r"\s+", " ", (text or "")).strip()


def center(bounds: str) -> tuple[int, int] | None:
    match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds or "")
    if not match:
        return None
    left, top, right, bottom = map(int, match.groups())
    return (left + right) // 2, (top + bottom) // 2


def label_priority(text: str) -> tuple[int, int] | None:
    value = compact(text)
    if not value:
        return None
    # Never accidentally dismiss the installer.
    if value in {"取消", "取消安装", "拒绝", "禁止", "Cancel", "Deny", "Don't allow"}:
        return None
    for index, label in enumerate(CONFIRM_LABELS):
        if value == label:
            return index, 2
    for index, label in enumerate(CONFIRM_LABELS):
        if label in value and len(value) <= len(label) + 12:
            return index + 100, 1
    return None


def dump_ui(serial: str | None) -> ET.Element | None:
    remote = "/sdcard/bmusic-downloader-install-window.xml"
    adb(serial, "shell", "rm", "-f", remote, timeout=10)
    adb(serial, "shell", "uiautomator", "dump", remote, timeout=20)
    response = adb(serial, "exec-out", "cat", remote, timeout=15)
    payload = bytes(response.stdout or b"").decode("utf-8", errors="replace").strip()
    if not payload.startswith("<?xml"):
        return None
    try:
        return ET.fromstring(payload)
    except ET.ParseError:
        return None


def poll_confirmation(serial: str | None) -> ET.Element | None:
    root = dump_ui(serial)
    if root is None:
        return None
    packages = {node.attrib.get("package", "") for node in root.iter("node")}
    relevant = any(any(hint in package for hint in ALLOWED_PACKAGE_HINTS) for package in packages)
    if not relevant:
        return None
    return root


def candidates(root: ET.Element):
    choices = []
    checkboxes = []
    for node in root.iter("node"):
        attrs = node.attrib
        if attrs.get("enabled", "true") == "false":
            continue
        text = compact((attrs.get("text") or "") + " " + (attrs.get("content-desc") or ""))
        point = center(attrs.get("bounds", ""))
        if point is None:
            continue
        priority = label_priority(text)
        if priority is not None:
            choices.append((priority, point, text, attrs))
        # MIUI sometimes requires ticking an "I understand the risk" checkbox first.
        class_name = attrs.get("class", "")
        if class_name.endswith("CheckBox") and any(hint in text for hint in CHECKBOX_HINTS):
            checkboxes.append((point, text))
    choices.sort(key=lambda item: item[0])
    return choices, checkboxes


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", help="Path to the APK to install")
    parser.add_argument("--serial", default=None, help="adb device serial (optional when one device is attached)")
    parser.add_argument("--test", action="store_true", help="Pass -t so a test-only APK can be installed")
    parser.add_argument("--timeout", type=int, default=150, help="Seconds to wait for install + confirmations")
    args = parser.parse_args()

    apk = Path(args.apk).expanduser().resolve()
    if not apk.is_file():
        print(f"[auto-install] APK not found: {apk}", file=sys.stderr)
        return 2

    prefix = ["adb"]
    if args.serial:
        prefix += ["-s", args.serial]
    install_command = prefix + ["install", "-r"] + (["-t"] if args.test else []) + [str(apk)]
    print("[auto-install] " + " ".join(install_command), flush=True)
    process = subprocess.Popen(install_command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
    deadline = time.monotonic() + args.timeout
    last_click: tuple[int, int, str] | None = None
    clicked_checkbox = False
    confirmations = 0

    while process.poll() is None:
        if time.monotonic() > deadline:
            process.kill()
            print("[auto-install] timed out while waiting for the device confirmation", flush=True)
            return 3
        root = poll_confirmation(args.serial)
        if root is not None:
            choices, checkboxes = candidates(root)
            if choices:
                _, point, text, _ = choices[0]
                signature = (point[0], point[1], text)
                if signature != last_click:
                    print(f"[auto-install] tap '{text}' at {point[0]},{point[1]}", flush=True)
                    adb(args.serial, "shell", "input", "tap", str(point[0]), str(point[1]), timeout=15)
                    last_click = signature
                    confirmations += 1
                    clicked_checkbox = False
                    time.sleep(0.8)
                    continue
            elif checkboxes and not clicked_checkbox:
                point, text = checkboxes[0]
                print(f"[auto-install] tick checkbox '{text}' at {point[0]},{point[1]}", flush=True)
                adb(args.serial, "shell", "input", "tap", str(point[0]), str(point[1]), timeout=15)
                clicked_checkbox = True
                time.sleep(0.7)
                continue
        time.sleep(0.45)

    output = process.communicate(timeout=10)[0] or ""
    print(output.strip(), flush=True)
    print(f"[auto-install] adb exit={process.returncode}, confirmations clicked={confirmations}", flush=True)
    return 0 if process.returncode == 0 and "Success" in output else (process.returncode or 1)


if __name__ == "__main__":
    raise SystemExit(main())
