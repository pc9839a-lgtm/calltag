"""Verify the manifest dumped from the signed Android App Bundle."""
from pathlib import Path
import sys
from xml.etree import ElementTree


def verify(path: Path) -> None:
    android = "{http://schemas.android.com/apk/res/android}"
    root = ElementTree.parse(path).getroot()
    permissions = {
        element.get(android + "name")
        for element in root
        if element.tag.startswith("uses-permission")
    }
    restricted = {
        "READ_SMS", "SEND_SMS", "WRITE_SMS", "RECEIVE_SMS", "RECEIVE_MMS",
        "RECEIVE_WAP_PUSH", "READ_CALL_LOG", "WRITE_CALL_LOG", "PROCESS_OUTGOING_CALLS",
        "FOREGROUND_SERVICE_SPECIAL_USE", "SYSTEM_ALERT_WINDOW",
    }
    requested = {"android.permission." + name for name in restricted} & permissions
    if requested:
        raise SystemExit("Unexpected release permissions: " + ", ".join(sorted(requested)))
    if root.get("package") != "kr.pagero.calltag" or root.get(android + "versionCode") != "2026120201":
        raise SystemExit("Unexpected app package or release version")
    if any("specialUse" in element.get(android + "foregroundServiceType", "")
           for element in root.iter("service")):
        raise SystemExit("Unexpected special-use foreground service")
    print("Signed bundle manifest does not request SMS, Call Log or special-use service permissions")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
