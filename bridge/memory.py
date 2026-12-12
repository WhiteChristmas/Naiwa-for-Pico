"""Explicit, workspace-scoped long-term memory. Conversation history stays in RAM."""
import sqlite3
from contextlib import closing
from pathlib import Path


class Memory:
    def __init__(self, path: Path, workspace: Path):
        self.path = path
        self.scope = str(workspace.resolve())
        path.parent.mkdir(parents=True, exist_ok=True)
        with closing(sqlite3.connect(path)) as db:
            db.execute("""CREATE TABLE IF NOT EXISTS facts(
                id INTEGER PRIMARY KEY, scope TEXT NOT NULL, fact TEXT NOT NULL, UNIQUE(scope, fact))""")

    def facts(self) -> list[str]:
        with closing(sqlite3.connect(self.path)) as db:
            return [row[0] for row in db.execute(
                "SELECT fact FROM facts WHERE scope=? ORDER BY id DESC LIMIT 20", (self.scope,)
            )]

    def command(self, text: str) -> str | None:
        text = text.strip().rstrip("。！？.!?")
        for name in ("奶蛙", "奶哇"):
            if text.startswith(name):
                text = text[len(name):].lstrip("，,。 ")
                break
        if text in ("查看记忆", "你记得什么", "/memory"):
            facts = self.facts()
            return "我记得：" + "；".join(facts) if facts else "还没有保存的记忆。"
        if text in ("清空记忆", "/forget-all"):
            with closing(sqlite3.connect(self.path)) as db, db:
                db.execute("DELETE FROM facts WHERE scope=?", (self.scope,))
            return "这个项目的记忆已清空。"
        for prefix in ("请记住", "记住", "/remember ", "忘掉", "/forget "):
            if not text.startswith(prefix):
                continue
            fact = text[len(prefix):].lstrip("：:,， ").strip()
            if not 1 <= len(fact) <= 200:
                return "请告诉我一条不超过 200 字的内容。"
            with closing(sqlite3.connect(self.path)) as db, db:
                if prefix in ("忘掉", "/forget "):
                    result = db.execute("DELETE FROM facts WHERE scope=? AND fact=?", (self.scope, fact))
                    return "已经忘掉了。" if result.rowcount else "没有找到这条记忆。"
                db.execute("INSERT OR REPLACE INTO facts(scope, fact) VALUES(?, ?)", (self.scope, fact))
                db.execute("""DELETE FROM facts WHERE scope=? AND id NOT IN
                    (SELECT id FROM facts WHERE scope=? ORDER BY id DESC LIMIT 20)""", (self.scope, self.scope))
            return "嗯呐，记住了。"
        return None
