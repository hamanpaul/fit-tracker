#!/usr/bin/env python3
"""建置或檢查 fit-tracker 正式版 APK。只有簽章、版號與套件名稱都正確才會產出成品。"""
import argparse
from hashlib import sha256
import os
from pathlib import Path
import re
import shutil
import subprocess

ROOT = Path(__file__).resolve().parents[1]
VERSION = (ROOT / "VERSION").read_text(encoding="utf-8").strip()
PACKAGE = "com.hamanpaul.healthintegrator"
# 已安裝的 App 只接受這把金鑰簽的更新；改掉它，使用者就得移除重裝。
SIGNER_SHA256 = "e89b1d2bc3af6593fe404ff9f83fd631b0c577f4aca027d629c01722ff1a18ad"


def require(condition, message):
    if not condition:
        raise SystemExit(f"FAIL: {message}")


def version_code(version):
    """0.0.5 → 500、0.0.5-fix.1 → 501；算法必須和 app/build.gradle.kts 相同。"""
    match = re.fullmatch(r"(\d+)\.(\d\d?)\.(\d\d?)(?:-fix\.(\d\d?))?", version)
    require(match, f"版號格式不符：{version}")
    major, minor, patch, fix = (int(part or 0) for part in match.groups())
    return ((major * 100 + minor) * 100 + patch) * 100 + fix


def output(*command):
    result = subprocess.run([str(part) for part in command], capture_output=True, text=True)
    require(result.returncode == 0, f"{Path(command[0]).name}: {(result.stderr or result.stdout).strip()}")
    return result.stdout


def build_tool(name):
    homes = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT"),
             Path.home() / "android-dev", Path.home() / "Android/Sdk", Path.home() / "Library/Android/sdk"]
    for home in filter(None, homes):
        tools = [tool for tool in Path(home).glob(f"build-tools/*/{name}") if re.fullmatch(r"[\d.]+", tool.parent.name)]
        if tools:
            return max(tools, key=lambda tool: [int(part) for part in tool.parent.name.split(".")])
    raise SystemExit(f"FAIL: 找不到 {name}，請設定 ANDROID_HOME")


def verify(apk):
    """回傳 APK 的 SHA-256；任何一項不符就結束程式。"""
    require(apk.is_file(), f"找不到 {apk}")
    signers = re.findall(r"^(.*) certificate SHA-256 digest: (\w+)$",
                         output(build_tool("apksigner"), "verify", "--print-certs", apk), re.MULTILINE)
    require(signers == [("Signer #1", SIGNER_SHA256)], f"簽章金鑰不是指定的那一把：{signers}")
    badging = output(build_tool("aapt2"), "dump", "badging", apk)
    expected = f"package: name='{PACKAGE}' versionCode='{version_code(VERSION)}' versionName='{VERSION}' "
    require(badging.startswith(expected), f"套件或版號不符，應為 {expected.strip()}")
    require("application-debuggable" not in badging, "這是 debug 版")
    require("android.permission.INTERNET" not in badging, "正式版不得有網路權限")
    return sha256(apk.read_bytes()).hexdigest()


def check_source():
    """原始碼必須已提交，且這個版號還沒發行過、也比所有發行過的版本新。"""
    require(not output("git", "-C", ROOT, "status", "--porcelain").strip(), "工作目錄有未提交的變更")
    head = output("git", "-C", ROOT, "rev-parse", "HEAD").strip()
    output("git", "-C", ROOT, "fetch", "--quiet", "--tags", "origin")
    for tag in output("git", "-C", ROOT, "tag", "--list", "v*").split():
        if tag == f"v{VERSION}":
            tagged = output("git", "-C", ROOT, "rev-parse", f"{tag}^{{commit}}").strip()
            require(tagged == head, f"{tag} 已經發行，請先更新 VERSION")
        else:
            require(version_code(tag[1:]) < version_code(VERSION), f"版號必須比已發行的 {tag} 新")
    return head


def build(output_dir):
    head = check_source()
    release_dir = ROOT / "app/build/outputs/apk/release"
    shutil.rmtree(release_dir, ignore_errors=True)
    subprocess.run([ROOT / "tools/android-gradle", ":app:assembleRelease"], cwd=ROOT, check=True)
    built = release_dir / "fit-tracker-release.apk"
    require(built.is_file(), "沒有產出已簽章的 APK；請確認 ~/.config/fit-tracker/signing.properties")
    digest = verify(built)
    output_dir.mkdir(parents=True, exist_ok=True)
    apk = output_dir / f"fit-tracker-{VERSION}.apk"
    shutil.copyfile(built, apk)
    (output_dir / "SHA256SUMS.txt").write_text(f"{digest}  {apk.name}\n", encoding="utf-8")
    (output_dir / "SOURCE.txt").write_text(
        f"source_commit={head}\ntag=v{VERSION}\n"
        f"package={PACKAGE}\nversion_name={VERSION}\nversion_code={version_code(VERSION)}\nsigner_sha256={SIGNER_SHA256}\n",
        encoding="utf-8",
    )
    print(apk)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("build", help="建置並檢查，輸出 APK 與雜湊").add_argument("output_dir", type=Path)
    commands.add_parser("verify", help="檢查既有或下載回來的 APK").add_argument("apk", type=Path)
    args = parser.parse_args()
    if args.command == "build":
        build(args.output_dir.resolve())
    else:
        print(f"{verify(args.apk)}  {args.apk.name}")


if __name__ == "__main__":
    main()
