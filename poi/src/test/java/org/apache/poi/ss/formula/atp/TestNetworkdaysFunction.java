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

import static org.apache.poi.ss.formula.eval.ErrorEval.VALUE_INVALID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.AreaEvalBase;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.junit.jupiter.api.Test;

class TestNetworkdaysFunction {

    private static final String STARTING_DATE = "2008/10/01";
    private static final String END_DATE = "2009/03/01";
    private static final String FIRST_HOLIDAY = "2008/11/26";
    private static final String SECOND_HOLIDAY = "2008/12/04";
    private static final String THIRD_HOLIDAY = "2009/01/21";

    private static final OperationEvaluationContext EC = new OperationEvaluationContext(null, null, 1, 1, 1, null);

    @Test
    void testFailWhenNoArguments() {
        assertEquals(VALUE_INVALID, NetworkdaysFunction.instance.evaluate(new ValueEval[0], null));
    }

    @Test
    void testFailWhenLessThan2Arguments() {
        assertEquals(VALUE_INVALID, NetworkdaysFunction.instance.evaluate(new ValueEval[1], null));
    }

    @Test
    void testFailWhenMoreThan3Arguments() {
        assertEquals(VALUE_INVALID, NetworkdaysFunction.instance.evaluate(new ValueEval[4], null));
    }

    @Test
    void testFailWhenArgumentsAreNotDates() {
        assertEquals(VALUE_INVALID, NetworkdaysFunction.instance.evaluate(new ValueEval[]{ new StringEval("Potato"),
                new StringEval("Cucumber") }, EC));
    }

    @Test
    void testReturnNegativeNetworkdaysWhenStartDateAfterEndDate() {
        // Excel: NETWORKDAYS(end, start) = -NETWORKDAYS(start, end)
        assertEquals(-108, (int) ((NumericValueEval) NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval(END_DATE), new StringEval(STARTING_DATE) }, EC)).getNumberValue());
        assertEquals(-23, (int) ((NumericValueEval) NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval("2024/01/31"), new StringEval("2024/01/01") }, EC)).getNumberValue());
    }

    @Test
    void testReturnNegativeNetworkdaysWithHolidaysWhenStartDateAfterEndDate() {
        assertEquals(-105, (int) ((NumericValueEval) NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval(END_DATE), new StringEval(STARTING_DATE),
                new MockAreaEval(FIRST_HOLIDAY, SECOND_HOLIDAY, THIRD_HOLIDAY)}, EC)).getNumberValue());
    }

    @Test
    void testReturnNetworkdays() {
        assertEquals(108, (int) ((NumericValueEval) NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval(STARTING_DATE), new StringEval(END_DATE) }, EC)).getNumberValue());
    }

    @Test
    void testReturnNetworkdaysWithAHoliday() {
        assertEquals(107, (int) ((NumericValueEval) NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval(STARTING_DATE), new StringEval(END_DATE), new StringEval(FIRST_HOLIDAY) },
                EC)).getNumberValue());
    }

    @Test
    void testReturnNetworkdaysWithManyHolidays() {
        assertEquals(105, (int) ((NumericValueEval) NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval(STARTING_DATE), new StringEval(END_DATE),
                new MockAreaEval(FIRST_HOLIDAY, SECOND_HOLIDAY, THIRD_HOLIDAY)}, EC)).getNumberValue());
    }

    @Test
    void testReturnNetworkdaysWithARepeatedHoliday() {
        // 2024-01-15 is one working day, even when it is listed twice
        ValueEval result = NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval("2024/01/01"), new StringEval("2024/01/31"),
                new MockAreaEval("2024/01/15", "2024/01/15")}, EC);
        assertInstanceOf(NumberEval.class, result);
        assertEquals(22, ((NumberEval) result).getNumberValue(), 0);

        result = NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new StringEval(STARTING_DATE), new StringEval(END_DATE),
                new MockAreaEval(FIRST_HOLIDAY, SECOND_HOLIDAY, FIRST_HOLIDAY, THIRD_HOLIDAY, SECOND_HOLIDAY)}, EC);
        assertInstanceOf(NumberEval.class, result);
        assertEquals(105, ((NumberEval) result).getNumberValue(), 0);
    }

    @Test
    void testTimesOnTheSameDay() {
        // 2024-01-02 is a Tuesday, 45293 as a serial; the time of day doesn't set the sign
        ValueEval result = NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new NumberEval(45293.75), new NumberEval(45293.25) }, EC);
        assertEquals(1, assertInstanceOf(NumberEval.class, result).getNumberValue(), 0);

        result = NetworkdaysFunction.INTL.evaluate(new ValueEval[]{
                new NumberEval(45293.75), new NumberEval(45293.25) }, EC);
        assertEquals(1, assertInstanceOf(NumberEval.class, result).getNumberValue(), 0);

        // 2024-01-31 to 2024-01-01 is still negative with a time on either date
        result = NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new NumberEval(45322), new NumberEval(45292.5) }, EC);
        assertEquals(-23, assertInstanceOf(NumberEval.class, result).getNumberValue(), 0);
        result = NetworkdaysFunction.instance.evaluate(new ValueEval[]{
                new NumberEval(45322.5), new NumberEval(45292) }, EC);
        assertEquals(-23, assertInstanceOf(NumberEval.class, result).getNumberValue(), 0);
    }

    private static class MockAreaEval extends AreaEvalBase {

        private List<ValueEval> holidays;

        public MockAreaEval(String... holidays) {
            this(0, 0, 0, holidays.length - 1);
            this.holidays = new ArrayList<>();
            for (String holiday : holidays) {
                this.holidays.add(new StringEval(holiday));
            }
        }

        protected MockAreaEval(int firstRow, int firstColumn, int lastRow, int lastColumn) {
            super(firstRow, firstColumn, lastRow, lastColumn);
        }

        @Override
        public ValueEval getRelativeValue(int sheetIndex, int relativeRowIndex, int relativeColumnIndex) {
            return this.holidays.get(relativeColumnIndex);
        }
        @Override
        public ValueEval getRelativeValue(int relativeRowIndex, int relativeColumnIndex) {
            return getRelativeValue(-1, relativeRowIndex, relativeColumnIndex);
        }

        @Override
        public AreaEval offset(int relFirstRowIx, int relLastRowIx, int relFirstColIx, int relLastColIx) {
            return null;
        }

        @Override
        public TwoDEval getColumn(int columnIndex) {
            return null;
        }

        @Override
        public TwoDEval getRow(int rowIndex) {
            return null;
        }

    }
}
