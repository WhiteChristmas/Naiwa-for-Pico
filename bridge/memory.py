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

            db.execute("""CREATE TABLE IF NOT EXISTS preferences(
                scope TEXT PRIMARY KEY, share_facts INTEGER NOT NULL DEFAULT 1, reminder TEXT)""")

    def sharing(self):
        with closing(sqlite3.connect(self.path)) as db:
            row = db.execute("SELECT share_facts FROM preferences WHERE scope=?", (self.scope,)).fetchone()
            return not row or bool(row[0])

    def model_facts(self):
        with closing(sqlite3.connect(self.path)) as db:
            return [row[0] for row in db.execute("""
                SELECT fact FROM facts WHERE scope=? AND NOT EXISTS
                (SELECT 1 FROM preferences WHERE scope=? AND share_facts=0)
                ORDER BY id DESC LIMIT 20""", (self.scope, self.scope))]

    def take_reminder(self):
        with closing(sqlite3.connect(self.path)) as db, db:
            db.execute("BEGIN IMMEDIATE")
            row = db.execute("SELECT reminder FROM preferences WHERE scope=?", (self.scope,)).fetchone()
            if row and row[0]:
                db.execute("UPDATE preferences SET reminder=NULL WHERE scope=?", (self.scope,))
                return row[0]
            return None

    def facts(self) -> list[str]:
        with closing(sqlite3.connect(self.path)) as db:
            return [row[0] for row in db.execute(
                "SELECT fact FROM facts WHERE scope=? ORDER BY id DESC LIMIT 20", (self.scope,)
            )]

    def command(self, text: str) -> str | None:
        text = text.strip().rstrip("。！？.!?")
        for name in ("小奶蛙", "奶蛙", "奶哇", "奶娃"):
            if text.startswith(name):
                text = text[len(name):].lstrip("，,。 ")
                break
        if text in ("暂停记忆", "恢复记忆", "记忆状态"):
            with closing(sqlite3.connect(self.path)) as db, db:
                if text != "记忆状态":
                    db.execute("""INSERT INTO preferences(scope,share_facts) VALUES(?,?)
                        ON CONFLICT(scope) DO UPDATE SET share_facts=excluded.share_facts""",
                               (self.scope, int(text == "恢复记忆")))
                row = db.execute("SELECT share_facts FROM preferences WHERE scope=?", (self.scope,)).fetchone()
                if row and not row[0]:
                    return "已暂停向模型提供这个项目的记忆。保存的内容还在。"
                return "这个项目的记忆会随普通对话发给模型。"
        if text.startswith("下次提醒我") or text in ("取消下次提醒", "查看下次提醒"):
            with closing(sqlite3.connect(self.path)) as db, db:
                if text == "查看下次提醒":
                    row = db.execute("SELECT reminder FROM preferences WHERE scope=?", (self.scope,)).fetchone()
                    return "下次连接时提醒你：" + row[0] if row and row[0] else "还没有下次提醒。"
                if text == "取消下次提醒":
                    db.execute("UPDATE preferences SET reminder=NULL WHERE scope=?", (self.scope,))
                    return "已取消下次提醒。"
                note = text.removeprefix("下次提醒我").lstrip("，,：: ")
                if not 1 <= len(note) <= 200:
                    return "请提供一条不超过 200 字的提醒。"
                db.execute("""INSERT INTO preferences(scope,reminder) VALUES(?,?)
                    ON CONFLICT(scope) DO UPDATE SET reminder=excluded.reminder""", (self.scope, note))
                return "下次连接这个项目时，我会在对话里提醒你。"
        if text in ("查看记忆", "你记得什么", "/memory"):
            facts = self.facts()
            return "我记得：" + "；".join(facts) if facts else "还没有保存的记忆。"
        if text in ("清空记忆", "/forget-all"):
            with closing(sqlite3.connect(self.path)) as db, db:
                db.execute("DELETE FROM facts WHERE scope=?", (self.scope,))
                db.execute("UPDATE preferences SET reminder=NULL WHERE scope=?", (self.scope,))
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
