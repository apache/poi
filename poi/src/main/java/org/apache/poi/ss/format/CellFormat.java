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

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JLabel;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.ConditionalFormatting;
import org.apache.poi.ss.usermodel.ConditionalFormattingRule;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.util.DateFormatConverter;
import org.apache.poi.util.LocaleUtil;

/**
 * Format a value according to the standard Excel behavior.  This "standard" is
 * not explicitly documented by Microsoft, so the behavior is determined by
 * experimentation; see the tests.
 * <p>
 * An Excel format has up to four parts, separated by semicolons.  Each part
 * specifies what to do with particular kinds of values, depending on the number
 * of parts given:
 * <dl>
 * <dt>One part (example: {@code [Green]#.##})</dt>
 * <dd>If the value is a number, display according to this one part (example: green text,
 * with up to two decimal points). If the value is text, display it as is.</dd>
 *
 * <dt>Two parts (example: {@code [Green]#.##;[Red]#.##})</dt>
 * <dd>If the value is a positive number or zero, display according to the first part (example: green
 * text, with up to two decimal points); if it is a negative number, display
 * according to the second part (example: red text, with up to two decimal
 * points). If the value is text, display it as is.</dd>
 *
 * <dt>Three parts (example: {@code [Green]#.##;[Black]#.##;[Red]#.##})</dt>
 * <dd>If the value is a positive
 * number, display according to the first part (example: green text, with up to
 * two decimal points); if it is zero, display according to the second part
 * (example: black text, with up to two decimal points); if it is a negative
 * number, display according to the third part (example: red text, with up to
 * two decimal points). If the value is text, display it as is.</dd>
 *
 * <dt>Four parts (example: {@code [Green]#.##;[Black]#.##;[Red]#.##;[@]})</dt>
 * <dd>If the value is a positive number, display according to the first part (example: green text,
 * with up to two decimal points); if it is zero, display according to the
 * second part (example: black text, with up to two decimal points); if it is a
 * negative number, display according to the third part (example: red text, with
 * up to two decimal points). If the value is text, display according to the
 * fourth part (example: text in the cell's usual color, with the text value
 * surround by brackets).</dd>
 * </dl>
 * <p>
 * A given format part may specify a given Locale, by including something
 *  like {@code [$$-409]} or {@code [$&pound;-809]} or {@code [$-40C]}. These
 *  are (currently) largely ignored. You can use {@link DateFormatConverter}
 *  to look these up into Java Locales if desired.
 * <p>
 * In addition to these, there is a general format that is used when no format
 * is specified.
 *
 * TODO Merge this with {@link DataFormatter} so we only have one set of
 *  code for formatting numbers.
 * TODO Re-use parts of this logic with {@link ConditionalFormatting} /
 *  {@link ConditionalFormattingRule} for reporting stylings which do/don't apply
 * TODO Support the full set of modifiers, including alternate calendars and
 *  native character numbers, as documented at https://help.libreoffice.org/Common/Number_Format_Codes
 */
public class CellFormat {
    /** The logger to use in the formatting code. */
    private static final Logger LOG = PoiLogManager.getLogger(CellFormat.class);

    private static final String EMPTY_SECTION = "\"\"";

    /** A section with a color, condition or locale and no format text */
    private static final Pattern NO_FORMAT_TEXT = Pattern.compile(
            "(?:" + CellFormatPart.COLOR_PAT.pattern() + ")?" +
            "(?:\\[" + CellFormatPart.CONDITION_PAT.pattern() + "])?" +
            "(?:\\[\\$-[0-9a-f]+])?",
            Pattern.COMMENTS | Pattern.CASE_INSENSITIVE);

    private static final Pattern ONE_PART = Pattern.compile(
            CellFormatPart.FORMAT_PAT.pattern() + "(;|$)",
            Pattern.COMMENTS | Pattern.CASE_INSENSITIVE);

    /*
     * Cells that cannot be formatted, e.g. cells that have a date or time
     * format and have an invalid date or time value, are displayed as 255
     * pound signs ("#").
     */
    private static final String INVALID_VALUE_FOR_FORMAT =
            "###################################################" +
            "###################################################" +
            "###################################################" +
            "###################################################" +
            "###################################################";

    private static final String QUOTE = "\"";

    private final Locale locale;
    private final String format;
    private final CellFormatPart posNumFmt;
    private final CellFormatPart zeroNumFmt;
    private final CellFormatPart negNumFmt;
    private final CellFormatPart textFmt;
    private final int formatPartCount;

    private static CellFormat createGeneralFormat(final Locale locale) {
        return new CellFormat(locale, "General") {
            @Override
            public CellFormatResult apply(Object value) {
                String text = (new CellGeneralFormatter(locale)).format(value);
                return new CellFormatResult(true, text, null);
            }
        };
    }

    /**
     * Maps a format string to its parsed version for efficiencies sake.
     * <p>
     * The parsed version is held by a weak reference: a {@code CellFormat} refers to its own format string,
     * so holding it strongly would keep the weak key, and with it the entry, reachable forever.
     */
    private static final Map<Locale, Map<String, WeakReference<CellFormat>>> formatCache =
            new WeakHashMap<>();

    /** Guards {@link #formatCache}. A private lock, so other code can't block it by locking the class */
    private static final Object FORMAT_CACHE_LOCK = new Object();

    /**
     * Returns a CellFormat that applies the given format.  Two calls
     * with the same format may or may not return the same object.
     *
     * @param format The format.
     *
     * @return A CellFormat that applies the given format.
     */
    public static CellFormat getInstance(String format) {
        return getInstance(LocaleUtil.getUserLocale(), format);
    }

    /**
     * Returns a CellFormat that applies the given format.  Two calls
     * with the same format may or may not return the same object.
     *
     * @param locale The locale.
     * @param format The format.
     *
     * @return A CellFormat that applies the given format.
     */
    public static CellFormat getInstance(Locale locale, String format) {
        CellFormat fmt = getCachedInstance(locale, format);
        if (fmt != null) {
            return fmt;
        }

        // parse outside the lock, so that threads formatting with other formats are not held up
        CellFormat parsed;
        // an empty format has no sections, and is shown as General
        if (format.isEmpty() || format.equals("General") || format.equals("@"))
            parsed = createGeneralFormat(locale);
        else
            parsed = new CellFormat(locale, format);

        synchronized (FORMAT_CACHE_LOCK) {
            Map<String, WeakReference<CellFormat>> formatMap =
                    formatCache.computeIfAbsent(locale, k -> new WeakHashMap<>());
            // another thread may have cached the same format in the meantime
            WeakReference<CellFormat> cached = formatMap.get(format);
            fmt = cached == null ? null : cached.get();
            if (fmt == null) {
                fmt = parsed;
                formatMap.put(format, new WeakReference<>(fmt));
            }
        }
        return fmt;
    }

    private static CellFormat getCachedInstance(Locale locale, String format) {
        synchronized (FORMAT_CACHE_LOCK) {
            Map<String, WeakReference<CellFormat>> formatMap = formatCache.get(locale);
            WeakReference<CellFormat> cached = formatMap == null ? null : formatMap.get(format);
            return cached == null ? null : cached.get();
        }
    }

    /**
     * Creates a new object.
     *
     * @param format The format.
     */
    private CellFormat(Locale locale, String format) {
        this.locale = locale;
        this.format = format;
        CellFormatPart defaultTextFormat = new CellFormatPart(locale, "@");
        Matcher m = ONE_PART.matcher(format);
        List<CellFormatPart> parts = new ArrayList<>();
        String lastDesc = "";
        int end = 0;
        boolean separatorLast = false;

        try {
            while (m.find()) {
                // As in Excel, an empty section shows nothing: 0;-0;;@ hides zeros and ;;; hides every value
                if (addEmptySections(locale, parts, format.substring(end, m.start()))) {
                    lastDesc = "";
                }
                end = m.end();
                // the last group is the separator: a ; taken by \; _; or *; belongs to the section
                separatorLast = ";".equals(m.group(m.groupCount()));
                try {
                    String valueDesc = m.group();

                    // Strip out the semicolon if it's there
                    if (separatorLast)
                        valueDesc = valueDesc.substring(0, valueDesc.length() - 1);

                    // As in Excel, such a section shows the value as General: 0;[Red] is 0;[Red]General
                    if (!valueDesc.isEmpty() && NO_FORMAT_TEXT.matcher(valueDesc).matches()) {
                        valueDesc += "General";
                    }

                    lastDesc = valueDesc;
                    parts.add(new CellFormatPart(locale, valueDesc));
                } catch (RuntimeException e) {
                    LOG.warn("Invalid format: {}", CellFormatter.quote(m.group()), e);
                    parts.add(null);
                }
            }
            String rest = format.substring(end);
            // a separator at the very end is followed by one more empty section
            boolean emptyLast = rest.isEmpty() ? separatorLast : rest.endsWith(";");
            if (addEmptySections(locale, parts, emptyLast ? rest + ";" : rest)) {
                lastDesc = "";
            }
        } catch (StackOverflowError e) {
            // very complex formats can cause the regex-parsing to exceed the available stack
            // we want to handle this more gracefully by catching it and reporting a bit more
            // details in the error message
            throw new IllegalStateException("The provided format is too complex: " + format +
                    ", you can try to increase Java Stack size via commandline argument '-Xss' " +
                    "to allow handling this format");
        }

        // as in Excel, an empty format is General
        if (parts.isEmpty()) {
            parts.add(new CellFormatPart(locale, "General"));
        }

        // As in Excel, a last section with a text placeholder (@) is the text section, however few sections
        // there are: "ID: "@ formats text only, and 0.00;@ is one number section and the text section.
        CellFormatPart lastTextFormat = null;
        if (!parts.isEmpty() && parts.size() < 4) {
            CellFormatPart last = parts.get(parts.size() - 1);
            // a section of literal text only, such as "ZERO", is a number section
            if (last != null && last.getCellFormatType() == CellFormatType.TEXT
                    && hasTextPlaceholder(lastDesc)) {
                lastTextFormat = last;
                parts.remove(parts.size() - 1);
                if (parts.isEmpty()) {
                    // no number section: numbers are shown as General
                    parts.add(new CellFormatPart(locale, "General"));
                }
            }
        }

        formatPartCount = parts.size();

        switch (formatPartCount) {
        case 1:
            posNumFmt = parts.get(0);
            negNumFmt = null;
            zeroNumFmt = null;
            textFmt = lastTextFormat != null ? lastTextFormat : defaultTextFormat;
            break;
        case 2:
            posNumFmt = parts.get(0);
            negNumFmt = parts.get(1);
            zeroNumFmt = null;
            textFmt = lastTextFormat != null ? lastTextFormat : defaultTextFormat;
            break;
        case 3:
            posNumFmt = parts.get(0);
            negNumFmt = parts.get(1);
            zeroNumFmt = parts.get(2);
            textFmt = defaultTextFormat;
            break;
        case 4:
        default:
            posNumFmt = parts.get(0);
            negNumFmt = parts.get(1);
            zeroNumFmt = parts.get(2);
            textFmt = parts.get(3);
            break;
        }
    }

    /**
     * Adds an empty section, which shows nothing, for each section separator in text that no section has taken.
     *
     * @return whether any section was added
     */
    private static boolean addEmptySections(Locale locale, List<CellFormatPart> parts, String skipped) {
        boolean added = false;
        for (int i = 0; i < skipped.length(); i++) {
            if (skipped.charAt(i) == ';') {
                parts.add(new CellFormatPart(locale, EMPTY_SECTION));
                added = true;
            }
        }
        return added;
    }

    /**
     * Returns whether a format section has a text placeholder (@) that is not quoted, escaped or in brackets.
     */
    private static boolean hasTextPlaceholder(String section) {
        boolean quoted = false;
        boolean bracketed = false;
        for (int i = 0; i < section.length(); i++) {
            char ch = section.charAt(i);
            if (quoted) {
                quoted = ch != '"';
            } else if (bracketed) {
                bracketed = ch != ']';
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == '[') {
                bracketed = true;
            } else if (ch == '\\' || ch == '_' || ch == '*') {
                // the next character is a literal, a space of its width or a fill character
                i++;
            } else if (ch == '@') {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the result of applying the format to the given value.  If the
     * value is a number (a type of {@link Number} object), the correct number
     * format type is chosen; otherwise it is considered a text object.
     *
     * @param value The value
     *
     * @return The result, in a {@link CellFormatResult}.
     */
    public CellFormatResult apply(Object value) {
        if (value instanceof Number num) {
            double val = num.doubleValue();

            // check if one of the conditions below would fail with NPE
            if (val < 0 && (
                    (formatPartCount == 2 && posNumFmt == null) ||
                    (formatPartCount > 1 && negNumFmt == null))) {
                throw new IllegalStateException("Cannot apply format " + format + " on object " + value + " with empty posNumFmt : "
                    + posNumFmt + " or negNumFmt " + negNumFmt + ", formatPartCount: " + formatPartCount);
            }

            if (val < 0 &&
                    ((formatPartCount == 2
                            && !posNumFmt.hasCondition() && !negNumFmt.hasCondition())
                    || (formatPartCount == 3 && !negNumFmt.hasCondition())
                    || (formatPartCount == 4 && !negNumFmt.hasCondition()))) {
                // The negative number format has the negative formatting required,
                // e.g. minus sign or brackets, so pass a positive value so that
                // the default leading minus sign is not also output
                return negNumFmt.apply(-val);
            } else {
                CellFormatPart applicableFormatPart = getApplicableFormatPart(val);
                if (applicableFormatPart == null) {
                    throw new IllegalStateException("Cannot apply format " + format + " on object " + value + ", no applicable format part found ("
                            + "posNumFmt: " + posNumFmt + ", negNumFmt: " + negNumFmt + ", zeroNumFmt: " + zeroNumFmt);
                }
                if (applicableFormatPart.getCellFormatType() == CellFormatType.DATE
                        && !DateUtil.isValidExcelDate(val)) {
                    // as for a cell: a number that is not a date, such as a negative one, can't be shown as a date
                    return apply(INVALID_VALUE_FOR_FORMAT);
                }
                return applicableFormatPart.apply(val);
            }
        } else if (value instanceof java.util.Date d) {
            // Don't know (and can't get) the workbook date windowing (1900 or 1904)
            // so assume 1900 date windowing
            double numericValue = DateUtil.getExcelDate(d);
            if (DateUtil.isValidExcelDate(numericValue)) {
                CellFormatPart part = getApplicableFormatPart(numericValue);
                // Only a date part formats the Date itself; elapsed and number parts take its serial number, as in Excel
                return part.getCellFormatType() == CellFormatType.DATE
                        ? part.apply(value) : part.apply(numericValue);
            } else {
                throw new IllegalArgumentException("value " + numericValue + " of date " + value + " is not a valid Excel date");
            }
        } else {
            if (textFmt == null) {
                throw new IllegalStateException("Cannot apply format " + format + " on object " + value + " with empty format");
            }

            return textFmt.apply(value);
        }
    }

    /**
     * Returns the result of applying the format to the given date.
     *
     * @param date         The date.
     * @param numericValue The numeric value for the date.
     *
     * @return The result, in a {@link CellFormatResult}.
     */
    private CellFormatResult apply(Date date, double numericValue) {
        return getApplicableFormatPart(numericValue).apply(date);
    }

    /**
     * Fetches the appropriate value from the cell, and returns the result of
     * applying it to the appropriate format.  For formula cells, the computed
     * value is what is used.
     *
     * @param c The cell.
     *
     * @return The result, in a {@link CellFormatResult}.
     */
    public CellFormatResult apply(Cell c) {
        switch (ultimateType(c)) {
        case BLANK:
            return apply("");
        case BOOLEAN:
            return apply(c.getBooleanCellValue());
        case NUMERIC:
            double value = c.getNumericCellValue();
            if (getApplicableFormatPart(value).getCellFormatType() == CellFormatType.DATE) {
                if (DateUtil.isValidExcelDate(value)) {
                    return apply(c.getDateCellValue(), value);
                } else {
                    return apply(INVALID_VALUE_FOR_FORMAT);
                }
            } else {
                return apply(value);
            }
        case STRING:
            return apply(c.getStringCellValue());
        default:
            return apply("?");
        }
    }

    /**
     * Uses the result of applying this format to the value, setting the text
     * and color of a label before returning the result.
     *
     * @param label The label to apply to.
     * @param value The value to process.
     *
     * @return The result, in a {@link CellFormatResult}.
     */
    public CellFormatResult apply(JLabel label, Object value) {
        CellFormatResult result = apply(value);
        label.setText(result.text);
        if (result.textColor != null) {
            label.setForeground(result.textColor);
        }
        return result;
    }

    /**
     * Uses the result of applying this format to the given date, setting the text
     * and color of a label before returning the result.
     *
     * @param label        The label to apply to.
     * @param date         The date.
     * @param numericValue The numeric value for the date.
     *
     * @return The result, in a {@link CellFormatResult}.
     */
    private CellFormatResult apply(JLabel label, Date date, double numericValue) {
        CellFormatResult result = apply(date, numericValue);
        label.setText(result.text);
        if (result.textColor != null) {
            label.setForeground(result.textColor);
        }
        return result;
    }

    /**
     * Fetches the appropriate value from the cell, and uses the result, setting
     * the text and color of a label before returning the result.
     *
     * @param label The label to apply to.
     * @param c     The cell.
     *
     * @return The result, in a {@link CellFormatResult}.
     */
    public CellFormatResult apply(JLabel label, Cell c) {
        switch (ultimateType(c)) {
            case BLANK:
                return apply(label, "");
            case BOOLEAN:
                return apply(label, c.getBooleanCellValue());
            case NUMERIC:
                double value = c.getNumericCellValue();
                if (getApplicableFormatPart(value).getCellFormatType() == CellFormatType.DATE) {
                    if (DateUtil.isValidExcelDate(value)) {
                        return apply(label, c.getDateCellValue(), value);
                    } else {
                        return apply(label, INVALID_VALUE_FOR_FORMAT);
                    }
                } else {
                    return apply(label, value);
                }
            case STRING:
                return apply(label, c.getStringCellValue());
            default:
                return apply(label, "?");
            }
    }

    /**
     * Returns the {@link CellFormatPart} that applies to the value.  Result
     * depends on how many parts the cell format has, the cell value and any
     * conditions.  The value must be a {@link Number}.
     *
     * @param value The value.
     * @return The {@link CellFormatPart} that applies to the value.
     */
    private CellFormatPart getApplicableFormatPart(Object value) {

        if (value instanceof Number num) {

            double val = num.doubleValue();

            if (posNumFmt == null) {
                throw new IllegalStateException(
                        "Cannot apply cell format, check for warning logs during creation of format: " + format);
            }

            if (formatPartCount == 1) {
                if (!posNumFmt.hasCondition()
                        || (posNumFmt.hasCondition() && posNumFmt.applies(val))) {
                    return posNumFmt;
                } else {
                    return new CellFormatPart(locale, "General");
                }
            } else if (formatPartCount == 2) {
                if ((!posNumFmt.hasCondition() && val >= 0)
                        || (posNumFmt.hasCondition() && posNumFmt.applies(val))) {
                    return posNumFmt;
                } else {
                    if (negNumFmt == null) {
                        throw new IllegalStateException(
                                "Cannot apply cell format, check for warning logs during creation of format: " + format);
                    }

                    if (!negNumFmt.hasCondition()
                            || (negNumFmt.hasCondition() && negNumFmt.applies(val))) {
                        return negNumFmt;
                    } else {
                        // Return ###...### (255 #s) to match Excel 2007 behaviour
                        return new CellFormatPart(QUOTE + INVALID_VALUE_FOR_FORMAT + QUOTE);
                    }
                }
            } else {
                if ((!posNumFmt.hasCondition() && val > 0)
                        || (posNumFmt.hasCondition() && posNumFmt.applies(val))) {
                    return posNumFmt;
                } else {
                    if (negNumFmt == null) {
                        throw new IllegalStateException(
                                "Cannot apply cell format, check for warning logs during creation of format: " + format);
                    }

                    if ((!negNumFmt.hasCondition() && val < 0)
                            || (negNumFmt.hasCondition() && negNumFmt.applies(val))) {
                        return negNumFmt;
                        // Only the first two format parts can have conditions
                    } else {
                        return zeroNumFmt;
                    }
                }
            }
        } else {
            throw new IllegalArgumentException("value must be a Number");
        }

    }

    /**
     * Returns the ultimate cell type, following the results of formulas.  If
     * the cell is a {@link CellType#FORMULA}, this returns the result of
     * {@link Cell#getCachedFormulaResultType()}.  Otherwise this returns the
     * result of {@link Cell#getCellType()}.
     *
     * @param cell The cell.
     *
     * @return The ultimate type of this cell.
     */
    public static CellType ultimateType(Cell cell) {
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA)
            return cell.getCachedFormulaResultType();
        else
            return type;
    }

    /**
     * Returns {@code true} if the other object is a CellFormat object
     * with the same format.
     *
     * @param obj The other object.
     *
     * @return {@code true} if the two objects are equal.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj)
            return true;
        if (obj instanceof CellFormat that) {
            return format.equals(that.format);
        }
        return false;
    }

    /**
     * Returns a hash code for the format.
     *
     * @return A hash code for the format.
     */
    @Override
    public int hashCode() {
        return format.hashCode();
    }
}
