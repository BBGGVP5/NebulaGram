package app.nebulagram.ui;

/** All trailing controls keep their full hit area before the text is measured. */
public final class NebulaComposerSlots {
    private NebulaComposerSlots() { }
    public static int toolsInset(int nativeInset, int emojiSlot, int gap, boolean ios, int giftSlot) {
        return Math.max(nativeInset, ios ? emojiSlot : 0) + giftSlot + gap;
    }
    public static int captionInset(int nativeRightMargin, int confirmationInset, int gap) {
        return Math.max(0, confirmationInset + gap - nativeRightMargin);
    }
    /** A reply keeps the recording dot on a separate island even in the iOS style. */
    public static int recordingTimerMarginDp(boolean split, boolean ios, boolean hasPreview) {
        if (!split) return 6;
        return ios && !hasPreview ? 2 : 30;
    }

    public static int accessoryHeight(boolean splitComposer, boolean aiVisible, int slot, int gap) {
        return splitComposer && aiVisible ? slot * 2 + gap : 0;
    }
}
