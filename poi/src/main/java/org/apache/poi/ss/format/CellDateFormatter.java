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

import java.text.AttributedCharacterIterator;
import java.text.CharacterIterator;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Formatter;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.StringUtil;

/**
 * Formats a date value.
 */
public class CellDateFormatter extends CellFormatter {
    private final boolean amPmUpper;
    private final boolean showM;
    private final boolean showAmPm;
    /** For each month in the format, in order, whether it is shown as its first letter only ("mmmmm") */
    private final boolean[] monthInitials;
    private final DateFormat dateFmt;
    private final String sFmt;
    /** The number of digits shown for the fraction of a second, 0 if it is not shown */
    private final int fractionDigits;

    private static CellDateFormatter SIMPLE_DATE_FORMATTER;

    static class DatePartHandler implements CellFormatPart.PartHandler {
        private boolean amPmUpper;
        private boolean showM;
        private boolean showAmPm;
        private final List<Boolean> monthInitials = new ArrayList<>();
        private String sFmt;
        private int fractionDigits;
        private int mStart = -1;
        private int mLen;
        private boolean mIsMonth;
        /** whether the last date or time part was the hours, so that a following 'm' is the minutes */
        private boolean afterHour;
        private int hStart = -1;
        private int hLen;

        @Override
        public String handlePart(Matcher m, String part, CellFormatType type,
                                 StringBuffer desc) {

            int pos = desc.length();
            char firstCh = part.charAt(0);
            switch (firstCh) {
                case 's':
                case 'S':
                    if (mStart >= 0) {
                        // 'm' or 'mm' before 's' is minutes, not month
                        if (mIsMonth) {
                            for (int i = 0; i < mLen; i++)
                                desc.setCharAt(mStart + i, 'm');
                            monthInitials.remove(monthInitials.size() - 1);
                        }
                        mStart = -1;
                    }
                    afterHour = false;
                    return part.toLowerCase(Locale.ROOT);

                case 'h':
                case 'H':
                    mStart = -1;
                    afterHour = true;
                    hStart = pos;
                    hLen = part.length();
                    return part.toLowerCase(Locale.ROOT);

                case 'd':
                case 'D':
                    mStart = -1;
                    afterHour = false;
                    if (part.length() <= 2)
                        return part.toLowerCase(Locale.ROOT);
                    else
                        return part.toLowerCase(Locale.ROOT).replace('d', 'E');

                case 'm':
                case 'M':
                    if (part.length() > 2) {
                        // three or more are always a month name, never minutes
                        mStart = -1;
                        afterHour = false;
                        boolean initial = part.length() == 5;
                        monthInitials.add(initial);
                        // "mmmmm" is the month's first letter: format the full name, keep its first letter later
                        return initial ? "MMMM" : part.toUpperCase(Locale.ROOT);
                    }
                    mStart = pos;
                    mLen = part.length();
                    // For 'm' right after 'h', output minutes ('m') not month ('M').
                    // Later in the format it is a month again: hh:mm dd/mm/yyyy
                    mIsMonth = !afterHour;
                    afterHour = false;
                    if (!mIsMonth)
                        return part.toLowerCase(Locale.ROOT);
                    monthInitials.add(false);
                    return part.toUpperCase(Locale.ROOT);

                case 'y':
                case 'Y':
                    mStart = -1;
                    afterHour = false;
                    // See https://issues.apache.org/bugzilla/show_bug.cgi?id=53369
                    if (part.length() == 1)
                        part = "yy";
                    else if (part.length() == 3)
                        part = "yyyy";
                    return part.toLowerCase(Locale.ROOT);

                case '0':
                    mStart = -1;
                    int sLen = part.length();
                    fractionDigits = sLen;
                    sFmt = "%0" + (sLen + 2) + "." + sLen + "f";
                    return part.replace('0', 'S');

                case 'a':
                case 'A':
                case 'p':
                case 'P':
                    if (part.length() > 1) {
                        // am/pm marker
                        mStart = -1;
                        showAmPm = true;
                        showM = StringUtil.toLowerCase(part.charAt(1)).equals("m");
                        // For some reason "am/pm" becomes AM or PM, but "a/p" becomes a or p
                        amPmUpper = showM || StringUtil.isUpperCase(part.charAt(0));

                        return "a";
                    }
                    //noinspection fallthrough

                default:
                    return null;
            }
        }

        public void updatePositions(int pos, int offset) {
            if (pos < hStart) {
                hStart += offset;
            }
            if (pos < mStart) {
                mStart += offset;
            }
        }

        public void finish(StringBuffer toAppendTo) {
            if (hStart >= 0 && !showAmPm) {
                for (int i = 0; i < hLen; i++) {
                    toAppendTo.setCharAt(hStart + i, 'H');
                }
            }
        }
    }

    /**
     * Creates a new date formatter with the given specification.
     *
     * @param format The format.
     */
    public CellDateFormatter(String format) {
        this(LocaleUtil.getUserLocale(), format);
    }

    /**
     * Creates a new date formatter with the given specification.
     *
     * @param locale The locale.
     * @param format The format.
     */
    public CellDateFormatter(Locale locale, String format) {
        super(format);
        DatePartHandler partHandler = new DatePartHandler();
        StringBuffer descBuf = CellFormatPart.parseFormat(format,
                CellFormatType.DATE, partHandler);
        partHandler.finish(descBuf);
        amPmUpper = partHandler.amPmUpper;
        showM = partHandler.showM;
        showAmPm = partHandler.showAmPm;
        monthInitials = new boolean[partHandler.monthInitials.size()];
        for (int i = 0; i < monthInitials.length; i++) {
            monthInitials[i] = partHandler.monthInitials.get(i);
        }
        sFmt = partHandler.sFmt;
        fractionDigits = partHandler.fractionDigits;
        dateFmt = new SimpleDateFormat(descBuf.toString(), locale);
        dateFmt.setTimeZone(LocaleUtil.getUserTimeZone());
    }

    @Override
    public synchronized void formatValue(StringBuffer toAppendTo, Object value) {
        if (value == null)
            value = 0.0;
        if (value instanceof Number num) {
            // The number is an Excel serial date, with 1900 date windowing as in CellFormat.apply(Date).
            // It is converted in the time zone this format prints in, which need not be the current user time zone.
            Date date = DateUtil.getJavaDate(num.doubleValue(), false, dateFmt.getTimeZone(), false);
            if (date == null) {
                throw new IllegalArgumentException("value " + num + " is not a valid Excel date");
            }
            // go by the number: 0.9496 seconds are 0.9 with one digit, although the date has 950 milliseconds
            double millis = num.doubleValue() * DateUtil.DAY_MILLISECONDS;
            long unit = shownMillis();
            value = roundToShown(new Date(date.getTime() + Math.round(millis / unit) * unit - Math.round(millis)));
        } else if (value instanceof Date date) {
            value = roundToShown(date);
        }

        AttributedCharacterIterator it = dateFmt.formatToCharacterIterator(value);
        boolean doneAm = false;
        boolean doneMillis = false;
        int monthIdx = -1;

        for (char ch = it.first();
             ch != CharacterIterator.DONE;
             ch = it.next()) {
            if (it.getAttribute(DateFormat.Field.MILLISECOND) != null) {
                if (!doneMillis) {
                    Date dateObj = (Date) value;
                    int pos = toAppendTo.length();
                    try (Formatter formatter = new Formatter(toAppendTo, Locale.ROOT)) {
                        long msecs = dateObj.getTime() % 1000;
                        if (msecs < 0) {
                            msecs += 1000;
                        }
                        formatter.format(locale, sFmt == null ? "%f" : sFmt, msecs / 1000.0);
                    }
                    toAppendTo.delete(pos, pos + 2);
                    doneMillis = true;
                }
            } else if (it.getAttribute(DateFormat.Field.AM_PM) != null) {
                if (!doneAm) {
                    if (showAmPm) {
                        if (amPmUpper) {
                            toAppendTo.append(StringUtil.toUpperCase(ch));
                            if (showM)
                                toAppendTo.append('M');
                        } else {
                            toAppendTo.append(StringUtil.toLowerCase(ch));
                            if (showM)
                                toAppendTo.append('m');
                        }
                    }
                    doneAm = true;
                }
            } else if (it.getAttribute(DateFormat.Field.MONTH) != null) {
                boolean runStart = it.getIndex() == it.getRunStart(DateFormat.Field.MONTH);
                if (runStart) {
                    monthIdx++;
                }
                // of a month shown as its initial ("mmmmm"), keep the first letter only
                if (runStart || monthIdx >= monthInitials.length || !monthInitials[monthIdx]) {
                    toAppendTo.append(ch);
                }
            } else {
                toAppendTo.append(ch);
            }
        }
    }

    /**
     * The milliseconds in the smallest unit of time that is shown: a second, or a digit of its fraction
     */
    private long shownMillis() {
        switch (fractionDigits) {
            case 0:
                return 1000;
            case 1:
                return 100;
            case 2:
                return 10;
            default:
                return 1;
        }
    }

    /**
     * Rounds the date to what is shown, or to the second if the format shows no time. This lets a rounding of the fraction of a second carry into the seconds,
     * as in Excel (00:59.96 shown as {@code mm:ss.0} is 01:00.0).
     */
    private Date roundToShown(Date date) {
        long unit = shownMillis();
        return new Date(Math.round(date.getTime() / (double) unit) * unit);
    }

    /**
     * {@inheritDoc}
     * <p>
     * For a date, this is {@code "mm/d/y"}.
     */
    @Override
    public void simpleValue(StringBuffer toAppendTo, Object value) {
        CellDateFormatter cellDateFormatter = SIMPLE_DATE_FORMATTER;
        if (cellDateFormatter == null) {
            synchronized (CellDateFormatter.class) {
                cellDateFormatter = SIMPLE_DATE_FORMATTER;
                if (cellDateFormatter == null) {
                    SIMPLE_DATE_FORMATTER = cellDateFormatter = new CellDateFormatter("mm/d/y");
                }
            }
        }
        cellDateFormatter.formatValue(toAppendTo, value);
    }
}
