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

package org.apache.poi.ss.util;

import org.apache.poi.util.Internal;
import java.text.DateFormat;
import java.text.DateFormatSymbols;
import java.text.SimpleDateFormat;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.util.LocaleUtil;

/**
 * Parser for java dates. The user locale ({@link LocaleUtil#getUserLocale()}) decides on the names of the months and on
 * whether the day or the month comes first in dates like 1/2/2020.
 */
public class DateParser {
    protected DateParser() {
        // enforcing singleton
    }


    /** where the day is the first: 31/12/2020, 31-12-20, 31/12, 31-Dec-2020 and, if the locale has dots, 31.12.2020 */
    private static final Pattern DAY_FIRST = Pattern.compile(
            "^(\\d{1,2})([-/.])(\\d{1,2}|\\p{L}{3,}\\.?)(?:\\2(\\d{4}|\\d{2}))?( .*)?$");

    /** the short pattern for the dates of a locale */
    private static final Map<Locale, String> DATE_PATTERNS = new ConcurrentHashMap<>();

    private enum Format {
        YMD_DASHES("^(\\d{4})-(\\w+)-(\\d{1,2})( .*)?$", "ymd"),
        DMY_DASHES("^(\\d{1,2})-(\\w+)-(\\d{4})( .*)?$", "dmy"),
        MD_DASHES("^(\\w+)-(\\d{1,2})( .*)?$", "md"),
        MDY_SLASHES("^(\\w+)/(\\d{1,2})/(\\d{4})( .*)?$", "mdy"),
        YMD_SLASHES("^(\\d{4})/(\\w+)/(\\d{1,2})( .*)?$", "ymd"),
        MD_SLASHES("^(\\w+)/(\\d{1,2})( .*)?$", "md"),
        // two digits for the year
        DMY_DASHES_SHORT("^(\\d{1,2})-(\\p{L}{3,})-(\\d{2})( .*)?$", "dmy"),
        MDY_SLASHES_SHORT("^(\\w+)/(\\d{1,2})/(\\d{2})( .*)?$", "mdy"),
        DM_DASHES("^(\\d{1,2})-(\\p{L}{3,})( .*)?$", "dm"),
        DMY_SPACES("^(\\d{1,2})\\.? (\\p{L}{3,}\\.?),? (\\d{4})( .*)?$", "dmy"),
        MDY_SPACES("^(\\p{L}{3,}) (\\d{1,2}), ?(\\d{4})( .*)?$", "mdy"),
        // the first day of a month
        MY("^(\\p{L}{3,})[- ](\\d{4})()( .*)?$", "myd");

        private Pattern pattern;
        private boolean hasYear;
        private int yearIndex;
        private int monthIndex;
        private int dayIndex;

        Format(String patternString, String groupOrder) {
            this.pattern = Pattern.compile(patternString);
            this.hasYear = groupOrder.contains("y");
            if (hasYear) {
                yearIndex = groupOrder.indexOf("y");
            }
            monthIndex = groupOrder.indexOf("m");
            dayIndex = groupOrder.indexOf("d");
        }

        /** the group for what comes after the date */
        private int restIndex() {
            return hasYear ? 3 : 2;
        }

    }

    private static int parseMonth(String monthPart) {
        try {
            return Integer.parseInt(monthPart);
        } catch (NumberFormatException ignored) {
        }

        if (monthPart.endsWith(".")) {
            // an abbreviation
            monthPart = monthPart.substring(0, monthPart.length() - 1);
        }
        String[] months = DateFormatSymbols.getInstance(LocaleUtil.getUserLocale()).getMonths();
        for (int month = 0; month < months.length; ++month) {
            if (months[month].toLowerCase(LocaleUtil.getUserLocale()).startsWith(monthPart.toLowerCase(LocaleUtil.getUserLocale()))) {
                return month + 1;
            }
        }
        return -1;
    }

    /**
     * Parses a date from a string.
     *
     * @param strVal a string with a date pattern.
     * @return a date parsed from argument.
     * @throws EvaluationException exception upon parsing.
     */
    public static LocalDate parseLocalDate(String strVal) throws EvaluationException {
        LocalDate date = parse(strVal, false);
        if (date == null) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }
        return date;
    }

    /**
     * Parses a date with nothing after it. The name of a month must have at least three letters.
     *
     * @return <code>null</code> if the text is not a date
     * @since 6.1.0
     */
    @Internal
    public static LocalDate parseOnlyDate(String text) {
        return parse(text, true);
    }

    /**
     * @return if the day comes before the month in the dates of the user locale, like in 31/12/2020
     * @since 6.1.0
     */
    @Internal
    public static boolean isDayFirst() {
        return getDatePattern().startsWith("d");
    }

    private static String getDatePattern() {
        return DATE_PATTERNS.computeIfAbsent(LocaleUtil.getUserLocale(), locale -> {
            // not DateTimeFormatterBuilder.getLocalizedDateTimePattern, which gives the pattern of the root locale
            // for every locale on Java 23+ when java.locale.providers starts with JRE (as in our build)
            DateFormat format = DateFormat.getDateInstance(DateFormat.SHORT, locale);
            return format instanceof SimpleDateFormat ? ((SimpleDateFormat) format).toPattern() : "";
        });
    }

    private static LocalDate parse(String strVal, boolean strict) {
        Matcher dayFirst = DAY_FIRST.matcher(strVal);
        if (dayFirst.matches() && isDayFirst()) {
            return parseDayFirst(dayFirst, strict);
        }
        for (Format format : Format.values()) {
            Matcher matcher = format.pattern.matcher(strVal);
            if (matcher.find()) {
                MatchResult matchResult = matcher.toMatchResult();
                List<String> groups = new ArrayList<>();
                for (int i = 1; i <= matchResult.groupCount(); ++i) {
                    groups.add(matchResult.group(i));
                }
                if (strict && groups.get(format.restIndex()) != null) {
                    return null;
                }
                String monthPart = groups.get(format.monthIndex);
                if (strict && monthPart.length() < 3 && !Character.isDigit(monthPart.charAt(0))) {
                    return null;
                }
                String dayPart = groups.get(format.dayIndex);
                int year = format.hasYear
                    ? parseYear(groups.get(format.yearIndex))
                    : currentYear();
                int month = parseMonth(monthPart);
                int day = dayPart.isEmpty() ? 1 : Integer.parseInt(dayPart);
                try {
                    return LocalDate.of(year, month, day);
                } catch (DateTimeException e) {
                    // there is no such day
                    return null;
                }

            }
        }

        return null;
    }

    private static LocalDate parseDayFirst(Matcher matcher, boolean strict) {
        String yearPart = matcher.group(4);
        // 1.2 may be a number
        if (".".equals(matcher.group(2)) && (yearPart == null || !getDatePattern().matches("d+\\..*"))
                || strict && matcher.group(5) != null) {
            return null;
        }
        try {
            return LocalDate.of(yearPart == null ? currentYear() : parseYear(yearPart),
                    parseMonth(matcher.group(3)), Integer.parseInt(matcher.group(1)));
        } catch (DateTimeException e) {
            // there is no such day
            return null;
        }
    }

    private static int currentYear() {
        return LocalDate.now(LocaleUtil.getUserTimeZone().toZoneId()).getYear();
    }

    /** like Excel, takes two digits for a year from 1930 to 2029 */
    private static int parseYear(String yearPart) {
        int year = Integer.parseInt(yearPart);
        return yearPart.length() > 2 ? year : year < 30 ? 2000 + year : 1900 + year;
    }

    public static Calendar parseDate(String strVal) throws EvaluationException {
        LocalDate date = parseLocalDate(strVal);
        return makeDate(date.getYear(), date.getMonthValue(), date.getDayOfMonth());
    }

    /**
     * @param month 1-based
     */
    private static Calendar makeDate(int year, int month, int day) throws EvaluationException {
        if (month < 1 || month > 12) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }
        Calendar cal = LocaleUtil.getLocaleCalendar(year, month - 1, 1, 0, 0, 0);
        if (day < 1 || day > cal.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }
        cal.set(Calendar.DAY_OF_MONTH, day);
        return cal;
    }

}
