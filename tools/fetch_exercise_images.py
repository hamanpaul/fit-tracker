#!/usr/bin/env python3
"""下載 free-exercise-db 每動作 0.jpg，縮成長邊 256px 的 WebP q70，
寫入 app/src/main/assets/exercise_images/<id>.webp（873 張，約 4.4 MB）。

- 續傳：目標 .webp 已存在即跳過（可中斷重跑）。
- 緩速：每張間隔 0.2s；HTTP 失敗指數退避重試 3 次。
- 結束時報告缺漏 id 清單；有缺漏 exit code 1。

用法：python3 tools/fetch_exercise_images.py
依賴：Pillow、requests
"""
import io
import json
import os
import sys
import time

import requests
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "exercises.src.json")
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "exercise_images")
BASE = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises"
MAX_EDGE = 256
QUALITY = 70
DELAY_SEC = 0.2
RETRIES = 3


def fetch(session: requests.Session, url: str) -> bytes | None:
    for attempt in range(RETRIES):
        try:
            r = session.get(url, timeout=30)
            if r.status_code == 200:
                return r.content
            print(f"  HTTP {r.status_code} {url}", file=sys.stderr)
        except requests.RequestException as e:
            print(f"  {type(e).__name__} {url}: {e}", file=sys.stderr)
        time.sleep(2 ** attempt)  # 1s, 2s, 4s backoff
    return None


def to_webp(jpeg_bytes: bytes, dst: str) -> None:
    img = Image.open(io.BytesIO(jpeg_bytes)).convert("RGB")
    img.thumbnail((MAX_EDGE, MAX_EDGE))  # 長邊縮到 256，保持比例，不放大
    img.save(dst, "WEBP", quality=QUALITY, method=6)


def main() -> int:
    ids = [x["id"] for x in json.load(open(SRC, encoding="utf-8"))]
    assert len(ids) == 873, f"src 數量異常: {len(ids)}"
    os.makedirs(OUT_DIR, exist_ok=True)
    session = requests.Session()
    session.headers["User-Agent"] = "health-integrator-thumbnail-fetch/1.0"
    done = skipped = 0
    missing: list[str] = []
    for i, ex_id in enumerate(ids, 1):
        dst = os.path.join(OUT_DIR, f"{ex_id}.webp")
        if os.path.exists(dst):
            skipped += 1
            continue
        data = fetch(session, f"{BASE}/{ex_id}/0.jpg")
        if data is None:
            missing.append(ex_id)
            continue
        to_webp(data, dst)
        done += 1
        if i % 50 == 0:
            print(f"progress: {i}/{len(ids)} (new {done}, skip {skipped})")
        time.sleep(DELAY_SEC)
    print(f"done: new {done}, skipped {skipped}, missing {len(missing)}")
    if missing:
        print("MISSING ids:\n" + "\n".join(missing), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
