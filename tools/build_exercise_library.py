#!/usr/bin/env python3
"""讀 tools/exercises.src.json，為每筆加 nameZh（glossary 規則翻譯 + §6 override），
寫回 app/src/main/assets/exercises.json。family 不 bake（runtime 由 Kotlin 算）。"""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "exercises.src.json")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "exercises.json")

EQUIP = {
    "barbell": "槓鈴", "dumbbell": "啞鈴", "cable": "纜繩", "machine": "機械",
    "kettlebells": "壺鈴", "kettlebell": "壺鈴", "e-z curl bar": "EZ槓", "ez bar": "EZ槓",
    "body only": "徒手", "bands": "彈力帶", "exercise ball": "抗力球", "medicine ball": "藥球",
    "smith machine": "史密斯機", "other": "", "foam roll": "滾筒", None: "",
}
MOVE = [
    ("incline bench press", "上斜臥推"), ("decline bench press", "下斜臥推"),
    ("bench press", "臥推"), ("shoulder press", "肩推"), ("overhead press", "過頭推"),
    ("leg press", "腿推"), ("leg extension", "腿屈伸"), ("leg curl", "腿彎舉"),
    ("romanian deadlift", "羅馬尼亞硬舉"), ("deadlift", "硬舉"),
    ("front squat", "頸前蹲"), ("split squat", "分腿蹲"), ("squat", "深蹲"),
    ("lat pulldown", "高位下拉"), ("pulldown", "下拉"), ("pushdown", "下壓"),
    ("pull-up", "引體向上"), ("pullup", "引體向上"), ("chin-up", "反握引體向上"),
    ("push-up", "伏地挺身"), ("pushup", "伏地挺身"),
    ("lateral raise", "側平舉"), ("front raise", "前平舉"), ("rear delt", "後三角"),
    ("face pull", "面拉"), ("upright row", "直立划船"), ("row", "划船"),
    ("preacher curl", "牧師椅彎舉"), ("hammer curl", "錘式彎舉"), ("curl", "彎舉"),
    ("triceps extension", "三頭伸展"), ("triceps", "三頭"), ("extension", "伸展"),
    ("fly", "飛鳥"), ("flyes", "飛鳥"), ("flye", "飛鳥"), ("crunch", "捲腹"),
    ("sit-up", "仰臥起坐"), ("situp", "仰臥起坐"), ("lunge", "弓步蹲"), ("dip", "雙槓臂屈伸"),
    ("shrug", "聳肩"), ("calf raise", "提踵"), ("plank", "棒式"), ("good morning", "早安式"),
]
MOD = [
    ("seated", "坐姿"), ("standing", "站姿"), ("lying", "臥姿"), ("incline", "上斜"),
    ("decline", "下斜"), ("one-arm", "單手"), ("single-leg", "單腿"), ("single", "單邊"),
    ("close-grip", "窄握"), ("wide-grip", "寬握"), ("reverse", "反向"), ("alternating", "交替"),
    ("bent over", "俯身"), ("bent-over", "俯身"), ("rope", "繩索"), ("smith machine", "史密斯機"),
]
OVERRIDE = {
    "Barbell_Squat": "槓鈴-深蹲", "Barbell_Full_Squat": "槓鈴-全深蹲",
    "Front_Barbell_Squat": "槓鈴-頸前蹲", "Barbell_Lunge": "槓鈴-弓步蹲",
    "Dumbbell_Lunges": "啞鈴-弓步蹲", "Leg_Press": "機械-腿推",
    "Leg_Extensions": "機械-腿屈伸", "Seated_Leg_Curl": "機械-坐姿腿彎舉",
    "Lying_Leg_Curls": "機械-臥姿腿彎舉", "Barbell_Deadlift": "槓鈴-硬舉",
    "Romanian_Deadlift": "槓鈴-羅馬尼亞硬舉(RDL)", "Bent_Over_Barbell_Row": "槓鈴-俯身划船",
    "One-Arm_Dumbbell_Row": "啞鈴-單手划船", "Chin-Up": "反握引體向上",
    "Barbell_Bench_Press_-_Medium_Grip": "槓鈴-臥推(中握)",
    "Barbell_Incline_Bench_Press_-_Medium_Grip": "槓鈴-上斜臥推(中握)",
    "Butterfly": "機械-飛鳥(蝴蝶機)", "Dumbbell_Flyes": "啞鈴-飛鳥",
    "Barbell_Shoulder_Press": "槓鈴-肩推", "Dumbbell_Shoulder_Press": "啞鈴-肩推",
    "Dumbbell_One-Arm_Shoulder_Press": "啞鈴-單手肩推", "Face_Pull": "纜繩-面拉",
    "Barbell_Curl": "槓鈴-二頭彎舉", "Triceps_Pushdown": "纜繩-三頭下壓",
    "Preacher_Curl": "牧師椅-彎舉",
}

def translate(name: str, equipment) -> str:
    low = name.lower()
    move = next((zh for en, zh in MOVE if en in low), None)
    mods = [zh for en, zh in MOD if en in low]
    equip = EQUIP.get((equipment or "").lower(), "")
    body = move or name
    variant = f"({''.join(dict.fromkeys(mods))})" if mods else ""
    return f"{equip}-{body}{variant}" if equip else f"{body}{variant}"

def main():
    data = json.load(open(SRC, encoding="utf-8"))
    for x in data:
        x["nameZh"] = OVERRIDE.get(x["id"]) or translate(x["name"], x.get("equipment"))
    assert all(x.get("nameZh") for x in data), "有 entry 缺 nameZh"
    assert len(data) == 873, f"數量異常: {len(data)}"
    by_id = {x["id"]: x for x in data}
    assert by_id["Barbell_Squat"]["nameZh"] == "槓鈴-深蹲"
    assert by_id["Barbell_Deadlift"]["nameZh"] == "槓鈴-硬舉"
    json.dump(data, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"OK: wrote {len(data)} exercises with nameZh -> {OUT}")

if __name__ == "__main__":
    main()
