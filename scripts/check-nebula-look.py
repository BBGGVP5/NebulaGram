"""Run the portable appearance-code and local clock checks on a stock JDK."""
import subprocess
import tempfile
from pathlib import Path

src = Path(__file__).resolve().parents[1] / "platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui" / "NebulaLook.java"
with tempfile.TemporaryDirectory() as temp:
    check = Path(temp, "AppearanceTest.java")
    check.write_text("""
import app.nebulagram.ui.NebulaLook;
public class AppearanceTest {
    public static void main(String[] args) {
        for (var look : new NebulaLook[]{NebulaLook.WORK, NebulaLook.NIGHT}) {
            String key = look.code();
            assert NebulaLook.parse("look " + key + "!").code().equals(key);
            for (String invalid : new String[]{key + ",0", "junk" + key, key + "x", "NG1:-1",
                    key.replaceFirst("NG1:[0-9]+","NG1:101"), key.replaceFirst("NG1:", "NG2:"),
                    key.substring(0,key.lastIndexOf(',')), " ".repeat(4097) + key}) {
                assert NebulaLook.parse(invalid) == null : invalid;
            }
        }
        for (int i=0;i<1440;i++) {
            assert NebulaLook.evening(i,480,1200) == (i<480 || i>=1200);
            assert NebulaLook.evening(i,1200,480) == (i>=480 && i<1200);
            assert !NebulaLook.evening(i,700,700);
        }
    }
}
""", encoding="utf-8")
    subprocess.run(["javac", "-d", temp, str(src), str(check)], check=True)
    subprocess.run(["java", "-ea", "-cp", temp, "AppearanceTest"], check=True)
    print("OK: appearance codes and 4320 clock cases")
