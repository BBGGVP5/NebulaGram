"""Exercise the actual AI tab method; guard native settings presentation contracts."""
from pathlib import Path
import os
import subprocess

ROOT = Path(__file__).resolve().parent.parent
UI = ROOT / "platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui"
IOS = ROOT / "platform/ios/overlay/submodules/SettingsUI/Sources"
ai = (UI / "NebulaAiFragment.java").read_text(encoding="utf-8")
privacy = (UI / "NebulaPrivacyFragment.java").read_text(encoding="utf-8")
language = (UI / "NebulaLanguageFragment.java").read_text(encoding="utf-8")
language_row = language[language.index("private LinearLayout languageRow("):language.index("    private boolean matches(")]
assert language_row.index("row.setPaddingRelative(") > language_row.index("row.setBackgroundColor(android.graphics.Color.TRANSPARENT)")
assert language_row.index("row.setPaddingRelative(") < language_row.index("row.setForeground(")
assert "row.setPadding(AndroidUtilities.dp(16)" not in language_row
print("Language rows: selected and unselected labels retain a shared inset after background setup")
method = ai[ai.index("    private void selectPage("):ai.index("    private TextView label(")]
work = ROOT / "build/settings-design-check"
work.mkdir(parents=True, exist_ok=True)
sources = {
    "android/graphics/Color.java": "package android.graphics; public class Color { public static final int TRANSPARENT=0; }",
    "android/graphics/drawable/GradientDrawable.java": "package android.graphics.drawable; public class GradientDrawable { public void setCornerRadius(int x){} public void setColor(int x){} }",
    "Check.java": """public class Check {
    static class View { static final int VISIBLE=0,GONE=8; int visibility; boolean selected;
        static View parent=new View(); Object getParent(){return parent;} String draft="keep this draft"; Object getContext(){return this;}
        void setVisibility(int x){visibility=x;} void setSelected(boolean x){selected=x;}
        void setTextColor(int x){} void setBackground(Object x){} }
    static class NebulaTheme { static NebulaTheme of(Object x){return new NebulaTheme();}
        int onPrimaryContainer(){return 1;} int onSurfaceVariant(){return 2;} int primaryContainer(){return 3;} }
    View hero=new View(); View content=new View(); View[] pages={new View(),new View(),new View()};
    View[] tabs={new View(),new View(),new View()}; int selectedPage=-1;
    int dp(int x){return x;}
""" + method + """
    public static void main(String[] args) {
        Check check=new Check(); View[] original=check.pages.clone();
        for(int n=0;n<600;n++) {
            int page=n%3; check.selectPage(page);
            if(View.parent.visibility!=(page==0?8:0))throw new AssertionError("Chat toolbar visibility");
            if(check.selectedPage!=page) throw new AssertionError("selected page");
            for(int i=0;i<3;i++) {
                if(check.pages[i]!=original[i] || !check.pages[i].draft.equals("keep this draft"))
                    throw new AssertionError("tab switch recreated or reset content");
                if(check.pages[i].visibility!=(i==page?View.VISIBLE:View.GONE) || check.tabs[i].selected!=(i==page))
                    throw new AssertionError("selection/visibility drift");
            }
        }
        System.out.println("AI tab state: 600 transitions passed; content retained");
    }
}
"""
}
for name, source in sources.items():
    path = work / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(source, encoding="utf-8", newline="\n")
java_home = os.environ.get("JAVA_HOME")
def java_tool(name):
    return str(Path(java_home) / "bin" / (name + (".exe" if os.name == "nt" else ""))) if java_home else name
subprocess.run([java_tool("javac"), "-encoding", "UTF-8", "-d", str(work), *[str(work / n) for n in sources]], check=True)
subprocess.run([java_tool("java"), "-cp", str(work), "Check"], check=True)
assert 'new NebulaAiChatView(c, initial' in ai
assert 'bodies[0].addView(chat' in ai
assert 'Could not load models.' in ai  # Model errors stay on the settings screen.
assert 'key.setText(NebulaAiSecrets.read' not in ai
assert 'client != task || getParentActivity() == null' in ai
assert 'Как работает сохранение' in privacy and 'Background capture requires' in privacy
assert 'confirmClear(BaseFragment fragment, int account, long peer, Runnable done)' in privacy
for name in ("NebulaAiController.swift", "NebulaPrivacyController.swift"):
    source = (IOS / name).read_text(encoding="utf-8")
    assert 'hero.fit(in: tableView)' in source
    assert 'UITableViewCell(style: .subtitle' in source
hero = (IOS / "NebulaSettingsHero.swift").read_text(encoding="utf-8")
assert 'systemLayoutSizeFitting' in hero and 'adjustsFontForContentSizeCategory = true' in hero
assert 'frame.width - width' in hero and 'frame.height - height' in hero
print("Settings presentation guards passed (not a substitute for on-device visual QA)")

android_hero = (UI / "NebulaSettingsHero.java").read_text(encoding="utf-8")
assert 'setStatus(String value, boolean active)' in android_hero
assert 'active ? theme.success()' in android_hero and 'setBackground(' not in android_hero
assert 'setStatus(String value) { setStatus(value, false); }' in android_hero
assert 'guard self.active != active || statusLabel.text != value else { return }' in hero
assert '.systemGreen' in hero and 'active: Bool = false' in hero
assert 'card.backgroundColor' not in hero and 'stack.addArrangedSubview(brand)' not in hero
print("Plain status headers: no repeated title cards; active tint and layout guards retained")

# The latest reference uses monochrome glyphs and top introductions on Android.
row = (UI / 'NebulaRow.java').read_text(encoding='utf-8')
assert 'NebulaSettingsIcons.resource(resource)' in row
assert 'sectionAccent' not in row and 'icon.setBackground(null)' in row
assert 'icon.setColorFilter(theme.onSurfaceVariant()' in row
ios_style = (IOS / 'NebulaSettingsStyle.swift').read_text(encoding='utf-8')
assert 'NebulaSettingsSymbols.path(for: symbol)' in ios_style
assert 'cornerRadius: 9).fill()' in ios_style
for name in ['NebulaSectionFragment.java', 'NebulaDesignFragment.java']:
    assert 'new NebulaSettingsHero' in (UI / name).read_text(encoding='utf-8')
section = (UI / 'NebulaSectionFragment.java').read_text(encoding='utf-8')
for preview in ['new NebulaFoldersPreview', 'new NebulaComposerPreview', 'new NebulaPreview']:
    assert preview in section
assert privacy.index('content.addView(hero)') < privacy.index('NebulaRow master')
hub = (UI / 'NebulaSettingsHubFragment.java').read_text(encoding='utf-8')
assert 'NebulaFeatureControls.chatListAndDeletion(this, content)' in hub
print('Monochrome settings glyphs and top introductions; interactive previews retained')
