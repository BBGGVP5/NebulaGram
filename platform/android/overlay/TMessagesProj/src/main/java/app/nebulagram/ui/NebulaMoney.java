package app.nebulagram.ui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only scan a short stretch of the tapped layout, never the chat history. */
public final class NebulaMoney {
    private static final String SPACE = "[ \\u00a0\\u202f]";
    private static final String UNIT = "(?:US\\$|[$€₽£¥₴₸₹₺]|USD|EUR|RUB|RUR|GBP|JPY|CNY|UAH|KZT|BYN|TRY|INR|GEL|AMD|AZN|KGS|UZS|CHF|PLN|AED|ILS|CAD|AUD|BRL|THB|VND|MDL|NGN|PHP|HUF|CZK|евро|руб(?:\\.|ль|ля|лей)?|доллар(?:а|ов|ы)?|тенге|грн)";
    private static final String NUMBER = "[+−-]?(?:\\d{1,3}(?:" + SPACE + "\\d{3}){1,5}|\\d{1,3}(?:,\\d{3}){1,5}(?:\\.\\d{1,4})?|\\d{1,16})(?:[.,]\\d{1,4})?";
    private static final String SCALE = "(thousand|million|billion|тыс\\.?|млн|млрд|трлн|миллион(?:а|ов)?|миллиард(?:а|ов)?|[kкmb])";
    private static final String GAP = SPACE + "{0,3}";
    private static final Pattern MONEY = Pattern.compile("(?<![\\p{L}\\p{N}_@#])(?:(?:(" + UNIT + ")" + GAP
            + "(" + NUMBER + ")(?:" + GAP + SCALE + ")?)|(?:" + "(" + NUMBER + ")(?:" + GAP + SCALE + ")?"
            + GAP + "(" + UNIT + ")))(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public final int start, end;
    public final String source, label;
    private final BigDecimal amount;

    private NebulaMoney(int start, int end, String label, String source, BigDecimal amount) {
        this.start = start;
        this.end = end;
        this.label = label;
        this.source = source;
        this.amount = amount;
    }

    public static NebulaMoney find(CharSequence text, int offset) {
        if (text == null || offset < 0 || offset > text.length()) return null;
        int left = Math.max(0, offset - 64), right = Math.min(text.length(), offset + 64);
        Matcher m = MONEY.matcher(text).region(left, right);
        while (m.find() && m.start() <= offset) {
            if (m.end() < offset || m.start() == left && left > 0 || m.end() == right && right < text.length()) continue;
            boolean prefix = m.group(1) != null;
            String code = NebulaInlineCurrency.code(m.group(prefix ? 1 : 6), null);
            // Some supported ISO codes are outside the calculator's short list of aliases.
            if (code == null) {
                String iso = m.group(prefix ? 1 : 6).toUpperCase(Locale.ROOT);
                if (!iso.matches("[A-Z]{3}")) continue;
                code = iso;
            }
            String number = m.group(prefix ? 2 : 4).replace(" ", "").replace("\u00a0","").replace("\u202f","").replace('−','-');
            if (number.matches("[+-]?\\d{1,3}(,\\d{3})+(\\.\\d+)?")) number = number.replace(",","");
            else number = number.replace(',', '.');
            String scale = m.group(prefix ? 3 : 5);
            int power = 0;
            if (scale != null) {
                scale = scale.toLowerCase(Locale.ROOT);
                power = scale.equals("трлн") ? 12 : scale.startsWith("миллиард") || scale.equals("млрд") || scale.equals("b") || scale.equals("billion") ? 9
                        : scale.startsWith("миллион") || scale.equals("млн") || scale.equals("m") || scale.equals("million") ? 6 : 3;
            }
            try {
                return new NebulaMoney(m.start(), m.end(), m.group(), code, new BigDecimal(number).scaleByPowerOfTen(power));
            } catch (NumberFormatException ignored) { return null; }
        }
        return null;
    }

    public String convert(Map<String, Double> rates, String target) {
        if (rates == null || source.equals(target)) return null;
        Double from = rates.get(source), to = rates.get(target);
        if (from == null || to == null || !(from > 0 && to > 0) || from.isInfinite() || to.isInfinite()) return null;
        BigDecimal value = amount.multiply(BigDecimal.valueOf(to)).divide(BigDecimal.valueOf(from), MathContext.DECIMAL64);
        BigDecimal shown = value.abs().compareTo(BigDecimal.ONE) < 0 ? value.round(new MathContext(3, RoundingMode.HALF_UP))
                : value.setScale(value.abs().compareTo(BigDecimal.valueOf(1000)) >= 0 ? 0 : 2, RoundingMode.HALF_UP);
        return "≈ " + NebulaMath.format(shown, true) + " " + NebulaInlineCurrency.label(target);
    }
}
