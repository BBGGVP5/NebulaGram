"""Exercise the Android recents header against a patched Telegram tree, without chats."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
src = Path("TMessagesProj/src/main/java")
adapter = (Path(sys.argv[1]) / src / "org/telegram/ui/Adapters/DialogsSearchAdapter.java").read_text(encoding="utf-8")
view = (root / "platform/android/overlay" / src / "app/nebulagram/ui/NebulaRecentHeader.java").read_text(encoding="utf-8")
for term in (
    "Theme.key_windowBackgroundWhite)", "Theme.key_windowBackgroundWhiteBlackText)",
    "Theme.key_windowBackgroundWhiteBlueText)", "ColorUtils.calculateContrast(accent, opaque)",
    "clear.setMinWidth(dp(48))", "clear.setMinHeight(dp(48))", "clear.setFocusable(true)",
    "setAccessibilityHeading(title, true)", "Button.class.getName()", "setPadding(dp(16), 0, dp(16)",
    "rtl ? Gravity.RIGHT : Gravity.LEFT", "clear.setGravity(Gravity.CENTER)",
    "buttonParams.leftMargin = rtl ? 0 : dp(16)", "buttonParams.rightMargin = rtl ? dp(16) : 0",
    "new InsetDrawable(feedback,", "clearFill(Color.TRANSPARENT)",
    "android.R.attr.state_pressed", "android.R.attr.state_focused", "android.R.attr.state_hovered",
    "actionIndex = rtl ? 0 : 1", "addView(clear, actionIndex)",
    "LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)", "clear.setMaxWidth(cap)",
    "setEllipsize(TextUtils.TruncateAt.END)", "LocaleController.isRTL", "R.string.Recent",
    "filtered ? R.string.Clear : R.string.ClearButton", "clear.setOnClickListener(onClear)",
    "R.string.ClearSearchAlertPartialTitle : R.string.ClearSearchAlertTitle",
):
    assert term in view, term
assert "key_graySection" not in view and "canvas.drawRect" not in view
assert view.index("clear.setMinHeight(dp(48))") > view.index("label.setSingleLine(true)"), "setSingleLine resets minHeight"
assert "setStroke(" not in view and "new int[0], clearFill(Color.TRANSPARENT)" in view
assert view.index("android.R.attr.state_focused") < view.index("new int[0], clearFill")
assert adapter.count("new app.nebulagram.ui.NebulaRecentHeader(mContext)") == 1
assert "type != VIEW_TYPE_RECENT_HEADER" in adapter
assert "R.string.Recent)" not in adapter

# Run the actual adapter routing and listener, not a second implementation.
constants = "\n".join(re.findall(r"static (?:final )?int VIEW_TYPE_\w+ = \d+;", adapter))
route = adapter.split("public int getItemViewType(int i) {", 1)[1]
route = route[route.index("if (!searchResultHashtags.isEmpty())"):route.index("if (!searchTopics.isEmpty())")]
binding = adapter.split("case VIEW_TYPE_RECENT_HEADER:", 2)[2].split("break;", 1)[0]
binding = binding.replace("((app.nebulagram.ui.NebulaRecentHeader) holder.itemView)", "header")
fixture = """
import java.util.*;
class RecentTest {
    CONSTANTS
    static List<Integer> publicPosts = new ArrayList<>(), searchResultHashtags = new ArrayList<>();
    static boolean hints, searchWas;
    static int recent, clears;
    static boolean hasHints() { return hints; }
    static boolean isRecentSearchDisplayed() { return getRecentItemsCount() > 0; }
    static int getRecentItemsCount() { return (hints ? 1 : 0) + (recent == 0 ? 0 : recent + 1); }
    static int route(int i) { ROUTE return -1; }
    interface Delegate { void needClearList(); }
    static Delegate delegate;
    static class Header {
        boolean filtered;
        java.util.function.Consumer<Object> listener;
        void bind(boolean f, java.util.function.Consumer<Object> c) { filtered = f; listener = c; }
    }
    static Header header = new Header();
    static void bind() { BINDING }
    public static void main(String[] args) {
        for (int count : new int[]{0, 3}) {
            publicPosts = Collections.nCopies(count, 1);
            int i = count > 0 ? count + 1 : 0;
            if (count > 0) assert route(0) == VIEW_TYPE_GRAY_SECTION && route(count) == VIEW_TYPE_PUBLIC_POST;
            for (boolean has : new boolean[]{true, false}) {
                hints = has;
                int first = i + (has ? 1 : 0);
                if (has) assert route(i) == VIEW_TYPE_CATEGORY_LIST;
                recent = 0;
                assert route(first) == -1;
                recent = 2;
                assert route(first) == VIEW_TYPE_RECENT_HEADER;
                assert route(first + 1) == VIEW_TYPE_PROFILE_CELL && route(first + 2) == VIEW_TYPE_PROFILE_CELL;
                assert route(first + 3) == -1;
            }
        }
        searchResultHashtags.add(1);
        assert route(0) == VIEW_TYPE_GRAY_SECTION && route(1) == VIEW_TYPE_HASHTAG_CELL;
        for (boolean filtered : new boolean[]{false, true, false}) {
            int before = clears;
            searchWas = filtered;
            delegate = () -> clears++;
            bind();
            assert header.filtered == filtered && clears == before;
            header.listener.accept(null);
            delegate = null;
            header.listener.accept(null);
            assert clears == before + 1;
        }
    }
}
""".replace("CONSTANTS", constants).replace("ROUTE", route).replace("BINDING", binding)
with tempfile.TemporaryDirectory() as temp:
    file = Path(temp) / "RecentTest.java"
    file.write_text(fixture, encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", str(file)], check=True)
    subprocess.run(["java", "-ea", "-cp", temp, "RecentTest"], check=True)
print("OK: recents only, hints, public posts, hashtags, filtered rebind, confirmation delegate, accessible layout")
