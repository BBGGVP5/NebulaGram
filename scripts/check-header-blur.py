"""Progressive header blur: run the style numbers of NebulaProgressiveBlur, then check both chat backdrop drawing paths."""
from pathlib import Path
import os, shutil, subprocess, sys, tempfile

root = Path(__file__).resolve().parents[1]
ui = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui'
java_home = Path(os.environ.get('JAVA_HOME', 'C:/Program Files/Java/jdk-26.0.2'))
javac = shutil.which('javac') or str(java_home / 'bin/javac.exe')
java = shutil.which('java') or str(java_home / 'bin/java.exe')
source = (ui / 'NebulaProgressiveBlur.java').read_text(encoding='utf-8')

backdrop = (ui / 'NebulaChatBackdrop.java').read_text(encoding='utf-8')

def method(signature, source=source):
    start = source.index(signature)
    depth, i = 0, source.index('{', start)
    while True:
        if source[i] == '{': depth += 1
        elif source[i] == '}':
            depth -= 1
            if depth == 0: return source[start:i + 1]
        i += 1

pure = '\n'.join(['public static final int OFF = 0, SOFT = 1, STRONG = 2;', method('static float radiusDp('), method('static float bandDp('), method('static float strength(')])
pure += '\n' + method('static int tint(', backdrop).replace('NebulaProgressiveBlur.', '')
check = r'''public class Check {
 static int cases;
 static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);cases++;}
 public static void main(String[] a){
  check(Rules.radiusDp(Rules.OFF)==0&&Rules.bandDp(Rules.OFF)==0,"off draws nothing");
  check(Rules.radiusDp(Rules.SOFT)>0&&Rules.radiusDp(Rules.STRONG)>Rules.radiusDp(Rules.SOFT),"strong blurs more");
  check(Rules.bandDp(Rules.STRONG)>Rules.bandDp(Rules.SOFT),"strong reaches further");
  check(Rules.strength(0,40)==1f&&Rules.strength(40,40)==0f&&Rules.strength(80,40)==0f&&Rules.strength(5,0)==0f,"full at the edge, none past the band");
  float prev=2;for(float y=0;y<=40;y+=1){float v=Rules.strength(y,40);check(v<=prev,"progressive: never stronger further down");prev=v;}
  check(Rules.strength(20,40)<.5f,"ease-out: half way is less than half");
  for(boolean dark:new boolean[]{false,true}){
    int color=dark?0xfe242a2f:0xfff1f8ff;
    int soft=Rules.tint(color,Rules.SOFT,dark), strong=Rules.tint(color,Rules.STRONG,dark);
    check((Rules.tint(color,Rules.OFF,dark)>>>24)==255,"flat fallback stays opaque");
    check((soft>>>24)<255&&(strong>>>24)>0&&(strong>>>24)<(soft>>>24),"frosted backdrop is visible");
    check((color&0xffffff)==(soft&0xffffff)&&(color&0xffffff)==(strong&0xffffff),"bar tone remains unchanged");
  }
  System.out.println("Header blur: "+cases+" cases passed");
 }
}
'''
with tempfile.TemporaryDirectory(prefix='nebula-header-blur-') as work:
    work = Path(work)
    (work / 'Rules.java').write_bytes(('public class Rules {\n' + pure + '\n}').encode('utf-8'))
    (work / 'Check.java').write_bytes(check.encode('utf-8'))
    subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(work), str(work / 'Rules.java'), str(work / 'Check.java')], check=True)
    subprocess.run([java, '-cp', str(work), 'Check'], check=True)

for part in ['KEY = "header_blur_style"', 'getInt(KEY, OFF)', 'Build.VERSION.SDK_INT >= 31', '!canvas.isHardwareAccelerated() || style() == OFF',
             'android.graphics.RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP)', 'PorterDuff.Mode.DST_IN', 'canvas.restoreToCount(save);',
             'node.endRecording();\n        canvas.drawRenderNode(node);']:
    assert part in source, part
assert 'prefs.getInt(MATERIAL_KEY, SOFT)' in source
assert 'NebulaExpressive.enabled() ? MATERIAL_KEY : KEY' in source
assert 'canvas.isHardwareAccelerated()' in backdrop and 'getCurrentGlassSettings().isBlurEnabled' in backdrop
assert 'drawable.setBounds(left, top, right, bottom)' in backdrop
# The effect is only rebuilt when the radius changes, not every frame.
assert source.index('if (r != radius) {') < source.index('blur.setRenderEffect(')
section = (ui / 'NebulaSectionFragment.java').read_text(encoding='utf-8')
assert 'if (NebulaProgressiveBlur.supported()) {' in section and 'NebulaText.text("Размытие под шапкой", "Header blur")' in section
assert '0383-chat-header-progressive-blur.patch' in (root / 'patches/android/HOOKS.md').read_text(encoding='utf-8')
if len(sys.argv) > 1:
    chat = (Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java').read_text(encoding='utf-8')
    hook = chat.index('private final app.nebulagram.ui.NebulaProgressiveBlur nebulaHeaderBlur = new app.nebulagram.ui.NebulaProgressiveBlur();')
    assert chat.index('chatListView = new ChatListRecyclerView(context, themeDelegate) {') < hook
    # 13.2.2 already draws the list in its own dispatchDraw: the hook must wrap that
    # method instead of declaring a second one next to it.
    start = chat.index('protected void dispatchDraw(Canvas canvas) {', hook)
    body = chat[start:start + 2400]
    for part in ['final Canvas nebulaRecording = isInPreviewMode() || app.nebulagram.ui.NebulaExpressive.enabled() ? null : nebulaHeaderBlur.begin(this, canvas);',
                 'if (nebulaRecording != null) canvas = nebulaRecording;',
                 'if (nebulaRecording != null) nebulaHeaderBlur.end(this, nebulaCanvas, chatListViewPaddingTop);']:
        assert part in body, part
    assert body.count('protected void dispatchDraw(Canvas canvas) {') == 1
    assert 'public float chatListViewPaddingTop;' in chat
    ui_native = Path(sys.argv[1]) / 'TMessagesProj/src/main/java/org/telegram/ui'
    for view, path in [('actionBar','ActionBar/ActionBar.java'), ('topPanelLayout','Components/ChatActivityTopPanelLayout.java')]:
        assert f'{view}.setNebulaChatBackdrop(new app.nebulagram.ui.NebulaChatBackdrop({view}, glassBackgroundDrawableFactoryFrosted))' in chat
        owner = (ui_native / path).read_text(encoding='utf-8')
        assert 'nebulaChatBackdrop.draw(canvas,' in owner and 'nebulaChatBackdrop.clear()' in owner
    panel = (ui_native / 'Components/ChatActivityTopPanelLayout.java').read_text(encoding='utf-8')
    assert 'topPanelLayout.setTranslationY(ty - (app.nebulagram.ui.NebulaExpressive.enabled() ? 0 : dp(5))' in chat
    assert 'nebulaChatBackdrop.draw(canvas, getPaddingLeft(), getPaddingTop(),' in panel
    assert 'getWidth() - getPaddingRight(), Math.round(clipRectF.bottom), panelRadius' in panel
    assert 'clipPath.addRoundRect(clipRectF, panelRadius, panelRadius' in panel
    assert 'drawable.setRadius(corner)' in backdrop
    drawable = (ui_native / 'Components/blur3/drawable/BlurredBackgroundDrawable.java').read_text(encoding='utf-8')
    assert 'instanceof app.nebulagram.ui.NebulaChatBackdrop) return frostedSource;' in drawable
    assert 'return !(colorProvider instanceof app.nebulagram.ui.NebulaChatBackdrop)' in drawable
print('Header blur: progressive and flat Material chat backdrops verified')
