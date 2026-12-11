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
import static org.apache.poi.ss.formula.atp.FinancialArgs.function;

import java.time.LocalDate;
import java.util.function.DoubleUnaryOperator;

import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.functions.FreeRefFunction;

/**
 * Excel's functions for bonds, discounted securities and Treasury bills.<p>
 *
 * Fractions of a year are those of YEARFRAC for the same basis.
 */
final class SecurityFunctions {

    /** ACCRINT(issue, first_interest, settlement, rate, par, frequency, [basis], [calc_method]) */
    static final FreeRefFunction ACCRINT = function(6, 8, SecurityFunctions::accrint);
    /** ACCRINTM(issue, settlement, rate, par, [basis]) */
    static final FreeRefFunction ACCRINTM = function(4, 5, SecurityFunctions::accrintm);

    /** COUPDAYBS(settlement, maturity, frequency, [basis]) */
    static final FreeRefFunction COUPDAYBS = function(3, 4, a -> coupons(a, 2).daysBeforeSettlement());
    /** COUPDAYS(settlement, maturity, frequency, [basis]) */
    static final FreeRefFunction COUPDAYS = function(3, 4, a -> coupons(a, 2).days());
    /** COUPDAYSNC(settlement, maturity, frequency, [basis]) */
    static final FreeRefFunction COUPDAYSNC = function(3, 4, a -> coupons(a, 2).daysAfterSettlement());
    /** COUPNCD(settlement, maturity, frequency, [basis]) */
    static final FreeRefFunction COUPNCD = function(3, 4, a -> coupons(a, 2).next());
    /** COUPNUM(settlement, maturity, frequency, [basis]) */
    static final FreeRefFunction COUPNUM = function(3, 4, a -> coupons(a, 2).count());
    /** COUPPCD(settlement, maturity, frequency, [basis]) */
    static final FreeRefFunction COUPPCD = function(3, 4, a -> coupons(a, 2).previous());

    /** PRICE(settlement, maturity, rate, yld, redemption, frequency, [basis]) */
    static final FreeRefFunction PRICE = function(6, 7, SecurityFunctions::price);
    /** YIELD(settlement, maturity, rate, pr, redemption, frequency, [basis]) */
    static final FreeRefFunction YIELD = function(6, 7, SecurityFunctions::yield);
    /** ODDFPRICE(settlement, maturity, issue, first_coupon, rate, yld, redemption, frequency, [basis]) */
    static final FreeRefFunction ODDFPRICE =
            function(8, 9, a -> new OddFirstBond(a).price(notNegative(a, 5)));
    /** ODDFYIELD(settlement, maturity, issue, first_coupon, rate, pr, redemption, frequency, [basis]) */
    static final FreeRefFunction ODDFYIELD = function(8, 9, SecurityFunctions::oddFirstYield);
    /** ODDLPRICE(settlement, maturity, last_interest, rate, yld, redemption, frequency, [basis]) */
    static final FreeRefFunction ODDLPRICE = function(7, 8, a -> new OddLastBond(a).price(notNegative(a, 4)));
    /** ODDLYIELD(settlement, maturity, last_interest, rate, pr, redemption, frequency, [basis]) */
    static final FreeRefFunction ODDLYIELD = function(7, 8, a -> new OddLastBond(a).yield(positive(a, 4)));

    /** DURATION(settlement, maturity, coupon, yld, frequency, [basis]) */
    static final FreeRefFunction DURATION = function(5, 6, SecurityFunctions::duration);
    /** MDURATION(settlement, maturity, coupon, yld, frequency, [basis]) */
    static final FreeRefFunction MDURATION =
            function(5, 6, a -> duration(a) / (1 + a.number(3) / a.frequency(4)));

    /** DISC(settlement, maturity, pr, redemption, [basis]) */
    static final FreeRefFunction DISC = function(4, 5, a -> {
        double years = yearsToMaturity(a, 4);
        double price = positive(a, 2);
        double redemption = positive(a, 3);
        return (redemption - price) / redemption / years;
    });
    /** INTRATE(settlement, maturity, investment, redemption, [basis]) */
    static final FreeRefFunction INTRATE = function(4, 5, SecurityFunctions::simpleYield);
    /** YIELDDISC(settlement, maturity, pr, redemption, [basis]) */
    static final FreeRefFunction YIELDDISC = function(4, 5, SecurityFunctions::simpleYield);
    /** PRICEDISC(settlement, maturity, discount, redemption, [basis]) */
    static final FreeRefFunction PRICEDISC = function(4, 5, a -> {
        double years = yearsToMaturity(a, 4);
        return positive(a, 3) * (1 - positive(a, 2) * years);
    });
    /** RECEIVED(settlement, maturity, investment, discount, [basis]) */
    static final FreeRefFunction RECEIVED = function(4, 5, a -> {
        double years = yearsToMaturity(a, 4);
        double factor = 1 - positive(a, 3) * years;
        check(factor > 0);
        return positive(a, 2) / factor;
    });

    /** PRICEMAT(settlement, maturity, issue, rate, yld, [basis]) */
    static final FreeRefFunction PRICEMAT = function(5, 6, a -> {
        InterestAtMaturity m = new InterestAtMaturity(a);
        double yield = notNegative(a, 4);
        return 100 * ((1 + m.total) / (1 + m.yearsToMaturity * yield) - m.accrued);
    });
    /** YIELDMAT(settlement, maturity, issue, rate, pr, [basis]) */
    static final FreeRefFunction YIELDMAT = function(5, 6, a -> {
        InterestAtMaturity m = new InterestAtMaturity(a);
        double price = positive(a, 4) / 100;
        return ((1 + m.total) / (price + m.accrued) - 1) / m.yearsToMaturity;
    });

    /** TBILLEQ(settlement, maturity, discount) */
    static final FreeRefFunction TBILLEQ = function(3, 3, SecurityFunctions::tbillEq);
    /** TBILLPRICE(settlement, maturity, discount) */
    static final FreeRefFunction TBILLPRICE = function(3, 3, a -> {
        int days = tbillDays(a);
        return 100 * (1 - positive(a, 2) * days / 360);
    });
    /** TBILLYIELD(settlement, maturity, pr) */
    static final FreeRefFunction TBILLYIELD = function(3, 3, a -> {
        int days = tbillDays(a);
        double price = positive(a, 2);
        return (100 - price) / price * 360 / days;
    });

    private SecurityFunctions() {
        // no instances of this class
    }

    private static double positive(FinancialArgs args, int index) throws EvaluationException {
        double value = args.number(index);
        check(value > 0);
        return value;
    }

    private static double notNegative(FinancialArgs args, int index) throws EvaluationException {
        double value = args.number(index);
        check(value >= 0);
        return value;
    }

    /** @param frequencyIndex the index of the frequency argument, which the basis follows */
    private static CouponSchedule coupons(FinancialArgs args, int frequencyIndex) throws EvaluationException {
        return new CouponSchedule(args.date(0), args.date(1),
                args.frequency(frequencyIndex), args.basis(frequencyIndex + 1));
    }

    private static double accrint(FinancialArgs args) throws EvaluationException {
        int issue = args.date(0);
        int firstInterest = args.date(1);
        int settlement = args.date(2);
        double rate = positive(args, 3);
        double par = args.number(4, 1000);
        check(par > 0);
        int frequency = args.frequency(5);
        int basis = args.basis(6);
        boolean fromIssue = args.number(7, 1) != 0;
        check(issue < settlement);

        int start = !fromIssue && settlement > firstInterest ? firstInterest : issue;

        // the sum, over the (quasi-)coupon periods that first_interest is an end of, of the part of each
        // of them that is between start and settlement
        LocalDate anchor = CouponSchedule.toDate(firstInterest);
        LocalDate settlementDate = CouponSchedule.toDate(settlement);
        int months = 12 / frequency;
        int n = 0;
        while (CouponSchedule.addMonths(anchor, n * months).isBefore(settlementDate)) {
            n++;
        }
        while (!CouponSchedule.addMonths(anchor, (n - 1) * months).isBefore(settlementDate)) {
            n--;
        }
        LocalDate startDate = CouponSchedule.toDate(start);
        double periods = 0;
        int end = settlement;
        while (end > start) {
            LocalDate periodStart = CouponSchedule.addMonths(anchor, (n - 1) * months);
            int periodEnd = CouponSchedule.toSerial(CouponSchedule.addMonths(anchor, n * months));
            boolean isFirst = !periodStart.isAfter(startDate);
            int from = isFirst ? start : CouponSchedule.toSerial(periodStart);
            double length = basis == 1
                    // the period may start before 1900
                    ? periodEnd - from + (isFirst ? startDate.toEpochDay() - periodStart.toEpochDay() : 0)
                    : CouponSchedule.periodDays(from, periodEnd, frequency, basis);
            periods += CouponSchedule.dayCount(from, end, basis) / length;
            end = from;
            n--;
        }
        return par * rate / frequency * periods;
    }

    private static double accrintm(FinancialArgs args) throws EvaluationException {
        int issue = args.date(0);
        int settlement = args.date(1);
        double rate = positive(args, 2);
        double par = args.number(3, 1000);
        check(par > 0);
        int basis = args.basis(4);
        check(issue < settlement);
        return par * rate * YearFracCalculator.calculate(issue, settlement, basis);
    }

    /** The cash flows of a security that pays periodic interest, per 100 of face value. */
    private static final class Bond {
        private final int frequency;
        private final int count;
        private final double coupon;
        private final double redemption;
        /** the part of the coupon period that is before settlement */
        private final double elapsed;

        Bond(CouponSchedule coupons, double rate, double redemption, int frequency) throws EvaluationException {
            this.frequency = frequency;
            this.count = coupons.count();
            this.coupon = 100 * rate / frequency;
            this.redemption = redemption;
            this.elapsed = coupons.daysBeforeSettlement() / coupons.days();
        }

        double price(double yield) {
            double remaining = 1 - elapsed;
            double accrued = coupon * elapsed;
            if (count == 1) {
                return (redemption + coupon) / (1 + yield / frequency * remaining) - accrued;
            }
            double v = 1 / (1 + yield / frequency);
            double discount = Math.pow(v, remaining);
            double sum = 0;
            for (int i = 0; i < count; i++) {
                sum += coupon * discount;
                if (i < count - 1) {
                    discount *= v;
                }
            }
            return sum + redemption * discount - accrued;
        }

        double yield(double price) throws EvaluationException {
            if (count == 1) {
                double paid = price + coupon * elapsed;
                return (redemption + coupon - paid) / paid * frequency / (1 - elapsed);
            }
            return solveYield(this::price, price, frequency);
        }

        /** the Macaulay duration in years */
        double duration(double yield) {
            double v = 1 / (1 + yield / frequency);
            double time = 1 - elapsed;
            double discount = Math.pow(v, time);
            double value = 0;
            double weighted = 0;
            for (int i = 1; i <= count; i++) {
                double flow = (i == count ? coupon + redemption : coupon) * discount;
                value += flow;
                weighted += flow * time;
                time++;
                discount *= v;
            }
            return weighted / value / frequency;
        }
    }

    /** finds the yield that makes a price, which falls as the yield rises */
    private static double solveYield(DoubleUnaryOperator priceFunction, double price, int frequency)
            throws EvaluationException {
        double low = -frequency * (1 - 1e-6);
        double high = 1;
        while (priceFunction.applyAsDouble(high) > price) {
            low = high;
            high *= 2;
            check(high < 1e12);
        }
        check(priceFunction.applyAsDouble(low) >= price);
        while (true) {
            double middle = low + (high - low) / 2;
            if (middle <= low || middle >= high) {
                return middle;
            }
            if (priceFunction.applyAsDouble(middle) > price) {
                low = middle;
            } else {
                high = middle;
            }
        }
    }

    /** A security whose first coupon period is shorter or longer than the others. Times are in coupon periods. */
    private static final class OddFirstBond {
        private final int frequency;
        private final double coupon;
        private final double redemption;
        /** from issue to the first coupon */
        private final double firstPeriod;
        /** from issue to settlement */
        private final double accrued;
        /** from settlement to the first coupon */
        private final double toFirstCoupon;
        /** the number of coupons after the first */
        private final int count;

        OddFirstBond(FinancialArgs args) throws EvaluationException {
            int settlement = args.date(0);
            int maturity = args.date(1);
            int issue = args.date(2);
            int firstCoupon = args.date(3);
            double rate = notNegative(args, 4);
            redemption = positive(args, 6);
            frequency = args.frequency(7);
            int basis = args.basis(8);
            check(issue < settlement && settlement < firstCoupon && firstCoupon < maturity);
            coupon = 100 * rate / frequency;

            // the quasi-coupon periods, from the last to the first. Like Excel, get each date from the one after it,
            // without keeping to the last day of the month: before June 30 is March 30.
            double total = 0;
            double before = 0;
            int months = 12 / frequency;
            LocalDate anchor = CouponSchedule.toDate(firstCoupon);
            int end = firstCoupon;
            while (end > issue) {
                int start = CouponSchedule.toSerial(CouponSchedule.toDate(end).minusMonths(months));
                double length = CouponSchedule.periodDays(start, end, frequency, basis);
                int from = Math.max(start, issue);
                // a whole period is 1 even if it has not the normal length
                total += start >= issue ? 1 : CouponSchedule.dayCount(from, end, basis) / length;
                if (settlement > from) {
                    before += CouponSchedule.dayCount(from, Math.min(settlement, end), basis) / length;
                }
                end = start;
            }
            firstPeriod = total;
            accrued = before;

            CouponSchedule coupons = new CouponSchedule(settlement, firstCoupon, frequency, basis);
            double untilNext = basis == 2 || basis == 3 ? coupons.next() - settlement
                    : coupons.days() - coupons.daysBeforeSettlement();
            int wholePeriods = coupons.count() - 1;
            if (firstPeriod > 1) {
                // as Excel does it, although there is none if settlement is in the last part of a long first period
                wholePeriods = Math.max(1, wholePeriods);
            }
            toFirstCoupon = wholePeriods + untilNext / coupons.days();

            LocalDate maturityDate = CouponSchedule.toDate(maturity);
            int n = 0;
            while (!CouponSchedule.addMonths(maturityDate, -(n + 1) * months).isBefore(anchor)) {
                n++;
            }
            count = n;
        }

        double price(double yield) {
            double v = 1 / (1 + yield / frequency);
            double discount = Math.pow(v, toFirstCoupon);
            double sum = coupon * firstPeriod * discount;
            for (int i = 0; i < count; i++) {
                discount *= v;
                sum += coupon * discount;
            }
            return sum + redemption * discount - coupon * accrued;
        }
    }

    private static double oddFirstYield(FinancialArgs args) throws EvaluationException {
        OddFirstBond bond = new OddFirstBond(args);
        return solveYield(bond::price, positive(args, 5), bond.frequency);
    }

    /** A security whose last coupon period is shorter or longer than the others, after the coupon before it. */
    private static final class OddLastBond {
        private final int frequency;
        private final double redemption;
        /** the interest from the last coupon to maturity, and to settlement */
        private final double interest;
        private final double accrued;
        /** the coupon periods from settlement to maturity */
        private final double periods;

        OddLastBond(FinancialArgs args) throws EvaluationException {
            int settlement = args.date(0);
            int maturity = args.date(1);
            int lastInterest = args.date(2);
            double rate = notNegative(args, 3);
            redemption = positive(args, 5);
            frequency = args.frequency(6);
            int basis = args.basis(7);
            check(lastInterest < settlement && settlement < maturity);

            double total = 0;
            double before = 0;
            double after = 0;
            int months = 12 / frequency;
            LocalDate anchor = CouponSchedule.toDate(lastInterest);
            int start = lastInterest;
            for (int n = 1; start < maturity; n++) {
                int end = CouponSchedule.toSerial(CouponSchedule.addMonths(anchor, n * months));
                double length = basis == 0 || basis == 4 ? 360.0 / frequency : end - start;
                int to = Math.min(end, maturity);
                // for a basis of 0, Excel counts the 31st as the 30th here, but not from settlement to maturity
                total += CouponSchedule.dayCount(start, to, basis == 0 ? 4 : basis) / length;
                if (settlement > start) {
                    before += CouponSchedule.dayCount(start, Math.min(settlement, to), basis) / length;
                }
                if (settlement < to) {
                    after += CouponSchedule.dayCount(Math.max(settlement, start), to, basis) / length;
                }
                start = end;
            }
            double coupon = 100 * rate / frequency;
            interest = coupon * total;
            accrued = coupon * before;
            periods = after;
        }

        double price(double yield) {
            return (redemption + interest) / (1 + periods * yield / frequency) - accrued;
        }

        double yield(double price) {
            double paid = price + accrued;
            return (redemption + interest - paid) / paid * frequency / periods;
        }
    }

    private static double price(FinancialArgs args) throws EvaluationException {
        CouponSchedule coupons = coupons(args, 5);
        double rate = notNegative(args, 2);
        double yield = notNegative(args, 3);
        double redemption = positive(args, 4);
        return new Bond(coupons, rate, redemption, args.frequency(5)).price(yield);
    }

    private static double yield(FinancialArgs args) throws EvaluationException {
        CouponSchedule coupons = coupons(args, 5);
        double rate = notNegative(args, 2);
        double price = positive(args, 3);
        double redemption = positive(args, 4);
        return new Bond(coupons, rate, redemption, args.frequency(5)).yield(price);
    }

    private static double duration(FinancialArgs args) throws EvaluationException {
        CouponSchedule coupons = coupons(args, 4);
        double rate = notNegative(args, 2);
        double yield = notNegative(args, 3);
        return new Bond(coupons, rate, 100, args.frequency(4)).duration(yield);
    }

    /** the years from settlement to maturity, the first two arguments */
    private static double yearsToMaturity(FinancialArgs args, int basisIndex) throws EvaluationException {
        int settlement = args.date(0);
        int maturity = args.date(1);
        int basis = args.basis(basisIndex);
        check(settlement < maturity);
        return YearFracCalculator.calculate(settlement, maturity, basis);
    }

    private static double simpleYield(FinancialArgs args) throws EvaluationException {
        double years = yearsToMaturity(args, 4);
        double price = positive(args, 2);
        double redemption = positive(args, 3);
        return (redemption - price) / price / years;
    }

    /** The arguments that PRICEMAT and YIELDMAT share; interest is per 1 of face value. */
    private static final class InterestAtMaturity {
        /** the interest from issue to maturity */
        private final double total;
        /** the interest from issue to settlement */
        private final double accrued;
        private final double yearsToMaturity;

        InterestAtMaturity(FinancialArgs args) throws EvaluationException {
            int settlement = args.date(0);
            int maturity = args.date(1);
            int issue = args.date(2);
            double rate = notNegative(args, 3);
            int basis = args.basis(5);
            check(issue <= settlement && settlement < maturity);

            double daysToSettlement = CouponSchedule.dayCount(issue, settlement, basis);
            double daysInTotal = CouponSchedule.dayCount(issue, maturity, basis);
            double daysInYear;
            if (basis == 1) {
                // one year length for all the periods, the one of YEARFRAC from issue to settlement
                int end = issue == settlement ? maturity : settlement;
                daysInYear = (end - issue) / YearFracCalculator.calculate(issue, end, basis);
            } else {
                daysInYear = basis == 3 ? 365 : 360;
            }
            total = rate * daysInTotal / daysInYear;
            accrued = rate * daysToSettlement / daysInYear;
            yearsToMaturity = (daysInTotal - daysToSettlement) / daysInYear;
        }
    }

    /** the days from settlement to maturity, which must be within a year of it */
    private static int tbillDays(FinancialArgs args) throws EvaluationException {
        int settlement = args.date(0);
        int maturity = args.date(1);
        check(settlement < maturity);
        check(!CouponSchedule.toDate(maturity).isAfter(CouponSchedule.toDate(settlement).plusYears(1)));
        return maturity - settlement;
    }

    private static double tbillEq(FinancialArgs args) throws EvaluationException {
        int days = tbillDays(args);
        double discount = positive(args, 2);
        if (days <= 182) {
            return 365 * discount / (360 - discount * days);
        }
        // a bill with more than half a year to run is compared with a bond that pays interest after half a
        // year: price * (1 + y/2) * (1 + y * (t - 1/2)) = 1
        double price = 1 - discount * days / 360;
        check(price > 0);
        double t = days / (days == 366 ? 366.0 : 365.0);
        return 2 * (Math.sqrt(t * t - (2 * t - 1) * (1 - 1 / price)) - t) / (2 * t - 1);
    }
}
