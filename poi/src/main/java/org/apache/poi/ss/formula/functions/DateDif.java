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

import java.util.Locale;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * DATEDIF(start_date, end_date, unit): the time between two dates, in a unit that may be
 * <ul>
 * <li>"Y", "M" or "D": whole years, whole months or days</li>
 * <li>"YM": the whole months after the last whole year</li>
 * <li>"MD": the days after the last whole month. If the day of the month of the end is before that of the start, this
 * counts with the length of the month before the end, so it may be negative, as in Excel.</li>
 * <li>"YD": the days between them as if the end were less than a year after the start</li>
 * </ul>
 */
public final class DateDif extends Fixed3ArgFunction {

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1, ValueEval arg2) {
        try {
            double start = date(arg0, srcRowIndex, srcColumnIndex);
            double end = date(arg1, srcRowIndex, srcColumnIndex);
            String unit = TextFunction.evaluateStringArg(arg2, srcRowIndex, srcColumnIndex);
            if (start > end) {
                return ErrorEval.NUM_ERROR;
            }
            int[] from = ExcelDates.toFields(start);
            int[] to = ExcelDates.toFields(end);
            int days = to[2] - from[2];
            int months = (to[0] - from[0]) * 12 + to[1] - from[1] - (days < 0 ? 1 : 0);
            switch (unit.toUpperCase(Locale.ROOT)) {
                case "Y":
                    return new NumberEval(months / 12);
                case "M":
                    return new NumberEval(months);
                case "D":
                    return new NumberEval(end - start);
                case "YM":
                    return new NumberEval(months % 12);
                case "MD":
                    return new NumberEval(days < 0 ? days + ExcelDates.lengthOfMonth(to[0], to[1] - 1) : days);
                case "YD":
                    double sameYear = ExcelDates.toSerial(from[0], to[1], to[2]);
                    return new NumberEval(
                            (sameYear < start ? ExcelDates.toSerial(from[0] + 1, to[1], to[2]) : sameYear) - start);
                default:
                    return ErrorEval.NUM_ERROR;
            }
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static double date(ValueEval arg, int srcRowIndex, int srcColumnIndex) throws EvaluationException {
        return Math.floor(ExcelDates.checkSerial(
                NumericFunction.singleOperandEvaluate(arg, srcRowIndex, srcColumnIndex)));
    }
}
