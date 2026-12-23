package net.pinkcats.NutUI.menu.Connect;

import java.math.BigDecimal;
import java.util.Map;

public final class MenuActionFields {
    private MenuActionFields() {
    }

    public static Integer integer(Object value) {
        if (value instanceof Integer integer) {
            return integer;
        }
        if (value instanceof BigDecimal number) {
            if (number.signum() == 0) {
                return 0;
            }
            // Bound the exponent before exact conversion, without expanding the decimal.
            long integerDigits = (long) number.precision() - number.scale();
            if (integerDigits < 1 || integerDigits > 10) {
                return null;
            }
            try {
                return number.intValueExact();
            } catch (ArithmeticException invalid) {
                return null;
            }
        }
        return null;
    }

    public static ScrollerSettings scrollerSettings(Map<String, Object> fields) {
        Integer percent = integer(fields.get("percent"));
        if (percent == null || percent < 0 || percent > 100 || !(fields.get("forced") instanceof Boolean forced)) {
            return null;
        }
        return new ScrollerSettings(percent, forced);
    }

    public record ScrollerSettings(int percent, boolean forced) {
    }
}
