/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */
package org.apache.poi.ss.format;

import java.util.Formatter;
import java.util.Locale;

import org.apache.poi.util.Internal;

import org.apache.poi.util.LocaleUtil;

/**
 * A formatter for the default "General" cell format.
 */
public class CellGeneralFormatter extends CellFormatter {
    /** In the result of {@link #parseGeneralWithText(String)}, where the value goes. */
    @Internal
    public static final char VALUE_PLACEHOLDER = '\u0000';

    /** Placeholders for digits, text and dates, section separators and brackets. */
    private static final String NOT_TEXT = "0#?@;[]yYmMdDhHsS";

    /** The text around the value, with a {@link #VALUE_PLACEHOLDER} for the value, or null if there is none. */
    private final String textAroundValue;

    /** Creates a new general formatter. */
    public CellGeneralFormatter() {
        this(LocaleUtil.getUserLocale());
    }
    /** Creates a new general formatter. */
    public CellGeneralFormatter(Locale locale) {
        super(locale, "General");
        textAroundValue = null;
    }

    /**
     * Creates a general formatter for a format section, which can have text around General,
     * such as {@code "Kd "General} or {@code General" units"}.
     */
    CellGeneralFormatter(Locale locale, String section) {
        super(locale, section);
        textAroundValue = parseGeneralWithText(section);
    }

    /**
     * Parses a format section that has text around General, such as {@code "Kd "General},
     * {@code General" units"} or {@code -General}.
     *
     * @param section the format section, without a color or a condition
     * @return the text to show, with a {@link #VALUE_PLACEHOLDER} for the General, or {@code null}
     *  if the section is not General with text: it does not have one General that is not quoted or
     *  escaped (Excel rejects a format with two), or it has a placeholder for a digit, text or a date
     */
    @Internal
    public static String parseGeneralWithText(String section) {
        String text = parseText(section);
        if (text == null) {
            return null;
        }
        int value = text.indexOf(VALUE_PLACEHOLDER);
        return value >= 0 && value == text.lastIndexOf(VALUE_PLACEHOLDER) ? text : null;
    }

    /**
     * Parses a format section that only has text, such as {@code "n/a"} or {@code \\-}.
     *
     * @param section the format section, without a color or a condition
     * @return the text to show, or {@code null} if the section has a General that is not quoted or escaped,
     *  or a placeholder for a digit, text or a date
     */
    @Internal
    public static String parseTextOnly(String section) {
        String text = parseText(section);
        return text == null || text.indexOf(VALUE_PLACEHOLDER) >= 0 ? null : text;
    }

    /**
     * @return the text of the section, with a {@link #VALUE_PLACEHOLDER} for each General, or {@code null}
     *  if it has a placeholder for a digit, text or a date
     */
    private static String parseText(String section) {
        if (section == null) {
            return null;
        }
        final int length = section.length();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            char c = section.charAt(i);
            if (c == '"') {
                int end = section.indexOf('"', i + 1);
                if (end < 0) {
                    return null;
                }
                sb.append(section, i + 1, end);
                i = end;
            } else if (c == '\\' || c == '_' || c == '*') {
                // takes the next character: a literal, a space of its width or a fill character (not shown)
                if (i + 1 < length) {
                    int next = section.codePointAt(i + 1);
                    if (c == '\\') {
                        sb.appendCodePoint(next);
                    } else if (c == '_') {
                        sb.append(' ');
                    }
                    i += Character.charCount(next);
                }
            } else if (section.regionMatches(true, i, "General", 0, 7)) {
                sb.append(VALUE_PLACEHOLDER);
                i += 6;
            } else if (NOT_TEXT.indexOf(c) >= 0) {
                return null;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * The general style is not quite the same as any other, or any combination
     * of others.
     *
     * @param toAppendTo The buffer to append to.
     * @param value      The value to format.
     */
    @Override
    public void formatValue(StringBuffer toAppendTo, Object value) {
        if (textAroundValue == null) {
            formatGeneral(toAppendTo, value);
            return;
        }
        Object shown = value;
        if (value instanceof Number num && num.doubleValue() < 0) {
            // the sign comes before the text, as for "Kd "0
            toAppendTo.append('-');
            shown = -num.doubleValue();
        }
        for (int i = 0; i < textAroundValue.length(); i++) {
            char c = textAroundValue.charAt(i);
            if (c == VALUE_PLACEHOLDER) {
                formatGeneral(toAppendTo, shown);
            } else {
                toAppendTo.append(c);
            }
        }
    }

    private void formatGeneral(StringBuffer toAppendTo, Object value) {
        if (value instanceof Number num) {
            double val = num.doubleValue();
            if (val == 0) {
                toAppendTo.append('0');
                return;
            }

            String fmt;
            double exp = Math.log10(Math.abs(val));
            boolean stripZeros = true;
            if (exp > 10 || exp < -9)
                fmt = "%1.5E";
            else if ((long) val != val)
                fmt = "%1.9f";
            else {
                fmt = "%1.0f";
                stripZeros = false;
            }

            try (Formatter formatter = new Formatter(toAppendTo, locale)) {
                formatter.format(locale, fmt, value);
            }
            if (stripZeros) {
                // strip off trailing zeros
                int removeFrom;
                if (fmt.endsWith("E"))
                    removeFrom = toAppendTo.lastIndexOf("E") - 1;
                else
                    removeFrom = toAppendTo.length() - 1;
                while (toAppendTo.charAt(removeFrom) == '0') {
                    toAppendTo.deleteCharAt(removeFrom--);
                }
                if (toAppendTo.charAt(removeFrom) == '.') {
                    toAppendTo.deleteCharAt(removeFrom--);
                }
            }
        } else if (value instanceof Boolean) {
            toAppendTo.append(value.toString().toUpperCase(Locale.ROOT));
        } else {
            toAppendTo.append(value);
        }
    }

    /** Equivalent to {@link #formatValue(StringBuffer,Object)}. {@inheritDoc}. */
    @Override
    public void simpleValue(StringBuffer toAppendTo, Object value) {
        formatGeneral(toAppendTo, value);
    }
}
