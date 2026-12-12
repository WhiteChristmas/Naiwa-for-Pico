"""Register extra tools here explicitly. No automatic discovery or remote loading."""
from datetime import datetime
from functools import lru_cache

from google.genai import types

from workspace_tools import register_tool


async def local_time(args, workspace):
    return {"local_time": datetime.now().astimezone().isoformat(timespec="seconds")}


@lru_cache(maxsize=1)
def install_extensions():
    register_tool(types.FunctionDeclaration(
        name="local_time", description="Get the PC local date, time and UTC offset.",
        behavior="NON_BLOCKING", parameters={"type": "OBJECT", "properties": {}},
    ), local_time)
