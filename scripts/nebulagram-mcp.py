"""Stdio MCP server for NebulaGram Android. Requires adb on PATH and an enabled in-app bridge."""
import json
import os
import socket
import subprocess
import sys


def adb(*args):
    serial = os.environ.get("ANDROID_SERIAL")
    command = ["adb"] + (["-s", serial] if serial else [])
    return subprocess.check_output(command + list(args), timeout=8, text=True).strip()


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


if __name__ == "__main__":
    for line in sys.stdin.buffer:
        try:
            reply = handle(json.loads(line))
        except (ValueError, RecursionError):
            reply = {"jsonrpc": "2.0", "id": None, "error": {"code": -32700, "message": "Parse error"}}
        if reply is not None:
            print(json.dumps(reply), flush=True)
