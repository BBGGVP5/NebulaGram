"""Exercise the actual AI tab method; guard native settings presentation contracts."""
from pathlib import Path
import os
import subprocess

ROOT = Path(__file__).resolve().parent.parent
UI = ROOT / "platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui"
IOS = ROOT / "platform/ios/overlay/submodules/SettingsUI/Sources"
ai = (UI / "NebulaAiFragment.java").read_text(encoding="utf-8")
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
for name in ("NebulaAiController.swift", "NebulaPrivacyController.swift"):
    source = (IOS / name).read_text(encoding="utf-8")
    if name == 'NebulaAiController.swift':
        assert 'hero.fit(in: tableView)' in source
    else:
        # The deleted-message archive was the only page with a hero in this controller.
        assert 'NebulaDeletedArchive' not in source and 'NebulaSettingsHero.style(cell' in source
        assert 'NebulaEditHistoryController(' in source and 'NebulaWinterPreview(' in source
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
hub = (UI / 'NebulaSettingsHubFragment.java').read_text(encoding='utf-8')
assert 'NebulaFeatureControls.chatListAndDeletion(this, content)' in hub
print('Monochrome settings glyphs and top introductions; interactive previews retained')

# All bundled nebula_set_* artwork icons map to glyphs in Material mode regardless of vector().
drawable_dir = ROOT / 'platform/android/overlay/TMessagesProj/src/main/res/drawable'
nebula_set_icons = sorted(p.stem for p in drawable_dir.glob('nebula_set_*.xml'))
assert len(nebula_set_icons) == 11, nebula_set_icons
for name in nebula_set_icons:
    assert f'R.drawable.{name}' in row, f'Missing materialGlyph mapping for {name}'
assert 'if (NebulaExpressive.enabled() && NebulaExpressive.vector())' not in row
style_src = (UI / 'NebulaSettingsStyle.java').read_text(encoding='utf-8')
assert 'if (NebulaExpressive.enabled() && NebulaExpressive.vector())' not in style_src
assert 'if (NebulaExpressive.enabled()) {' in style_src

# Execute the actual badgeBackground/badgeInk/tintRowIcon logic across vector/theme combinations.
expressive_src = (UI / 'NebulaExpressive.java').read_text(encoding='utf-8')
badge_fill_m = expressive_src[expressive_src.index('private static int badgeFill('):expressive_src.index('public static void badge(')]
badge_helpers_m = expressive_src[expressive_src.index('public static void badge('):expressive_src.index('/** Twelve softly rounded lobes')]
ink_m = expressive_src[expressive_src.index('public static int ink('):expressive_src.index('private static int badgeFill(')]
badge_work = ROOT / 'build/material-icons-check'
badge_work.mkdir(parents=True, exist_ok=True)
badge_sources = {
    'android/content/Context.java': 'package android.content; public class Context {}',
    'android/graphics/Color.java': 'package android.graphics; public class Color { public static final int WHITE=0xffffffff; }',
    'android/graphics/PorterDuff.java': 'package android.graphics; public class PorterDuff { public enum Mode { SRC_IN } }',
    'android/graphics/drawable/Drawable.java': 'package android.graphics.drawable; public class Drawable {}',
    'android/graphics/drawable/GradientDrawable.java': 'package android.graphics.drawable; public class GradientDrawable extends Drawable { public static final int OVAL=1; public int shape, color; public void setShape(int s){shape=s;} public void setColor(int c){color=c;} }',
    'android/view/View.java': 'package android.view; public class View { public android.graphics.drawable.Drawable bg; public android.content.Context getContext(){return new android.content.Context();} public void setBackground(android.graphics.drawable.Drawable d){bg=d;} }',
    'android/widget/ImageView.java': 'package android.widget; public class ImageView extends android.view.View { public int tint, pad; public void setColorFilter(int c, android.graphics.PorterDuff.Mode m){tint=c;} public void setPadding(int l,int t,int r,int b){pad=l;} }',
    'androidx/core/graphics/ColorUtils.java': '''package androidx.core.graphics;
public class ColorUtils {
 public static int blendARGB(int a,int b,float r){float i=1f-r;return (Math.round(((a>>>24)&255)*i+((b>>>24)&255)*r)<<24)|(Math.round(((a>>>16)&255)*i+((b>>>16)&255)*r)<<16)|(Math.round(((a>>>8)&255)*i+((b>>>8)&255)*r)<<8)|Math.round((a&255)*i+(b&255)*r);}
 public static double calculateLuminance(int c){return (0.2126*((c>>>16)&255)+0.7152*((c>>>8)&255)+0.0722*(c&255))/255.0;}
}''',
    'CheckIcons.java': '''import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageView;
import androidx.core.graphics.ColorUtils;
public class CheckIcons {
 static boolean vectorFlag;
 static int accentColor = 0xff2f82ec;
 static boolean vector() { return vectorFlag; }
 static int accent(Context c) { return accentColor; }
 static int dp(int n) { return n; }
 static class Cookie extends Drawable { int color; Cookie(int c) { color = c; } }
''' + ink_m + badge_fill_m + badge_helpers_m + '''
 public static void main(String[] args) {
  int[] hues = {0xfff45e4e, 0xff30d19b, 0xff4e9af8, 0xff111111, 0x004e9af8};
  for (int hue : hues) {
   for (boolean v : new boolean[]{true, false}) {
    vectorFlag = v;
    ImageView iv = new ImageView();
    badge(iv, hue);
    if (v && !(iv.bg instanceof Cookie)) throw new AssertionError("expected Cookie when vector=true");
    if (!v && (!(iv.bg instanceof GradientDrawable) || ((GradientDrawable) iv.bg).shape != GradientDrawable.OVAL))
     throw new AssertionError("expected OVAL when vector=false");
    if (iv.pad != 7) throw new AssertionError("default pad");
    View container = new View();
    ImageView glyph = new ImageView();
    badgeContainer(container, glyph, hue, 3);
    if (v && !(container.bg instanceof Cookie)) throw new AssertionError("container Cookie");
    if (!v && (!(container.bg instanceof GradientDrawable) || ((GradientDrawable) container.bg).shape != GradientDrawable.OVAL))
     throw new AssertionError("container OVAL");
    if (glyph.pad != 3 || glyph.tint != badgeInk(container.getContext(), hue)) throw new AssertionError("container ink/pad");
    if ((badgeFill(container.getContext(), hue) >>> 24) != 255) throw new AssertionError("badge fill must be opaque");
   }
  }
  System.out.println("Material settings icons: Cookie/OVAL, opaque fills and container tint passed");
 }
}''',
}
for name, source in badge_sources.items():
    path = badge_work / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(source, encoding='utf-8', newline='\n')
subprocess.run([java_tool('javac'), '-encoding', 'UTF-8', '-d', str(badge_work), *[str(badge_work / n) for n in badge_sources]], check=True)
subprocess.run([java_tool('java'), '-cp', str(badge_work), 'CheckIcons'], check=True)

# Guard the Android patch for SettingsActivity, TextCell and ProfileActivity.
patch519 = (ROOT / 'patches/android/0519-material-settings-icons-everywhere.patch').read_text(encoding='utf-8')
for token in ['nebulaStyleSignature', 'settings_wallet_dark', 'badgeContainer(iconLayout, iconView',
              'private void applyNebulaColorful()', 'private void resetNebulaColorful()',
              'if (nebulaColorful && app.nebulagram.ui.NebulaExpressive.enabled())',
              'textCell.setTextAndValueAndColorfulIcon(LocaleController.getString(R.string.NebulaSettings), "", false, R.drawable.nebula_settings_mark, 0xFF429BF8, 0xFF2B7CE9, true);']:
    assert token in patch519, f'Missing in 0519 patch: {token}'
icons_json = (ROOT / 'design/settings/icons.json').read_text(encoding='utf-8')
assert '"settings_wallet_dark"' in icons_json
print('Android Material icons patch 0519 and wallet_dark mapping verified')
