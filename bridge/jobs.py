"""In-process recovery of already started Codex tasks after transport loss."""
import asyncio
from collections import OrderedDict
from dataclasses import dataclass
from uuid import uuid4

from websockets.exceptions import ConnectionClosed


@dataclass
class Job:
    key: str
    task: asyncio.Task
    owner: object
    summary: str = "已提交给 Codex，等待进度…"
    status: str = "running"
    cancel_requested: bool = False


class CodexJobs:
    def __init__(self):
        self.active = {}
        self.finished = OrderedDict()
        self.observer = None
        self.cli = None

    def register(self, owner):
        job = Job(uuid4().hex, asyncio.current_task(), owner)
        self.active[job.key] = job
        job.task.add_done_callback(lambda _: self.finish(job))
        return job

    def finish(self, job):
        self.active.pop(job.key, None)
        if job.status == "running":
            job.status = "unknown"
            job.summary = "任务已中止，请核对工作区。"
            if self.observer:
                self.observer(job)
        job.owner = None
        job.task = None
        self.finished[job.key] = job
        while len(self.finished) > 30:
            self.finished.popitem(last=False)
        asyncio.get_running_loop().call_later(600, self.finished.pop, job.key, None)

    def detach(self, owner):
        for job in self.active.values():
            if job.owner is owner:
                owner.tasks.discard(job.task)
                job.owner = None

    async def publish(self, job, summary, status):
        job.status = status
        job.summary = summary[:600]
        if self.observer:
            self.observer(job)
        owner = job.owner
        if owner is None:
            return
        if status != "running":
            owner.last_task = "Codex 任务已完成，结果在任务面板里。" if status == "done" else "Codex 任务执行失败，请查看任务面板。"
        try:
            await owner.emit("tool", id=job.key, name="run_codex_task", status=status, summary=job.summary)
            if status != "running" and not owner.listening and (not owner.turn or owner.turn.done()):
                await owner.mood("working" if len(owner.tasks) > 1 else "idle")
        except (OSError, ConnectionClosed):
            self.detach(owner)

    async def resume(self, owner, keys):
        if not isinstance(keys, list):
            return
        for key in dict.fromkeys(k for k in keys[:30] if isinstance(k, str) and len(k) == 32):
            job = self.active.get(key) or self.finished.get(key)
            if not job or (job.owner is not None and job.owner is not owner and job.owner.started):
                await owner.emit("tool", id=key, name="run_codex_task", status="unknown",
                                 summary="未找到可恢复的任务，未重新执行。请核对电脑上的结果。")
                continue
            if job.status == "running":
                if job.owner is not None:
                    job.owner.tasks.discard(job.task)
                job.owner = owner
                owner.tasks.add(job.task)
                job.task.add_done_callback(owner.tasks.discard)
            else:
                owner.last_task = {"done": "Codex 任务已完成，结果在任务面板里。",
                                   "error": "Codex 任务执行失败，请查看任务面板。"}.get(job.status, "任务结果未知。")
            await owner.emit("tool", id=key, name="run_codex_task", status=job.status,
                             summary="已恢复 · " + job.summary)
        if owner.tasks:
            await owner.mood("working")
