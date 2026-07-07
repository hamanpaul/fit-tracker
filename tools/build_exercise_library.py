#!/usr/bin/env python3
"""讀 tools/exercises.src.json，為每筆加 nameZh（token/片語級組合翻譯 + OVERRIDE 精修），
寫回 app/src/main/assets/exercises.json。family 不 bake（runtime 由 Kotlin 算）。

翻譯演算法（v2，issue #16）：
1. OVERRIDE 命中 → 直接用精修名。
2. 否則 name 正規化為小寫 token 序列（`/` `-` 視為空白），由長到短做片語比對：
   - EQUIP_WORDS：器材字。與 equipment 前綴同義 → 吞掉（避免「壺鈴-壺鈴擺盪」重複）；否則 inline 翻譯。
   - MODS：修飾詞 → 收進 `(…)` 後綴。
   - PHRASE：動作/部位/器物片語 → 翻譯進本體。
   - DROP：冠詞介係詞等填充字 → 丟棄。
   - KEEP：專有名詞/縮寫 → 保留指定寫法（品牌縮寫留英文，人名給慣用譯名）。
3. 產出後全量掃描：nameZh 含非 WHITELIST 的 [A-Za-z]{2,} token → 列出清單並 exit 1。
"""
import json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "exercises.src.json")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "exercises.json")

EQUIP = {
    "barbell": "槓鈴", "dumbbell": "啞鈴", "cable": "纜繩", "machine": "機械",
    "kettlebells": "壺鈴", "kettlebell": "壺鈴", "e-z curl bar": "EZ槓", "ez bar": "EZ槓",
    "body only": "徒手", "bands": "彈力帶", "exercise ball": "抗力球", "medicine ball": "藥球",
    "smith machine": "史密斯機", "other": "", "foam roll": "滾筒", None: "",
}

# name 內的器材字：翻譯 == equipment 前綴 → 吞掉；否則 inline 翻譯
EQUIP_WORDS = {
    "kettlebell": "壺鈴", "kettlebells": "壺鈴", "dumbbell": "啞鈴", "dumbbells": "啞鈴",
    "db": "啞鈴", "barbell": "槓鈴", "cable": "纜繩", "smith machine": "史密斯機",
    "medicine ball": "藥球", "exercise ball": "抗力球", "stability ball": "抗力球",
    "swiss ball": "抗力球", "physioball": "抗力球", "band": "彈力帶", "bands": "彈力帶",
    "resistance band": "彈力帶", "foam roll": "滾筒", "foam roller": "滾筒",
    "machine": "機械", "ez bar": "EZ槓", "bodyweight": "徒手", "freehand": "徒手",
}

MODS = {
    "seated": "坐姿", "standing": "站姿", "lying": "臥姿", "incline": "上斜",
    "decline": "下斜", "one arm": "單手", "single arm": "單手", "two arm": "雙手",
    "single leg": "單腿", "one leg": "單腿", "one legged": "單腿", "two legged": "雙腿",
    "double leg": "雙腿", "cross legged": "盤腿",
    "close grip": "窄握", "wide grip": "寬握", "medium grip": "中握",
    "reverse grip": "反握", "neutral grip": "對握", "hammer grip": "錘握",
    "reverse": "反向", "alternating": "交替", "alternate": "交替",
    "bent over": "俯身", "rope": "繩索", "smith": "史密斯機",
    "prone": "俯臥", "supine": "仰臥", "kneeling": "跪姿", "flat bench": "平凳",
    "behind the neck": "頸後", "behind the head": "頸後", "behind head": "頸後",
    "straight arm": "直臂", "bent arm": "屈臂", "bent knee": "屈膝",
    "straight leg": "直腿", "stiff leg": "直腿", "stiff legged": "直腿",
    "walking": "行走", "isometric": "等長", "low pulley": "低滑輪",
    "high pulley": "高滑輪", "on stability ball": "抗力球上",
    "on exercise ball": "抗力球上", "with bands": "彈力帶", "with band": "彈力帶",
    "with chains": "附鐵鏈", "against wall": "靠牆",
    "palms up": "掌心朝上", "palms down": "掌心朝下", "palm up": "掌心朝上",
    "palm down": "掌心朝下", "head down": "頭朝下", "eyes closed": "閉眼",
    "feet elevated": "墊高腳", "elevated": "墊高", "deficit": "赤字",
    "paused": "暫停", "tempo": "節奏", "explosive": "爆發", "dynamic": "動態",
    "advanced": "進階", "intermediate": "中階", "beginner": "初階",
    "heavy": "大重量", "olympic": "奧林匹克", "narrow stance": "窄站距",
    "wide stance": "寬站距", "sumo": "相撲", "quick": "快速",
    "suspended": "懸吊", "stationary": "固定式", "extended": "延伸",
    "pronated": "正握", "supinated": "反握", "facing down": "面朝下",
    "facing up": "面朝上", "facing": "面向", "face down": "面朝下",
    "face up": "面朝上",
}

PHRASE = {
    # ---- 推類 ----
    "incline bench press": "上斜臥推", "decline bench press": "下斜臥推",
    "bench press": "臥推", "floor press": "地板臥推", "chest press": "胸推",
    "shoulder press": "肩推", "overhead press": "過頭推", "military press": "軍事推舉",
    "push press": "借力推舉", "arnold press": "阿諾推舉", "pin press": "半程臥推",
    "leg press": "腿推", "pallof press": "帕洛夫推", "press": "推舉", "presses": "推舉",
    "push up": "伏地挺身", "pushup": "伏地挺身", "push ups": "伏地挺身",
    "pushups": "伏地挺身", "handstand push up": "倒立伏地挺身",
    "dip": "撐體", "dips": "撐體", "push": "推", "pushdown": "下壓",
    # ---- 拉類 ----
    "lat pulldown": "高位下拉", "pulldown": "下拉", "pulldowns": "下拉",
    "pull up": "引體向上", "pullup": "引體向上", "pull ups": "引體向上",
    "pullups": "引體向上", "chin up": "反握引體向上", "chin ups": "反握引體向上",
    "chins": "反握引體向上", "muscle up": "暴力上槓",
    "face pull": "面拉", "upright row": "直立划船", "row": "划船", "rows": "划船",
    "inverted row": "反向划船", "renegade row": "叛逆划船",
    "rack pull": "架上硬舉", "pull in": "收腿", "pullover": "仰臥拉舉",
    "pull apart": "拉開", "pull through": "臀後拉", "high pull": "高拉",
    "pull": "拉", "pulls": "拉", "shrug": "聳肩", "shrugs": "聳肩",
    # ---- 蹲/下肢 ----
    "front squat": "頸前蹲", "split squat": "分腿蹲", "overhead squat": "過頭蹲",
    "hack squat": "哈克深蹲", "goblet squat": "高腳杯深蹲", "jump squat": "深蹲跳",
    "squat jump": "深蹲跳", "pistol squat": "單腳蹲", "box squat": "箱式深蹲",
    "squat": "深蹲", "squats": "深蹲",
    "romanian deadlift": "羅馬尼亞硬舉", "stiff legged deadlift": "直腿硬舉",
    "sumo deadlift": "相撲硬舉", "deadlift": "硬舉", "deadlifts": "硬舉",
    "dead lift": "硬舉", "leg extension": "腿屈伸", "leg extensions": "腿屈伸",
    "leg curl": "腿彎舉", "leg curls": "腿彎舉", "lunge": "弓步蹲", "lunges": "弓步蹲",
    "lunge pass": "弓步傳球", "calf raise": "提踵", "calf raises": "提踵",
    "calf press": "腿推提踵", "step up": "登階", "step ups": "登階",
    "box jump": "跳箱", "depth jump": "深跳", "broad jump": "立定跳遠",
    "long jump": "立定跳遠", "vertical jump": "垂直跳", "tuck jump": "抱膝跳",
    "split jump": "分腿跳", "jump": "跳", "jumps": "跳",
    "hip thrust": "臀推", "glute bridge": "臀橋", "bridge": "橋式", "bridges": "橋式",
    "glute kickback": "臀部後踢", "kickback": "後踢", "good morning": "早安式",
    "hip raise": "抬臀", "butt lift": "臀橋", "butt ups": "抬臀",
    "pelvic tilt": "骨盆傾斜", "wall sit": "靠牆深蹲", "sissy squat": "西西深蹲",
    # ---- 奧舉/爆發/壺鈴 ----
    "clean and jerk": "挺舉", "clean and press": "上膊推舉", "power clean": "爆發上膊",
    "hang clean": "懸垂上膊", "muscle clean": "肌力上膊", "clean pull": "上膊拉",
    "clean": "上膊", "power snatch": "爆發抓舉", "hang snatch": "懸垂抓舉",
    "snatch pull": "抓舉拉", "snatch": "抓舉", "split jerk": "分腿挺",
    "power jerk": "爆發上挺", "push jerk": "借力上挺", "jerk": "上挺",
    "from blocks": "架上", "below knees": "膝下", "hang": "懸垂", "power": "爆發",
    "kettlebell swing": "壺鈴擺盪", "swing": "擺盪", "swings": "擺盪",
    "turkish get up": "土耳其起立", "get up": "起立", "getup": "起立",
    "windmill": "風車", "thruster": "深蹲推舉", "wall ball": "牆球",
    "ball slam": "砸球", "slam": "砸球", "bottoms up": "壺底朝上",
    # ---- 肩/臂 ----
    "lateral raise": "側平舉", "front raise": "前平舉", "rear delt": "後三角",
    "deltoid raise": "三角肌平舉", "laterals": "側平舉", "scaption": "肩胛面平舉",
    "raise": "上抬", "raises": "上抬",
    "preacher curl": "牧師椅彎舉", "hammer curl": "錘式彎舉", "drag curl": "貼身彎舉",
    "concentration curl": "集中彎舉", "spider curl": "蜘蛛彎舉",
    "zottman curl": "佐特曼彎舉", "wrist curl": "腕彎舉",
    "curl": "彎舉", "curls": "彎舉",
    "triceps extension": "三頭伸展", "tricep extension": "三頭伸展",
    "skull crusher": "三頭碎顱式", "skullcrusher": "三頭碎顱式",
    "triceps": "三頭", "tricep": "三頭", "biceps": "二頭", "bicep": "二頭",
    "extension": "伸展", "extensions": "伸展",
    "fly": "飛鳥", "flye": "飛鳥", "flyes": "飛鳥", "flys": "飛鳥",
    "crossover": "交叉", "iron cross": "鐵十字", "crosses": "交叉",
    "preacher": "牧師椅", "hammer": "錘式", "concentration": "集中",
    # ---- 核心 ----
    "crunch": "捲腹", "crunches": "捲腹", "sit up": "仰臥起坐", "situp": "仰臥起坐",
    "sit ups": "仰臥起坐", "plank": "棒式", "side plank": "側棒式",
    "russian twist": "俄羅斯轉體", "twist": "轉體", "twists": "轉體",
    "leg raise": "抬腿", "leg raises": "抬腿", "knee raise": "抬膝",
    "knee raises": "抬膝", "ab roller": "健腹輪", "ab rollout": "腹肌滾輪",
    "rollout": "滾輪", "roller": "滾輪", "dead bug": "死蟲式", "bird dog": "鳥狗式",
    "mountain climber": "登山者", "mountain climbers": "登山者",
    "flutter kicks": "打水踢腿", "scissor kick": "剪刀踢",
    "heel touchers": "碰觸腳跟", "toe touchers": "觸趾捲腹", "v up": "V字起坐",
    "jackknife": "折刀捲腹", "side bend": "側彎", "bend": "彎身", "bends": "彎身",
    "woodchopper": "伐木", "wood chop": "伐木", "chop": "伐木",
    "knee tuck": "收膝", "tuck": "屈體", "tucks": "屈體", "sit out": "轉髖撐",
    "hip flexor": "髖屈肌", "rotation": "旋轉", "rotations": "旋轉",
    "external rotation": "外旋", "internal rotation": "內旋",
    "adduction": "內收", "adductions": "內收", "abduction": "外展",
    "abductions": "外展", "flexion": "屈曲", "pronation": "旋前",
    "supination": "旋後", "wipers": "雨刷式", "cocoons": "繭式捲腹",
    "crucifix": "十字支撐", "squeezes": "夾緊",
    # ---- 伸展/有氧/敏捷 ----
    "stretch": "伸展", "stretches": "伸展", "smr": "肌筋膜放鬆",
    "foam rolling": "滾筒放鬆", "circles": "繞環", "circle": "繞環",
    "arm circles": "手臂繞環", "hip circles": "髖繞環",
    "treadmill": "跑步機", "running": "跑步", "run": "跑步", "jog": "慢跑",
    "jogging": "慢跑", "sprint": "衝刺", "sprints": "衝刺",
    "bicycling": "騎自行車", "bike": "自行車", "air bike": "空中腳踏車",
    "elliptical": "橢圓機", "rowing": "划船機", "jump rope": "跳繩",
    "rope jumping": "跳繩", "skating": "滑冰", "swimming": "游泳",
    "walk": "行走", "crawl": "爬行", "bear crawl": "熊爬", "carry": "負重行走",
    "farmers walk": "農夫走路", "farmer's walk": "農夫走路",
    "suitcase carry": "單邊負重行走", "hop": "單腳跳", "hops": "單腳跳",
    "bound": "跨跳", "bounding": "跨跳", "leap": "跳躍", "skip": "跳步",
    "skipping": "跳步", "shuffle": "滑步", "slide": "滑行", "slides": "滑行",
    "drill": "訓練", "drills": "訓練", "warm up": "熱身", "warmup": "熱身",
    "butt kicks": "踢臀跑", "high knees": "高抬腿", "frog hops": "蛙跳",
    "frog": "青蛙", "carioca": "卡里奧卡步", "180's": "180度跳轉",
    "fast": "快速", "acceleration": "加速",
    # ---- 部位 ----
    "chest": "胸", "back": "背", "lats": "背闊肌", "lat": "背闊",
    "latissimus dorsi": "背闊肌", "shoulder": "肩", "shoulders": "肩",
    "trap": "斜方肌", "traps": "斜方肌", "neck": "頸", "arm": "手臂",
    "arms": "手臂", "forearm": "前臂", "forearms": "前臂",
    "wrist": "手腕", "wrists": "手腕", "elbow": "手肘", "elbows": "手肘",
    "leg": "腿", "legs": "腿", "legged": "腿", "thigh": "大腿", "thighs": "大腿",
    "hamstring": "腿後肌", "hamstrings": "腿後肌", "ham": "腿後肌",
    "quad": "股四頭肌", "quads": "股四頭肌", "quadriceps": "股四頭肌",
    "glute": "臀", "glutes": "臀", "butt": "臀", "hip": "髖", "hips": "髖",
    "calf": "小腿", "calves": "小腿", "shin": "脛", "tibialis": "脛前肌",
    "ankle": "腳踝", "ankles": "腳踝", "knee": "膝", "knees": "膝",
    "toe": "腳尖", "toes": "腳尖", "heel": "腳跟", "head": "頭", "body": "身體",
    "torso": "軀幹", "spine": "脊椎", "core": "核心", "abs": "腹肌", "ab": "腹",
    "abdominal": "腹部", "oblique": "腹斜肌", "obliques": "腹斜肌",
    "groin": "鼠蹊", "adductor": "內收肌", "adductors": "內收肌",
    "abductor": "外展肌", "abductors": "外展肌", "deltoid": "三角肌",
    "delt": "三角肌", "pectoral": "胸肌", "rhomboids": "菱形肌",
    "erectors": "豎脊肌", "flexor": "屈肌", "flexors": "屈肌",
    "rotator cuff": "旋轉肌袖", "brachialis": "肱肌", "peroneals": "腓骨肌",
    "iliotibial tract": "髂脛束", "sternum": "胸骨", "anterior": "前側",
    "posterior": "後側", "chin": "下巴", "hands": "手", "hand": "手",
    "handed": "手", "palms": "掌", "palm": "掌", "finger": "手指",
    "fingers": "手指", "foot": "足", "feet": "腳",
    # ---- 方位/形容 ----
    "side": "側", "front": "前", "rear": "後", "upper": "上", "lower": "下",
    "top": "頂部", "bottom": "底部", "middle": "中", "mid": "中位",
    "inner": "內側", "outer": "外側", "cross": "交叉", "cross body": "跨體",
    "overhead": "過頭", "behind the back": "背後", "behind": "後方",
    "above": "高於", "below": "低於", "between": "之間", "through": "穿過",
    "around": "繞", "over": "越過", "up": "向上", "ups": "向上", "down": "向下",
    "out": "向外", "downward": "向下", "upward": "向上", "linear": "直線",
    "lateral": "側向", "diagonal": "對角", "backward": "後退",
    "backwards": "後退", "forward": "前進", "vertical": "垂直",
    "double": "雙", "triple": "三次", "one": "單", "two": "雙", "three": "三",
    "half": "半程", "full": "全程", "partial": "半程", "partials": "半程",
    "single": "單邊", "multiple": "多次", "open": "打開", "close": "閉合",
    "wide": "寬", "narrow": "窄", "high": "高", "low": "低", "long": "長",
    "short": "短", "big": "大", "medium": "中等", "all fours": "四足跪姿",
    "split": "分腿", "straight": "直", "stiff": "僵直", "bent": "屈體",
    "upright": "直立", "inverted": "倒置", "hanging": "懸吊",
    "isolated": "孤立", "assisted": "輔助", "resisted": "阻力",
    "resistance": "阻力", "static": "靜態", "natural": "自然", "iso": "等長",
    "kipping": "擺盪式", "plyo": "增強式", "plyometric": "增強式",
    "weighted": "負重", "bodyweight": "徒手", "depth": "深度", "speed": "速度",
    "load": "負重", "range": "行程", "motion": "動作", "stance": "站距",
    "positions": "位置", "position": "姿勢", "part": "段", "point": "點",
    "series": "系列", "progression": "進階", "moving": "移動", "mixed": "混合",
    "stride": "跨步", "step": "踏步", "steps": "踏步",
    # ---- 器物/場地 ----
    "floor": "地板", "wall": "牆", "bench": "凳", "chair": "椅子", "box": "跳箱",
    "platform": "平台", "blocks": "架", "rack": "架", "sled": "雪橇",
    "atlas stones": "阿特拉斯石", "atlas stone": "阿特拉斯石", "stone": "石",
    "stones": "石", "tire": "輪胎", "log": "圓木", "axle": "軸槓", "keg": "酒桶",
    "yoke": "軛架", "harness": "拖曳帶", "landmine": "地雷管", "hurdle": "跨欄",
    "cone": "角錐", "ladder": "繩梯", "trainer": "訓練器",
    "balance board": "平衡板", "balance": "平衡", "ball": "球", "bar": "槓",
    "bars": "槓", "parallel bar": "雙槓", "parallel": "平行", "plate": "槓片",
    "board": "板", "chains": "鐵鏈", "chain": "鐵鏈", "ropes": "繩",
    "battling ropes": "戰繩", "straps": "助握帶", "strap": "助握帶",
    "handle": "把手", "handles": "把手", "pulley": "滑輪", "pins": "保護槓",
    "pin": "保護槓", "towel": "毛巾", "bag": "沙袋", "wheel": "輪",
    "cambered": "弧形槓", "rickshaw": "人力車架", "prowler": "雪橇",
    "sandbag": "沙袋", "jammer": "推撐架", "ring": "吊環", "rings": "吊環",
    "leverage": "槓桿式", "stairs": "階梯", "mill": "階梯機", "car": "汽車",
    "ceiling": "天花板", "world": "世界", "worlds": "世界",
    # ---- 動詞/其他 ----
    "hold": "支撐", "holds": "支撐", "lift": "上舉", "lifts": "上舉",
    "kick": "踢", "kicks": "踢", "punch": "出拳", "throw": "拋擲", "toss": "拋擲",
    "pass": "傳球", "flip": "翻轉", "drag": "拖行", "drags": "拖行",
    "drop": "下放", "catch": "接", "thrust": "推挺", "pinch": "捏握",
    "grab": "抓握", "squeeze": "夾緊", "spread": "外展", "splits": "劈腿",
    "roll": "滾動", "rolls": "滾動", "climb": "攀爬",
    "hyperextension": "背屈伸", "hyperextensions": "背屈伸",
    "pushoff": "蹬推", "push off": "蹬推", "touch": "碰觸", "touches": "碰觸",
    "reach": "延伸", "stand": "站立", "sit": "坐", "march": "踏步",
    "marching": "踏步", "hug": "環抱", "shot": "投擲", "shotput": "鉛球",
    "start": "起跑", "technique": "技術", "exercise": "運動",
    "response": "反應", "recovery": "恢復", "activation": "啟動",
    "mobility": "活動度", "release": "放開", "return": "回位",
    "delivery": "交付", "looking": "看向", "rocking": "搖擺",
    "seesaw": "蹺蹺板式", "figure": "字型", "scoop": "鏟式",
    "guillotine": "斷頭台", "judo": "柔道", "butterfly": "蝴蝶機夾胸",
    "powerlifting": "力量舉式", "anti gravity": "反重力",
    "around the worlds": "繞世界", "car drivers": "方向盤轉舉",
    "cat": "貓式", "child's pose": "嬰兒式", "circus bell": "馬戲團啞鈴",
    "clock": "時鐘", "donkey": "驢式", "gorilla": "大猩猩式",
    "groiners": "鼠蹊開跨", "inchworm": "毛毛蟲爬行",
    "frankenstein": "科學怪人式", "heaving": "借力", "muscle": "肌肉",
    "hack": "哈克", "locust": "蝗蟲式", "monster": "怪獸", "claw": "爪",
    "para": "並列", "pirate": "海盜", "ships": "船", "dead": "直膝",
    "pike": "屈體", "handstand": "倒立", "sides": "兩側", "superman": "超人式",
    "vacuum": "真空收縮", "stomach": "腹部",
}

DROP = {"the", "a", "an", "of", "with", "and", "to", "from", "on", "in", "for",
        "your", "into", "at", "or", "using", "while", "as", "by", "via",
        "against", "across", "alternative", "style", "version", "variation",
        "grip", "attachment", "off", "no", "it"}

KEEP = {"ez": "EZ", "trx": "TRX", "bosu": "BOSU", "rdl": "RDL", "jm": "JM",
        "v": "V", "t": "T", "y": "Y", "l": "L", "w": "W", "x": "X", "i": "I",
        "svend": "斯文德", "zercher": "澤奇", "jefferson": "傑佛遜",
        "arnold": "阿諾", "bradford": "布拉德福德", "cuban": "古巴",
        "romanian": "羅馬尼亞", "bulgarian": "保加利亞", "russian": "俄羅斯",
        "turkish": "土耳其", "scott": "史考特", "tate": "泰特",
        "gironda": "吉隆達", "pallof": "帕洛夫", "sots": "索茨",
        "anderson": "安德森", "zottman": "佐特曼", "zone": "區間"}

# nameZh 允許殘留的英文縮寫（比對時不分大小寫；亦為 ExerciseNameZhTest 白名單）
WHITELIST = {"ez", "trx", "bosu", "rdl", "jm"}

OVERRIDE = {
    # ---- v2 既有精修（§6 常用動作），全數保留 ----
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
    # ---- issue #16 長尾精修（規則無法組出自然譯名者）----
    "Bradford_Rocky_Presses": "槓鈴-布拉德福德推舉(頸前後交替)",
    "Conans_Wheel": "柯南之輪(負重繞行)",
    "Dancers_Stretch": "舞者伸展",
    "Iron_Crosses_stretch": "鐵十字伸展",
    "Janda_Sit-Up": "徒手-揚達仰臥起坐",
    "London_Bridges": "倫敦橋互拉",
    "Otis-Up": "仰臥起坐推舉",
    "Piriformis-SMR": "滾筒-梨狀肌肌筋膜放鬆",
    "Platform_Hamstring_Slides": "平台腿後肌滑行",
    "Plie_Dumbbell_Squat": "啞鈴-芭蕾蹲(寬站距)",
    "Power_Stairs": "力量階梯",
    "Prone_Manual_Hamstring": "俯臥同伴阻力腿後彎舉",
    "Prowler_Sprint": "雪橇衝刺",
    "Pullups": "徒手-引體向上",
    "Pushups_Close_and_Wide_Hand_Positions": "徒手-伏地挺身(窄距與寬距)",
    "Pyramid": "抗力球-金字塔式",
    "Rack_Delivery": "槓鈴-翻槓上架",
    "Rack_Pulls": "槓鈴-架上硬舉",
    "Recumbent_Bike": "機械-臥式自行車",
    "Return_Push_from_Stance": "藥球-站姿回推",
    "Ring_Dips": "吊環撐體",
    "Rocket_Jump": "徒手-火箭跳",
    "Rocking_Standing_Calf_Raise": "槓鈴-搖擺式站姿提踵",
    "Rocky_Pull-Ups_Pulldowns": "洛基引體向上(前後交替)",
    "Rope_Climb": "爬繩",
    "Round_The_World_Shoulder_Stretch": "肩部環繞伸展",
    "Runners_Stretch": "跑者伸展",
    "Sandbag_Load": "沙袋裝載",
    "Scapular_Pull-Up": "肩胛引體向上",
    "Scissors_Jump": "徒手-剪刀跳",
    "Seated_Good_Mornings": "槓鈴-坐姿早安式",
    "Seated_Leg_Tucks": "徒手-坐姿收腿捲腹",
    "Seated_One-arm_Cable_Pulley_Rows": "纜繩-坐姿單手滑輪划船",
    "See-Saw_Press_Alternating_Side_Press": "啞鈴-蹺蹺板推舉(交替)",
    "Shotgun_Row": "纜繩-單手獵槍划船",
    "Single-Leg_Hop_Progression": "單腿跳進階",
    "Sledgehammer_Swings": "大錘掄擊輪胎",
    "Spell_Caster": "啞鈴-施法者轉體",
    "Spider_Crawl": "徒手-蜘蛛爬行",
    "Spinal_Stretch": "脊椎伸展",
    "Squat_with_Plate_Movers": "槓鈴-深蹲接推槓片",
    "Stairmaster": "機械-樓梯機",
    "Standing_Dumbbell_Straight-Arm_Front_Delt_Raise_Above_Head": "啞鈴-站姿直臂前平舉過頭",
    "Standing_Gastrocnemius_Calf_Stretch": "站姿腓腸肌伸展",
    "Standing_Hip_Flexors": "站姿髖屈肌伸展",
    "Standing_Soleus_And_Achilles_Stretch": "站姿比目魚肌與跟腱伸展",
    "Standing_Towel_Triceps_Extension": "徒手-站姿毛巾三頭伸展",
    "Star_Jump": "徒手-星形跳",
    "Step_Mill": "機械-階梯機",
    "Stomach_Vacuum": "徒手-腹部真空收縮",
    "Superman": "徒手-超人式",
    "Suspended_Fallout": "懸吊前倒支撐",
    "The_Straddle": "跨坐體前屈伸展",
    "Trail_Running_Walking": "越野跑走",
    "Underhand_Cable_Pulldowns": "纜繩-下拉(反握)",
    "Upper_Back-Leg_Grab": "坐姿抱腿上背伸展",
    "Wind_Sprints": "徒手-間歇衝刺",
    "Windmills": "臥姿風車擺腿",
    "Worlds_Greatest_Stretch": "世界最佳伸展",
    "Zottman_Preacher_Curl": "啞鈴-佐特曼牧師椅彎舉",
    # ---- 器材與 name 打架的冗餘修飾精修 ----
    "Bodyweight_Flyes": "EZ槓-徒手滑動飛鳥",
    "Close-Grip_EZ_Bar_Curl": "EZ槓-彎舉(窄握)",
    "Decline_EZ_Bar_Triceps_Extension": "EZ槓-三頭伸展(下斜)",
    "Lying_Close-Grip_Barbell_Triceps_Press_To_Chin": "EZ槓-臥姿窄握三頭伸展至下巴",
    "Reverse_Barbell_Preacher_Curls": "EZ槓-反握牧師椅彎舉",
    "Hyperextensions_With_No_Hyperextension_Bench": "徒手-無凳背屈伸",
    "Lying_Bent_Leg_Groin": "臥姿屈膝鼠蹊伸展",
    "Lying_Glute": "徒手-臥姿臀部伸展",
    "Seated_Head_Harness_Neck_Resistance": "坐姿頭帶頸部訓練",
    "Barbell_Squat_To_A_Bench": "槓鈴-坐凳深蹲",
    "90_90_Hamstring": "徒手-90/90腿後肌伸展",
    "Chest_Push_with_Run_Release": "藥球-胸推放球起跑",
    # ---- 2026-07-07 全量品質複審修正（768 筆逐筆審校，104 筆語序/意義/資訊丟失修正）----
    "Mixed_Grip_Chin": "引體向上(正反握)",
    "Neck_Press": "槓鈴-頸前臥推(斷頭台)",
    "Pin_Presses": "槓鈴-架上臥推(保護槓)",
    "Posterior_Tibialis_Stretch": "脛後肌伸展",
    "One_Arm_Against_Wall": "單手靠牆背闊肌伸展",
    "One_Half_Locust": "半蝗蟲式(單腿)",
    "One_Knee_To_Chest": "單膝抱胸伸展",
    "One-Arm_Open_Palm_Kettlebell_Clean": "壺鈴-上膊(單手開掌)",
    "Open_Palm_Kettlebell_Clean": "壺鈴-上膊(開掌)",
    "One-Arm_Kettlebell_Military_Press_To_The_Side": "壺鈴-軍事推舉(單手側向)",
    "Push-Ups_With_Feet_On_An_Exercise_Ball": "抗力球-伏地挺身(腳置球上)",
    "Push-Ups_-_Close_Triceps_Position": "徒手-伏地挺身(窄距三頭)",
    "Seated_Flat_Bench_Leg_Pull-In": "徒手-收腿(坐姿平凳)",
    "Running_Treadmill": "機械-跑步(跑步機)",
    "One-Arm_Side_Laterals": "啞鈴-側平舉(單手)",
    "Seated_Side_Lateral_Raise": "啞鈴-側平舉(坐姿)",
    "Side_Lateral_Raise": "啞鈴-側平舉",
    "Side_Laterals_to_Front_Raise": "啞鈴-側平舉接前平舉",
    "Push_Up_to_Side_Plank": "徒手-伏地挺身接側棒式",
    "Push-Up_Wide": "徒手-伏地挺身(寬距)",
    "Oblique_Crunches_-_On_The_Floor": "徒手-腹斜肌捲腹(地板)",
    "On-Your-Back_Quad_Stretch": "股四頭肌伸展(仰臥)",
    "On_Your_Side_Quad_Stretch": "股四頭肌伸展(側臥)",
    "Side_To_Side_Chins": "徒手-反握引體向上(左右交替)",
    "Side_to_Side_Box_Shuffle": "跳箱左右滑步",
    "Single-Arm_Linear_Jammer": "槓鈴-地雷管爆發推舉(單手)",
    "Single-Cone_Sprint_Drill": "單角錐衝刺訓練",
    "Sled_Drag_-_Harness": "雪橇拖行(拖曳帶)",
    "Snatch_from_Blocks": "槓鈴-架上抓舉",
    "Standing_Barbell_Press_Behind_Neck": "槓鈴-頸後推舉(站姿)",
    "Standing_Front_Barbell_Raise_Over_Head": "槓鈴-前平舉過頭(站姿)",
    "Standing_Olympic_Plate_Hand_Squeeze": "奧林匹克槓片捏握(站姿)",
    "Standing_One-Arm_Dumbbell_Curl_Over_Incline_Bench": "啞鈴-上斜凳彎舉(站姿單手)",
    "Standing_Palm-In_One-Arm_Dumbbell_Press": "啞鈴-推舉(站姿單手掌心朝內)",
    "Standing_Palms-In_Dumbbell_Press": "啞鈴-推舉(站姿掌心朝內)",
    "Straight_Raises_on_Incline_Bench": "槓鈴-直臂前平舉(上斜凳)",
    "T-Bar_Row_with_Handle": "槓鈴-T槓划船(附把手)",
    "Trap_Bar_Deadlift": "六角槓-硬舉",
    "Wide-Grip_Rear_Pull-Up": "徒手-頸後引體向上(寬握)",
    "Wide_Stance_Stiff_Legs": "槓鈴-直腿硬舉(寬站距)",
    "Wrist_Rotations_with_Straight_Bar": "槓鈴-手腕旋轉(直槓)",
    "Dumbbell_Squat_To_A_Bench": "啞鈴-深蹲(至凳)",
    "Elbow_to_Knee": "徒手-手肘碰膝",
    "Elbows_Back": "手肘後拉",
    "Elevated_Back_Lunge": "槓鈴-後弓步蹲(墊高)",
    "Extended_Range_One-Arm_Kettlebell_Floor_Press": "壺鈴-地板臥推(單手延伸行程)",
    "Flat_Bench_Leg_Pull-In": "徒手-收腿(平凳)",
    "Front_Barbell_Squat_To_A_Bench": "槓鈴-前深蹲(至凳)",
    "Front_Cone_Hops_or_hurdle_hops": "前角錐單腳跳(或跨欄單腳跳)",
    "Front_Squat_Clean_Grip": "槓鈴-頸前深蹲(上膊握)",
    "Front_Squats_With_Two_Kettlebells": "壺鈴-前深蹲(雙壺)",
    "Full_Range-Of-Motion_Lat_Pulldown": "纜繩-高位下拉(全行程)",
    "Good_Morning_off_Pins": "槓鈴-早安式(保護槓起始)",
    "Gorilla_Chin_Crunch": "徒手-大猩猩式引體捲腹",
    "Hyperextensions_Back_Extensions": "背屈伸(背伸展)",
    "IT_Band_and_Glute_Stretch": "髂脛束臀部伸展",
    "Incline_Bench_Pull": "槓鈴-俯臥划船(上斜凳)",
    "Incline_Dumbbell_Bench_With_Palms_Facing_In": "啞鈴-臥推(上斜對握)",
    "Inverted_Row_with_Straps": "反向划船(懸吊帶)",
    "Isometric_Neck_Exercise_-_Front_And_Back": "徒手-頸運動前後(等長)",
    "Jackknife_Sit-Up": "徒手-折刀式仰臥起坐",
    "Jerk_Dip_Squat": "槓鈴-上挺預蹲",
    "Jogging_Treadmill": "機械-跑步機慢跑",
    "Kettlebell_Dead_Clean": "壺鈴-靜止上膊(地面起)",
    "Kettlebell_Figure_8": "壺鈴-8字繞環",
    "Kettlebell_Pass_Between_The_Legs": "壺鈴-胯下傳遞",
    "Knee_Across_The_Body": "膝跨身體伸展",
    "Knee_Hip_Raise_On_Parallel_Bars": "徒手-抬膝抬髖(平行槓)",
    "Landmine_Linear_Jammer": "槓鈴-地雷管直線爆發推舉",
    "Leg-Over_Floor_Press": "壺鈴-地板臥推(跨腿)",
    "Leg_Pull-In": "徒手-收腿",
    "Low_Pulley_Row_To_Neck": "纜繩-划船至頸(低滑輪)",
    "Lunge_Pass_Through": "壺鈴-弓步胯下傳遞",
    "3_4_Sit-Up": "徒手-3/4仰臥起坐",
    "Ab_Crunch_Machine": "機械-捲腹",
    "Ankle_On_The_Knee": "腳踝置膝伸展",
    "Backward_Medicine_Ball_Throw": "藥球-向後拋擲",
    "Ball_Leg_Curl": "抗力球-腿彎舉",
    "Barbell_Ab_Rollout_-_On_Knees": "槓鈴-腹肌滾輪(跪姿)",
    "Barbell_Rollout_from_Bench": "槓鈴-腹肌滾輪(凳上)",
    "Barbell_Shrug_Behind_The_Back": "槓鈴-聳肩(背後)",
    "Bent_Over_Dumbbell_Rear_Delt_Raise_With_Head_On_Bench": "啞鈴-後三角平舉(俯身頭靠凳)",
    "Bent_Over_Low-Pulley_Side_Lateral": "纜繩-側平舉(俯身低滑輪)",
    "Bent_Over_Two-Dumbbell_Row_With_Palms_In": "啞鈴-雙划船(俯身對握)",
    "Board_Press": "槓鈴-墊板臥推",
    "Bottoms-Up_Clean_From_The_Hang_Position": "壺鈴-壺底朝上上膊(懸垂)",
    "Bottoms_Up": "徒手-舉腿抬臀",
    "Butt_Lift_Bridge": "徒手-臀橋",
    "Calf-Machine_Shoulder_Shrug": "機械-聳肩(提踵機)",
    "Calf_Press_On_The_Leg_Press_Machine": "機械-提踵(腿推機)",
    "Calf_Stretch_Elbows_Against_Wall": "小腿伸展(手肘靠牆)",
    "Calf_Stretch_Hands_Against_Wall": "小腿伸展(手扶牆)",
    "Chair_Upper_Body_Stretch": "椅子上半身伸展",
    "Chest_Push_from_3_point_stance": "藥球-胸推(三點站姿)",
    "Chest_Push_single_response": "藥球-胸推(單次反應)",
    "Clean_from_Blocks": "槓鈴-上膊(架上)",
    "Close-Grip_Push-Up_off_of_a_Dumbbell": "徒手-伏地挺身(窄握啞鈴上)",
    "Cross_Over_-_With_Bands": "彈力帶-交叉夾胸(彈力帶)",
    "Crunch_-_Legs_On_Exercise_Ball": "徒手-捲腹(腿置抗力球)",
    "Decline_Close-Grip_Bench_To_Skull_Crusher": "槓鈴-臥推接碎顱式(下斜窄握)",
    "Downward_Facing_Balance": "抗力球-面朝下平衡",
    "Drop_Push": "落下爆發伏地挺身",
}

MAX_PHRASE_LEN = 4


def norm_tokens(name: str):
    low = name.lower().replace("/", " ").replace("-", " ")
    return re.findall(r"[a-z0-9']+", low)


def translate(name: str, equipment) -> str:
    equip = EQUIP.get((equipment or "").lower(), "")
    toks = norm_tokens(name)
    out, mods = [], []
    i = 0
    while i < len(toks):
        matched = False
        for length in range(min(MAX_PHRASE_LEN, len(toks) - i), 0, -1):
            ph = " ".join(toks[i:i + length])
            if ph in EQUIP_WORDS:
                if EQUIP_WORDS[ph] != equip:
                    out.append(EQUIP_WORDS[ph])
                i += length
                matched = True
                break
            if ph in MODS:
                mods.append(MODS[ph])
                i += length
                matched = True
                break
            if ph in PHRASE:
                out.append(PHRASE[ph])
                i += length
                matched = True
                break
        if not matched:
            tok = toks[i]
            if tok in DROP:
                pass
            elif tok in KEEP:
                out.append(KEEP[tok])
            else:
                out.append(tok)  # 未翻 token 原樣留下，由 fail-on-untranslated 攔
            i += 1
    body = "".join(out)
    variant = f"({''.join(dict.fromkeys(mods))})" if mods else ""
    return f"{equip}-{body}{variant}" if equip else f"{body}{variant}"


def residual_latin(zh: str):
    """nameZh 中非白名單的 [A-Za-z]{2,} token（含 ' 連字）。"""
    return [t for t in re.findall(r"[A-Za-z][A-Za-z']+", zh) if t.lower() not in WHITELIST]


def main():
    data = json.load(open(SRC, encoding="utf-8"))
    ids = {x["id"] for x in data}
    missing = [k for k in OVERRIDE if k not in ids]
    assert not missing, f"OVERRIDE key 不存在於 src（打錯字？）: {missing}"
    for x in data:
        x["nameZh"] = OVERRIDE.get(x["id"]) or translate(x["name"], x.get("equipment"))
    fails = [(x["id"], x["name"], x["nameZh"], residual_latin(x["nameZh"]))
             for x in data if residual_latin(x["nameZh"])]
    if fails:
        print(f"FAIL: {len(fails)} 筆 nameZh 殘留非白名單英文 token：", file=sys.stderr)
        for fid, name, zh, toks in fails:
            print(f"  {fid} | {name} | {zh} | {toks}", file=sys.stderr)
        sys.exit(1)
    assert all(x.get("nameZh") for x in data), "有 entry 缺 nameZh"
    assert len(data) == 873, f"數量異常: {len(data)}"
    by_id = {x["id"]: x for x in data}
    assert by_id["Barbell_Squat"]["nameZh"] == "槓鈴-深蹲"
    assert by_id["Barbell_Deadlift"]["nameZh"] == "槓鈴-硬舉"
    assert by_id["Alternating_Hang_Clean"]["nameZh"] == "壺鈴-懸垂上膊(交替)"
    assert by_id["Ab_Roller"]["nameZh"] == "健腹輪"
    assert by_id["Behind_Head_Chest_Stretch"]["nameZh"] == "胸伸展(頸後)"
    json.dump(data, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"OK: wrote {len(data)} exercises with nameZh -> {OUT}")


if __name__ == "__main__":
    main()
