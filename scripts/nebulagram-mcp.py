"""Stdio MCP server for NebulaGram Android. Requires adb on PATH and an enabled in-app bridge."""
import json
import os
import socket
import subprocess
import sys
import shutil
import tempfile
import time
from pathlib import Path


def adb(*args):
    serial = os.environ.get("ANDROID_SERIAL")
    binary = shutil.which("adb")
    if not binary:
        sdk = os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME") or str(Path.home() / "AppData/Local/Android/Sdk")
        binary = str(Path(sdk) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb"))
    command = [binary] + (["-s", serial] if serial else [])
    return subprocess.check_output(command + list(args), timeout=8, stderr=subprocess.PIPE, text=True).strip()


def device(name, arguments):
    raw = json.dumps({"name": name, "arguments": arguments}, ensure_ascii=False).encode("utf-8")
    if len(raw) > 16384:
        raise ValueError("Request too large")
    port = int(adb("forward", "tcp:0", "localabstract:nebulagram.mcp"))
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=6) as connection:
            connection.sendall(raw + b"\n")
            with connection.makefile("rb") as stream:
                return json.loads(stream.readline(32768))
    finally:
        adb("forward", "--remove", f"tcp:{port}")


TOOLS = [
    {"name": "nebula_context", "description": "Get the current NebulaGram screen type, appearance and add-on format.",
     "inputSchema": {"type": "object", "properties": {}, "additionalProperties": False}},
    {"name": "nebula_request", "description": "Read the pending task explicitly shared from the phone. Send its answer using nebula_reply.",
     "inputSchema": {"type": "object", "properties": {}, "additionalProperties": False}},
    {"name": "nebula_reply", "description": "Reply to a pending task in NebulaGram.",
     "inputSchema": {"type": "object", "required": ["id", "text"], "additionalProperties": False,
                     "properties": {"id": {"type": "string"}, "text": {"type": "string", "maxLength": 4000}}}},
    {"name": "nebula_propose", "description": "Send an add-on for review on the phone. Call nebula_context for the supported settings.",
     "inputSchema": {"type": "object", "required": ["name"], "additionalProperties": False,
                     "properties": {"name": {"type": "string", "minLength": 1, "maxLength": 48},
                                    "prompt": {"type": "string", "minLength": 1, "maxLength": 1200},
                                    "settings": {"type": "object"}}}},
]


def handle(message):
    if not isinstance(message, dict) or message.get("jsonrpc") != "2.0":
        return {"jsonrpc": "2.0", "id": None, "error": {"code": -32600, "message": "Invalid request"}}
    if "id" not in message:
        return None
    response = {"jsonrpc": "2.0", "id": message["id"]}
    method = message.get("method")
    params = message.get("params", {})
    if not isinstance(params, dict):
        response["error"] = {"code": -32602, "message": "Invalid parameters"}
    elif method == "initialize":
        version = params.get("protocolVersion")
        if version not in ("2024-11-05", "2025-03-26", "2025-06-18", "2025-11-25"):
            version = "2025-06-18"
        response["result"] = {"protocolVersion": version, "capabilities": {"tools": {}},
                              "serverInfo": {"name": "nebulagram", "version": "1.0.0"}}
    elif method == "ping":
        response["result"] = {}
    elif method == "tools/list":
        response["result"] = {"tools": TOOLS}
    elif method == "tools/call":
        name = params.get("name")
        arguments = params.get("arguments", {})
        if name not in [tool["name"] for tool in TOOLS] or not isinstance(arguments, dict):
            response["error"] = {"code": -32602, "message": "Invalid tool or arguments"}
            return response
        try:
            result = device(name, arguments)
        except (OSError, ValueError, subprocess.SubprocessError):
            result = {"error": "Connect one authorized Android device and enable MCP in NebulaGram > AI > Add-ons."}
        response["result"] = {"content": [{"type": "text", "text": json.dumps(result, ensure_ascii=False)}],
                              "isError": "error" in result}
    else:
        response["error"] = {"code": -32601, "message": "Method not found"}
    return response


def agent_command(name):
    if name == "claude":
        return ["claude", "--print", "--tools", "", "--no-session-persistence", "--strict-mcp-config",
                "--setting-sources", "", "--output-format", "text"]
    if name != "codex":
        raise ValueError("Unsupported agent")
    binary = shutil.which("codex")
    if os.name == "nt" and binary and binary.lower().endswith((".cmd", ".ps1", ".bat")):
        vendor = Path(binary).parent / "node_modules/@openai/codex/node_modules/@openai"
        binary = next((str(path) for path in vendor.glob("codex-win32-*/vendor/*/*/codex.exe")), None)
    if not binary:
        raise FileNotFoundError("Codex CLI")
    return [binary, "exec", "--ephemeral", "--ignore-user-config", "--sandbox", "read-only",
            "--skip-git-repo-check", "-"]


def ask(task, context):
    prompt = ("You are answering a user in NebulaGram on Android. Reply in their language. "
              "Use only the supplied context. Do not access files, run commands or claim you applied changes. "
              "For add-ons return just a JSON object following addon_format. Maximum 3800 characters.\n"
              + json.dumps(context, ensure_ascii=False) + "\nUser request:\n" + task["question"])
    with tempfile.TemporaryDirectory(prefix="nebula-agent-") as work:
        result = subprocess.run(agent_command(task["target"]), input=prompt, text=True, encoding="utf-8",
                                cwd=work, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                                timeout=180, check=True)
    return result.stdout.strip()[:4000] or "Агент не вернул ответ."


def listen():
    """Only respond to explicit phone submissions targeting a supported CLI. No unsolicited messages."""
    print("NebulaGram · Claude / Codex · Ctrl+C to stop", flush=True)
    pending = None
    while True:
        try:
            task = device("nebula_request", {})
            if task.get("target") in ("claude", "codex") and task.get("id"):
                if not pending or pending["id"] != task["id"]:
                    context = device("nebula_context", {})
                    if "error" in context:
                        time.sleep(2)
                        continue
                    try:
                        reply = ask(task, context)
                    except (OSError, ValueError, subprocess.SubprocessError):
                        reply = "Проверьте установку и вход в " + task["target"] + " на компьютере."
                    # Never rerun the model if the user switches apps while an answer is being delivered.
                    pending = {"id": task["id"], "text": reply}
                if "error" not in device("nebula_reply", pending):
                    pending = None
            elif task.get("status"):
                pending = None
            time.sleep(2)
        except (OSError, ValueError, subprocess.SubprocessError):
            time.sleep(4)


if __name__ == "__main__":
    if sys.argv[1:] == ["--listen"]:
        try:
            listen()
        except KeyboardInterrupt:
            pass
        sys.exit(0)
    for line in sys.stdin.buffer:
        try:
            reply = handle(json.loads(line))
        except (ValueError, RecursionError):
            reply = {"jsonrpc": "2.0", "id": None, "error": {"code": -32700, "message": "Parse error"}}
        if reply is not None:
            print(json.dumps(reply), flush=True)
