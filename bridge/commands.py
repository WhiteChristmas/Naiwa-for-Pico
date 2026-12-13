"""Deterministic requests that never need a model or cloud speech."""
from datetime import datetime
import re


HELP = "试试“先挥手，再鼓掌两次，最后鞠躬”，或让我跳个舞、说口头禅，也可以问时间、查看记忆或查任务进度。"
SIGNATURE = "嘎嘎滴辣虾！"
DANCE = "左扭扭，右扭扭，嘎嘎滴辣虾！"
PERFORMANCES = {"gaga": SIGNATURE, "dance": DANCE}

# A non-verbal cue produces a caption and a timed pose. The session remains
# interruptible for the whole gesture, even with speech synthesis disabled.
GESTURES = {
    "listen": (2.6, "耳朵竖起来啦。", ("做个听的动作", "侧耳倾听", "装作在听")),
    "think": (3.2, "让我想想……", ("装作思考", "做个思考的动作", "假装思考")),
    "work": (1.8, "忙起来了！", ("假装工作", "装忙", "假装忙碌")),
    "talk": (1.6, "比比口型。", ("假装说话", "对口型")),
    "chat": (1.9, "聊起来啦。", ("假装聊天", "做个聊天的动作")),
    "explain": (2.2, "请看这里！", ("假装讲解", "做个讲解的动作")),
    "shrink": (2.1, "缩成一小团。", ("缩成一团", "缩缩脖子", "缩一下")),
    "shy": (2.8, "嘿嘿，有点不好意思。", ("害羞", "害羞一下", "害羞一个")),
    "puzzle": (2.6, "咦？", ("挠头", "挠挠头", "挠个头")),
    "shrug": (2.2, "我也不知道呀。", ("摊手", "摊摊手", "耸耸肩", "摊守")),
    "proud": (2.6, "那当然啦！", ("得意一下", "得瑟一下", "叉腰", "叉个腰")),
    "sneeze": (1.8, "啊嚏！", ("打喷嚏", "打个喷嚏")),
    "shiver": (2.1, "好冷呀。", ("发抖", "打个哆嗦", "抖一抖")),
    "robot": (3.2, "咔哒，咔哒。", ("机械舞", "跳机械舞", "跳个机械舞", "学机器人", "机械5", "跳机械5", "跳个机械5")),
    "disco": (3.4, "跟我一起摇！", ("迪斯科", "跳迪斯科", "跳个迪斯科", "蹦迪")),
    "wave": (2.4, "嗨，我在这儿！", ("挥手", "挥挥手", "挥个手", "招手", "招招手", "拜拜")),
    "hello": (2.6, "两只手都举起来啦！", ("举起双手", "双手挥一挥", "举手", "举双手", "双手打招呼")),
    "clap": (2.4, "给你鼓掌！", ("鼓掌", "拍拍手", "拍手", "鼓鼓掌", "鼓个掌")),
    "hug": (2.8, "来，抱抱～", ("抱抱", "抱抱我", "抱一个", "来个拥抱", "抱一下", "张开双臂")),
    "salute": (2.1, "收到！", ("敬礼", "敬个礼", "敬个军礼", "进礼", "进个礼")),
    "fly": (3., "准备起飞！", ("学小鸟", "飞一个", "展翅", "小飞机", "飞一飞")),
    "wink": (1.6, "眨眨眼～", ("眨眼", "眨个眼", "眨眨眼", "抛个媚眼")),
    "nod": (1.2, "嗯嗯！", ("点头", "点点头", "点个头")),
    "shake": (1.6, "不不不～", ("摇头", "摇摇头", "摇个头")),
    "stretch": (3.1, "伸个懒腰～", ("伸懒腰", "伸个懒腰", "打哈欠", "打个哈欠")),
    "sleep": (4.4, "呼噜……", ("打个盹", "睡一会", "睡一会儿", "装睡")),
    "bow": (2.1, "给你鞠个躬！", ("鞠躬", "鞠个躬", "鞠一躬", "谢幕", "去躬")),
    "march": (4., "一二，一二！", ("踏步", "原地踏步", "走两步")),
    "kick": (1.7, "嘿！", ("踢腿", "踢踢腿", "踢个腿")),
    "stomp": (1.8, "咚咚！", ("跺脚", "跺跺脚", "跺个脚")),
    "jump": (1.5, "蹦！", ("跳一下", "跳一跳", "蹦一下", "蹦一蹦", "跳起来")),
    "pat": (1.8, "拍拍小肚皮。", ("拍肚皮", "拍拍肚皮", "拍拍肚子", "拍肚子", "派肚皮")),
    "rub": (2., "搓搓小手～", ("搓手", "搓搓手", "搓搓小手")),
    "sway": (2.3, "左摇右摆～", ("摇摆", "摇一摇", "扭扭腰", "摇摇摆摆")),
    "peek": (3.4, "让我瞅瞅。", ("左顾右盼", "看看周围", "东张西望")),
    "surprise": (1.4, "哇！", ("吓一跳", "装惊讶", "惊讶一下")),
    "laugh": (2.8, "哈哈哈哈！", ("笑一个", "笑一笑", "大笑", "哈哈大笑")),
    "cheer": (2.6, "好耶！", ("庆祝一下", "欢呼", "加油")),
}
SHOW = ("wink", "wave", "clap", "salute", "march", "fly", "hug", "bow")


_PET_NAME = re.compile(r"^小?奶[蛙哇娃]")


def normalize_cue(text):
    cue = re.sub(r"[\s，。！？、,.!?~～]", "", text)
    cue = _PET_NAME.sub("", cue)
    cue = re.sub(r"^(?:请你|请|你能不能|你会不会|你会|你能|给我)", "", cue)
    return cue.removesuffix("吗").removesuffix("吧")


_MOVES = {phrase: name for name, (_, _, phrases) in GESTURES.items() for phrase in phrases}
_COUNTS = dict(zip("一二三四五", range(1, 6)), 两=2)


def gesture_sequence(text):
    cue = normalize_cue(text)
    if cue in ("表演一套动作", "表演一套", "来套动作", "来一套动作", "表演一下", "/show"):
        return SHOW
    # Preserve separators until every step is recognized. Never act on a
    # partial match, e.g. a request to write a story about these gestures.
    compact = re.sub(r"\s+", "", text).rstrip("。！!")
    if len(compact) > 160:
        return ()
    parts = re.split(r"(?:[，,、。；;！!]|然后|接着|最后|再)+", compact)
    steps = []
    for i, part in enumerate(parts):
        token = normalize_cue(part)
        if i == 0 and not token and _PET_NAME.fullmatch(part):
            continue
        if not steps:
            token = token.removeprefix("先")
        match = re.fullmatch(r"(.+?)(?:([一二两三四五1-5])(?:次|遍))?", token)
        if not match:
            return ()
        move = _MOVES.get(match[1])
        if move is None:
            spoken = pet_reply(match[1])
            move = next((key for key, line in PERFORMANCES.items() if spoken == line), None)
            if not move:
                return ()
        count = match[2] or "1"
        steps.extend([move] * (int(count) if count.isdigit() else _COUNTS[count]))
        if len(steps) > 12:
            return ()
    # Preserve the single-request voice path and its exact subtitle.
    if len(steps) == 1 and steps[0] in PERFORMANCES:
        return ()
    return tuple(steps)


def reply_gesture(reply):
    """One introductory gesture, then let normal conversation motion resume."""
    for prefixes, move in (
        (("你好", "嗨", "哈喽", "拜拜", "再见"), "wave"),
        (("抱抱", "别难过", "辛苦了", "别担心"), "hug"),
        (("恭喜", "太棒了", "好厉害"), "clap"),
        (("收到", "遵命"), "salute"),
        (("嘿嘿", "谢谢夸奖"), "shy"),
        (("我不确定", "我也不知道"), "shrug"),
        (("咦", "没听清"), "puzzle"),
        (("好的", "没问题", "对的", "当然可以"), "nod"),
    ):
        if reply.lstrip().startswith(prefixes):
            return move
    return None


def pet_reply(text):
    cue = normalize_cue(text)
    if cue in ("口头禅", "说口头禅", "来句口头禅", "你的口头禅是什么", "你的口头禅", "/gaga") or re.fullmatch(
        r"(?:说|来|说一句|来一句|来个|说一下|喊一句|学)?[嘎尬咖噶呱卡高]{2}[滴的地迪低提][辣拉啦腊][虾瞎下霞呀香箱]", cue
    ):
        return SIGNATURE
    if cue in ("跳舞", "跳个舞", "跳一支舞", "扭一扭", "/dance"):
        return DANCE
    return None


async def local_reply(text, run_tool, task_count, last_task):
    command = text.strip().rstrip("。！？.!?").removeprefix("奶蛙").lstrip("，,。 ")
    if command in ("本地帮助", "/help"):
        return HELP
    if command in ("任务进度", "任务怎么样了", "查看任务", "/tasks"):
        if task_count:
            return f"还有{task_count}个任务正在执行，可以在任务面板查看进度。"
        return last_task or "这次连接还没有执行任务。"
    if command in ("现在几点", "几点了", "现在几点了", "今天几号", "/time"):
        result = await run_tool("local_time", {})
        if "local_time" not in result:
            return "暂时无法读取电脑时间。"
        now = datetime.fromisoformat(result["local_time"])
        return f"今天是{now.month}月{now.day}日，现在是{now.hour}点{now.minute:02d}分。"
    return None
