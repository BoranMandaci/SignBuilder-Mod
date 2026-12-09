package com.boran.signbuilder.util;

public final class SignText {
    private SignText() {}

    public static String clean(String text, int maxLength) {
        StringBuilder result = new StringBuilder();
        text.codePoints().filter(code -> !Character.isISOControl(code) && code != 0xA7
                        && (code < Character.MIN_SURROGATE || code > Character.MAX_SURROGATE))
                .limit(maxLength).forEach(result::appendCodePoint);
        return result.toString();
    }
}
