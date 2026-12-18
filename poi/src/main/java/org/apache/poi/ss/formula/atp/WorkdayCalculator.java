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

package org.apache.poi.ss.formula.atp;

import org.apache.poi.ss.formula.functions.ExcelDates;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.MathUtil;

/**
 * A calculator for workdays, considering dates as excel representations.
 */
public class WorkdayCalculator {
    public static final WorkdayCalculator instance = new WorkdayCalculator();

    private static final Set<Integer> standardWeekend =
            Set.of(Calendar.SATURDAY, Calendar.SUNDAY);
    private static final Set<Integer> sunMonWeekend =
            Set.of(Calendar.SUNDAY, Calendar.MONDAY);
    private static final Set<Integer> monTuesWeekend =
            Set.of(Calendar.MONDAY, Calendar.TUESDAY);
    private static final Set<Integer> tuesWedsWeekend =
            Set.of(Calendar.TUESDAY, Calendar.WEDNESDAY);
    private static final Set<Integer> wedsThursWeekend =
            Set.of(Calendar.WEDNESDAY, Calendar.THURSDAY);
    private static final Set<Integer> thursFriWeekend =
            Set.of(Calendar.THURSDAY, Calendar.FRIDAY);
    private static final Set<Integer> friSatWeekend =
            Set.of(Calendar.FRIDAY, Calendar.SATURDAY);
    private static final Set<Integer> monWeekend =  Set.of(Calendar.MONDAY);
    private static final Set<Integer> tuesWeekend =  Set.of(Calendar.TUESDAY);
    private static final Set<Integer> wedsWeekend =  Set.of(Calendar.WEDNESDAY);
    private static final Set<Integer> thursWeekend = Set.of(Calendar.THURSDAY);
    private static final Set<Integer> friWeekend = Set.of(Calendar.FRIDAY);
    private static final Set<Integer> satWeekend = Set.of(Calendar.SATURDAY);
    private static final Set<Integer> sunWeekend = Set.of(Calendar.SUNDAY);
    private static final Map<Integer, Set<Integer>> weekendTypeMap = new HashMap<>();

    static {
        weekendTypeMap.put(1, standardWeekend);
        weekendTypeMap.put(2, sunMonWeekend);
        weekendTypeMap.put(3, monTuesWeekend);
        weekendTypeMap.put(4, tuesWedsWeekend);
        weekendTypeMap.put(5, wedsThursWeekend);
        weekendTypeMap.put(6, thursFriWeekend);
        weekendTypeMap.put(7, friSatWeekend);
        weekendTypeMap.put(11, sunWeekend);
        weekendTypeMap.put(12, monWeekend);
        weekendTypeMap.put(13, tuesWeekend);
        weekendTypeMap.put(14, wedsWeekend);
        weekendTypeMap.put(15, thursWeekend);
        weekendTypeMap.put(16, friWeekend);
        weekendTypeMap.put(17, satWeekend);
    }

    /**
     * Constructor.
     */
    private WorkdayCalculator() {
        // enforcing singleton
    }

    public Set<Integer> getValidWeekendTypes() {
        return weekendTypeMap.keySet();
    }

    /**
     * Calculate how many workdays are there between a start and an end date, as excel representations, considering a range of holidays.
     *
     * @param start start date.
     * @param end end date.
     * @param holidays an array of holidays.
     * @return number of workdays between start and end dates, including both dates.
     */
    public int calculateWorkdays(double start, double end, double[] holidays) {
        Integer[] weekendDays = new Integer[standardWeekend.size()];
        weekendDays = standardWeekend.toArray(weekendDays);
        int weekendDay1Past = weekendDays.length == 0 ? 0 : this.pastDaysOfWeek(start, end, weekendDays[0]);
        int weekendDay2Past = weekendDays.length <= 1 ? 0 : this.pastDaysOfWeek(start, end, weekendDays[1]);
        int nonWeekendHolidays = this.calculateNonWeekendHolidays(start, end, holidays);
        return MathUtil.safeDoubleToInt(
                (end - start + 1) - weekendDay1Past - weekendDay2Past - nonWeekendHolidays);
    }

    /**
     * @return for each day of the week, from Monday, if it is in the weekend
     */
    static boolean[] standardWeekend() {
        return new boolean[]{false, false, false, false, false, true, true};
    }

    /**
     * Evaluates the weekend argument of NETWORKDAYS.INTL and WORKDAY.INTL.
     *
     * @return for each day of the week, from Monday, if it is in the weekend
     */
    static boolean[] evaluateWeekendArg(ValueEval arg, int srcCellRow, int srcCellCol) throws EvaluationException {
        if (arg == MissingArgEval.instance || arg == BlankEval.instance) {
            return standardWeekend();
        }
        ValueEval ve = OperandResolver.getSingleValue(arg, srcCellRow, srcCellCol);
        boolean[] weekend = new boolean[7];
        if (ve instanceof StringEval se) {
            String days = se.getStringValue();
            if (!days.matches("[01]{7}")) {
                throw EvaluationException.invalidValue();
            }
            for (int i = 0; i < weekend.length; i++) {
                weekend[i] = days.charAt(i) == '1';
            }
            return weekend;
        }
        Set<Integer> days = weekendTypeMap.get(OperandResolver.coerceDoubleToInt(OperandResolver.coerceValueToDouble(ve)));
        if (days == null) {
            throw new EvaluationException(ErrorEval.NUM_ERROR);
        }
        for (int day : days) {
            // Sunday is 1 to Calendar
            weekend[(day + 5) % 7] = true;
        }
        return weekend;
    }

    /**
     * WORKDAY
     *
     * @throws EvaluationException (#NUM!) if the result is not a date of Excel
     */
    static double workday(double start, int workdays, boolean[] weekend, double[] holidays) throws EvaluationException {
        Set<Double> holidayDays = wholeDays(holidays);
        int direction = workdays < 0 ? -1 : 1;
        double day = Math.floor(start);
        while (workdays != 0) {
            day = ExcelDates.checkSerial(day + direction);
            if (!weekend[ExcelDates.dayOfWeek(day)] && !holidayDays.contains(day)) {
                workdays -= direction;
            }
        }
        return day;
    }

    /**
     * NETWORKDAYS
     */
    static int networkdays(double start, double end, boolean[] weekend, double[] holidays) {
        Set<Double> holidayDays = wholeDays(holidays);
        double startDay = Math.floor(start);
        double endDay = Math.floor(end);
        double last = Math.max(startDay, endDay);
        int workdays = 0;
        for (double day = Math.min(startDay, endDay); day <= last; day++) {
            if (!weekend[ExcelDates.dayOfWeek(day)] && !holidayDays.contains(day)) {
                workdays++;
            }
        }
        // Excel returns the negative number of workdays when start_date is on a later day than end_date;
        // the time of day is ignored, so two times on the same day count as that one day
        return startDay > endDay ? -workdays : workdays;
    }

    private static Set<Double> wholeDays(double[] dates) {
        Set<Double> days = new HashSet<>();
        for (double date : dates) {
            days.add(Math.floor(date));
        }
        return days;
    }

    /**
     * Calculate the workday past x workdays from a starting date, considering a range of holidays.
     * Uses Sat/Sun weekend.
     *
     * @param start start date.
     * @param workdays number of workdays to be past from starting date.
     * @param holidays an array of holidays.
     * @return date past x workdays.
     */
    public Date calculateWorkdays(double start, int workdays, double[] holidays) {
        return calculateWorkdays(start, workdays, 1, holidays);
    }

    /**
     * Calculate the workday past x workdays from a starting date, considering a range of holidays.
     *
     * @param start start date.
     * @param workdays number of workdays to be past from starting date.
     * @param weekendType weekend parameter (see https://support.microsoft.com/en-us/office/workday-intl-function-a378391c-9ba7-4678-8a39-39611a9bf81d)
     * @param holidays an array of holidays.
     * @return date past x workdays.
     */
    public Date calculateWorkdays(double start, int workdays, int weekendType, double[] holidays) {
        Set<Integer> weekendDays = weekendTypeMap.getOrDefault(weekendType, standardWeekend);
        Date startDate = DateUtil.getJavaDate(start);
        int direction = workdays < 0 ? -1 : 1;
        Calendar endDate = LocaleUtil.getLocaleCalendar();
        endDate.setTime(startDate);
        double excelEndDate = DateUtil.getExcelDate(endDate.getTime());
        while (workdays != 0) {
            endDate.add(Calendar.DAY_OF_YEAR, direction);
            excelEndDate += direction;
            if (!isWeekend(endDate, weekendDays) && !isHoliday(excelEndDate, holidays)) {
                workdays -= direction;
            }
        }
        return endDate.getTime();
    }

    /**
     * Calculates how many days of week past between a start and an end date.
     *
     * @param start start date.
     * @param end end date.
     * @param dayOfWeek a day of week as represented by {@link Calendar} constants.
     * @return how many days of week past in this interval.
     */
    protected int pastDaysOfWeek(double start, double end, int dayOfWeek) {
        int pastDaysOfWeek = 0;
        int startDay = MathUtil.safeDoubleToInt(Math.floor(Math.min(start, end)));
        int endDay = MathUtil.safeDoubleToInt(Math.floor(Math.max(end, start)));
        for (; startDay <= endDay; startDay++) {
            Calendar today = LocaleUtil.getLocaleCalendar();
            today.setTime(DateUtil.getJavaDate(startDay));
            if (today.get(Calendar.DAY_OF_WEEK) == dayOfWeek) {
                pastDaysOfWeek++;
            }
        }
        return start <= end ? pastDaysOfWeek : -pastDaysOfWeek;
    }

    /**
     * Calculates how many holidays in a list are workdays, considering an interval of dates.
     *
     * @param start start date.
     * @param end end date.
     * @param holidays an array of holidays.
     * @return number of holidays that occur in workdays, between start and end dates.
     */
    protected int calculateNonWeekendHolidays(double start, double end, double[] holidays) {
        int nonWeekendHolidays = 0;
        // dates are whole days: a time of day in start, end or a holiday is dropped
        double startDay = Math.floor(Math.min(start, end));
        double endDay = Math.floor(Math.max(end, start));
        // a day listed more than once, at the same or at another time of day, is still only one holiday
        Set<Double> counted = new HashSet<>();
        for (double holiday : holidays) {
            double holidayDay = Math.floor(holiday);
            if (isInARange(startDay, endDay, holidayDay) && counted.add(holidayDay)) {
                if (!isWeekend(holidayDay)) {
                    nonWeekendHolidays++;
                }
            }
        }
        return start <= end ? nonWeekendHolidays : -nonWeekendHolidays;
    }

    /**
     * @param aDate a given date.
     * @return <code>true</code> if date is weekend, <code>false</code> otherwise.
     */
    protected boolean isWeekend(double aDate) {
        Calendar date = LocaleUtil.getLocaleCalendar();
        date.setTime(DateUtil.getJavaDate(aDate));
        return isWeekend(date);
    }

    private boolean isWeekend(Calendar date) {
        return isWeekend(date, standardWeekend);
    }

    private boolean isWeekend(Calendar date, Set<Integer> weekendDays) {
        return weekendDays.contains(date.get(Calendar.DAY_OF_WEEK));
    }

    /**
     * @param aDate a given date.
     * @param holidays an array of holidays.
     * @return <code>true</code> if date is a holiday, <code>false</code> otherwise.
     */
    protected boolean isHoliday(double aDate, double[] holidays) {
        for (double holiday : holidays) {
            if (Math.floor(holiday) == Math.floor(aDate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param start start date.
     * @param end end date.
     * @param aDate a date to be analyzed.
     * @return <code>true</code> if aDate is between start and end dates, <code>false</code> otherwise.
     */
    protected boolean isInARange(double start, double end, double aDate) {
        return aDate >= start && aDate <= end;
    }

}
