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

package org.apache.poi.ss.formula.functions;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.util.DateParser;
import org.apache.poi.util.Internal;

/**
 * Calculations with the serial numbers of dates, in the 1900 date system. To Excel, 0 is January 0, 1900 and 60 is
 * February 29, 1900: it takes 1900 for a leap year, so that 1 is a Sunday.
 */
@Internal
public final class ExcelDates {

    private static final long EPOCH = LocalDate.of(1899, 12, 31).toEpochDay();
    private static final int FEB_29_1900 = 60;
    private static final int SECONDS_PER_DAY = 24 * 60 * 60;

    /** a time, possibly with something before it */
    private static final Pattern TIME = Pattern.compile("(?:(.*\\S)\\s+)?"
            + "(?:(\\d{1,4}):(\\d{1,2})(?::(\\d{1,2}(?:\\.\\d{1,9})?))?(?:\\s*([AaPp])[Mm])?"
            + "|(\\d{1,2})\\s*([AaPp])[Mm])");

    private ExcelDates() {
        // no instances of this class
    }

    /**
     * @param month may be any number: 0 is the December of the year before
     * @param day may be any number: 0 is the last day of the month before
     * @return the serial number of a date, which may be beyond the range of the dates of Excel
     */
    static double toSerial(long year, long month, double day) {
        long y = year + Math.floorDiv(month - 1, 12);
        int m = Math.floorMod(month - 1, 12) + 1;
        long first = LocalDate.of(Math.toIntExact(y), m, 1).toEpochDay() - EPOCH;
        if (first >= FEB_29_1900) {
            first++;
        }
        return first + day - 1;
    }

    /**
     * @return the year, the month and the day of a serial number, which must be a date of Excel
     */
    static int[] toFields(double serial) {
        long days = (long) Math.floor(serial);
        if (days == 0) {
            return new int[]{1900, 1, 0};
        }
        if (days == FEB_29_1900) {
            return new int[]{1900, 2, 29};
        }
        LocalDate date = LocalDate.ofEpochDay(EPOCH + days - (days > FEB_29_1900 ? 1 : 0));
        return new int[]{date.getYear(), date.getMonthValue(), date.getDayOfMonth()};
    }

    /**
     * @param month may be any number: 0 is the December of the year before
     */
    static int lengthOfMonth(long year, long month) {
        long y = year + Math.floorDiv(month - 1, 12);
        int m = Math.floorMod(month - 1, 12) + 1;
        return y == 1900 && m == 2 ? 29 : YearMonth.of(Math.toIntExact(y), m).lengthOfMonth();
    }

    /**
     * @return the day of the week, from 0 for Monday to 6 for Sunday
     */
    public static int dayOfWeek(double serial) {
        return (int) ((long) Math.floor(serial) + 5) % 7;
    }

    /**
     * @throws EvaluationException (#NUM!) if this is not a date of Excel
     */
    public static double checkSerial(double serial) throws EvaluationException {
        // this way round for NaN
        if (!(serial >= 0 && serial < DateUtil.MAX_EXCEL_DATE_SERIAL + 1)) {
            throw new EvaluationException(ErrorEval.NUM_ERROR);
        }
        return serial;
    }

    /**
     * @return the serial number of a date in text, which may be one as a number
     * @throws EvaluationException (#VALUE!) if the text is not a date
     */
    public static double parseDate(String text) throws EvaluationException {
        Double serial = OperandResolver.parseDouble(text);
        if (serial == null) {
            serial = OperandResolver.parseDateTime(text);
        }
        if (serial == null) {
            throw EvaluationException.invalidValue();
        }
        return serial;
    }

    /**
     * @return the serial number of a date, of a time or of a date and a time; <code>null</code> if the text is
     *      something else
     */
    public static Double parseDateTime(String text) {
        String trimmed = text.trim();
        Matcher matcher = TIME.matcher(trimmed);
        return matcher.matches() ? toDateTime(matcher, false) : parseDateOnly(trimmed);
    }

    /**
     * @return the time in text that may also have a date, which is 0 if there is only a date; <code>null</code> if the
     *      text is something else
     */
    static Double parseTime(String text) {
        String trimmed = text.trim();
        Matcher matcher = TIME.matcher(trimmed);
        if (!matcher.matches()) {
            return parseDateOnly(trimmed) == null ? null : Double.valueOf(0);
        }
        Double time = toDateTime(matcher, true);
        return time == null ? null : Double.valueOf(time % 1);
    }

    private static Double toDateTime(Matcher matcher, boolean onlyTime) {
        Double time = matcher.group(6) != null
                ? toTime(matcher.group(6), "0", null, matcher.group(7))
                : toTime(matcher.group(2), matcher.group(3), matcher.group(4), matcher.group(5));
        if (time == null || matcher.group(1) == null) {
            return time;
        }
        Double date = parseDateOnly(matcher.group(1));
        return date == null ? null : Double.valueOf(onlyTime ? time : date + time);
    }

    /**
     * @return if the text looks like a time without a date
     */
    static boolean isTime(String text) {
        Matcher matcher = TIME.matcher(text.trim());
        return matcher.matches() && matcher.group(1) == null;
    }

    private static Double parseDateOnly(String text) {
        LocalDate date = DateParser.parseOnlyDate(text);
        return date == null || date.getYear() < 1900 || date.getYear() > 9999 ? null
                : Double.valueOf(toSerial(date.getYear(), date.getMonthValue(), date.getDayOfMonth()));
    }

    private static Double toTime(String hourText, String minuteText, String secondText, String half) {
        int hours = Integer.parseInt(hourText);
        int minutes = Integer.parseInt(minuteText);
        double seconds = secondText == null ? 0 : Double.parseDouble(secondText);
        if (minutes >= 60 || seconds >= 60 || half != null && hours > 12) {
            return null;
        }
        if (half != null) {
            hours = hours % 12 + ("p".equalsIgnoreCase(half) ? 12 : 0);
        }
        return (hours * 3600 + minutes * 60 + seconds) / SECONDS_PER_DAY;
    }
}
