"""Local bridge tests. No device, account or model calls required."""
import runpy
import subprocess
from pathlib import Path
from unittest.mock import patch

server = runpy.run_path(str(Path(__file__).with_name("nebulagram-mcp.py")))
handle = server["handle"]
assert handle({"jsonrpc": "2.0", "method": "notifications/initialized"}) is None
tools = handle({"jsonrpc": "2.0", "method": "tools/list", "id": 1})["result"]["tools"]
assert {tool["name"] for tool in tools} == {"nebula_context", "nebula_request", "nebula_reply", "nebula_propose"}
assert "error" in handle({"jsonrpc": "2.0", "id": 2, "method": "tools/call", "params": {"name": "other"}})

def cycle():
    tasks = iter([{"target": "mcp", "id": "manual"}, {"target": "codex", "id": "queued", "question": "test"},
                  {"target": "codex", "id": "queued", "question": "test"}, {"status": "No pending request"}])
    calls, replies = [], []
    def android(name, arguments):
        if name == "nebula_request":
            return next(tasks)
        if name == "nebula_context":
            return {"screen": "settings"}
        assert name == "nebula_reply"
        replies.append(arguments)
        return {"error": "app paused"} if len(replies) == 1 else {"status": "ok"}
    def ask(task, context):
        assert task["target"] == "codex" and context["screen"] == "settings"
        calls.append(task["id"])
        return "ok"
    with patch.dict(handle.__globals__, {"device": android, "ask": ask}), patch("time.sleep"):
        try:
            server["listen"]()
        except StopIteration:
            pass
    assert calls == ["queued"] and replies == [{"id": "queued", "text": "ok"}] * 2

cycle()
with patch("shutil.which", return_value="codex"), patch("subprocess.run") as run:
    run.return_value = subprocess.CompletedProcess([], 0, stdout="ok")
    for agent in ("codex", "claude"):
        assert server["ask"]({"target": agent, "question": "only on stdin"}, {"screen": "chat"}) == "ok"
        argv = run.call_args.args[0]
        assert "only on stdin" not in str(argv)
        assert "only on stdin" in run.call_args.kwargs["input"]
        assert "--tools" in argv if agent == "claude" else "read-only" in argv
print("MCP tool discovery, explicit routing, background retry and single execution passed")
