package net.pinkcats.NutUI.menu.Connect;

import java.math.BigDecimal;
import java.util.Map;

public final class MenuActionFieldsRegression {
    public static void main(String[] args) {
        accepts(0, false);
        accepts(48, false);
        accepts(73, true);
        accepts(100, true);
        rejects(Map.of("percent", -1, "forced", false));
        rejects(Map.of("percent", 101, "forced", true));
        rejects(Map.of("percent", new BigDecimal("40.5"), "forced", true));
        rejects(Map.of("percent", "40", "forced", true));
        rejects(Map.of("percent", 40, "forced", "true"));
        rejects(Map.of("percent", 40, "forced", 1));
        rejects(Map.of("forced", false));
        rejects(Map.of("percent", 40));
        if (!Integer.valueOf(-30000000).equals(MenuActionFields.integer(new BigDecimal("-30000000")))
                || MenuActionFields.integer(new BigDecimal("2147483648")) != null
                || MenuActionFields.integer(new BigDecimal("1.000000000000000001")) != null
                || MenuActionFields.integer(new BigDecimal("1E20")) != null
                || MenuActionFields.integer(new BigDecimal("1E-20")) != null
                || MenuActionFields.integer("12") != null) {
            throw new AssertionError("Menu coordinates must be exact integers");
        }
        System.out.println("Menu action field regression passed (18 cases)");
    }

    private static void accepts(int percent, boolean forced) {
        var result = MenuActionFields.scrollerSettings(Map.of("percent", BigDecimal.valueOf(percent), "forced", forced));
        if (!new MenuActionFields.ScrollerSettings(percent, forced).equals(result)) {
            throw new AssertionError("Valid clock settings were not preserved");
        }
    }

    private static void rejects(Map<String, Object> fields) {
        if (MenuActionFields.scrollerSettings(fields) != null) {
            throw new AssertionError("Invalid clock settings were accepted");
        }
    }
}
