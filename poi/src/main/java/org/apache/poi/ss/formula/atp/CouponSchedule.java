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

import static org.apache.poi.ss.formula.atp.FinancialArgs.check;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.usermodel.DateUtil;

/**
 * The coupon period that a settlement date is in. Coupons are paid on the maturity date and every
 * 12 / frequency months before it; if the maturity date is the last day of a month, all of them are.
 */
final class CouponSchedule {
    private final int settlement;
    private final int frequency;
    private final int basis;
    private final int previous;
    private final int next;
    private final int count;

    /**
     * @throws EvaluationException (#NUM!) if settlement is not before maturity, or if the period starts before 1900
     */
    CouponSchedule(int settlement, int maturity, int frequency, int basis) throws EvaluationException {
        check(settlement < maturity);
        this.settlement = settlement;
        this.frequency = frequency;
        this.basis = basis;

        LocalDate settlementDate = toDate(settlement);
        LocalDate maturityDate = toDate(maturity);
        int months = 12 / frequency;
        int n = (int) (ChronoUnit.MONTHS.between(settlementDate, maturityDate) / months);
        while (addMonths(maturityDate, -n * months).isAfter(settlementDate)) {
            n++;
        }
        while (n > 1 && !addMonths(maturityDate, -(n - 1) * months).isAfter(settlementDate)) {
            n--;
        }
        count = n;
        previous = toSerial(addMonths(maturityDate, -n * months));
        next = toSerial(addMonths(maturityDate, -(n - 1) * months));
    }

    /** the coupon date on or before settlement */
    int previous() {
        return previous;
    }

    /** the coupon date after settlement */
    int next() {
        return next;
    }

    /** the number of coupons paid after settlement, up to maturity */
    int count() {
        return count;
    }

    /** the length of the coupon period in days */
    double days() {
        return periodDays(previous, next, frequency, basis);
    }

    /** the days from the start of the coupon period to settlement */
    int daysBeforeSettlement() throws EvaluationException {
        return dayCount(previous, settlement, basis);
    }

    /** the days from settlement to the next coupon */
    int daysAfterSettlement() throws EvaluationException {
        if (basis == 0) {
            return 360 / frequency - daysBeforeSettlement();
        }
        return dayCount(settlement, next, basis);
    }

    /** the length in days of a coupon period */
    static double periodDays(int start, int end, int frequency, int basis) {
        return switch (basis) {
            case 1 -> end - start;
            case 3 -> 365.0 / frequency;
            default -> 360.0 / frequency;
        };
    }

    /** the number of days from start to end, which must not be before start */
    static int dayCount(int start, int end, int basis) throws EvaluationException {
        if (basis == 0 || basis == 4) {
            return (int) Math.round(YearFracCalculator.calculate(start, end, basis) * 360);
        }
        return end - start;
    }

    /** adds months, keeping to the last day of the month if date is the last day of one */
    static LocalDate addMonths(LocalDate date, int months) {
        LocalDate result = date.plusMonths(months);
        boolean endOfMonth = date.getDayOfMonth() == date.lengthOfMonth();
        return endOfMonth ? result.withDayOfMonth(result.lengthOfMonth()) : result;
    }

    static LocalDate toDate(int serial) throws EvaluationException {
        LocalDateTime date = DateUtil.getLocalDateTime(serial);
        check(date != null);
        return date.toLocalDate();
    }

    static int toSerial(LocalDate date) throws EvaluationException {
        double serial = DateUtil.getExcelDate(date, false);
        check(serial >= 0);
        return (int) serial;
    }
}
