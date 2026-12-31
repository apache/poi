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

import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.*;
import org.apache.poi.ss.formula.functions.FreeRefFunction;
import org.apache.poi.ss.formula.functions.PercentRank;

import java.math.BigDecimal;

/**
 * Implementation of 'Analysis Toolpak' the Excel function PERCENTRANK.EXC()
 *
 * <b>Syntax</b>:<br>
 * <b>PERCENTRANK.EXC</b>(<b>array</b>, <b>X</b>, <b>[significance]</b>)<p>
 *
 * <b>array</b>  The array or range of data with numeric values that defines relative standing.<br>
 * <b>X</b>  The value for which you want to know the rank.<br>
 * <b>significance</b>  Optional. A value that identifies the number of significant digits for the returned percentage value.
 * If omitted, PERCENTRANK.EXC uses three digits (0.xxx).<br>
 * <br>
 * Returns a number between 0 and 1 (exclusive) representing a percentage. PERCENTRANK.INC returns value between 0 and 1 (inclusive).
 *
 * @see PercentRank
 * @see PercentRankIncFunction
 * @since 5.1.0
 */
final class PercentRankExcFunction implements FreeRefFunction {

    public static final FreeRefFunction instance = new PercentRankExcFunction(ArgumentsEvaluator.instance);

    private ArgumentsEvaluator evaluator;

    private PercentRankExcFunction(ArgumentsEvaluator anEvaluator) {
        // enforces singleton
        this.evaluator = anEvaluator;
    }

    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        return PercentRank.evaluate(args, ec.getRowIndex(), ec.getColumnIndex(), PercentRankExcFunction::calculateRank);
    }

    private static ValueEval calculateRank(double[] numbers, double x, int significance) {
        double closestMatchBelow = -Double.MAX_VALUE;
        double closestMatchAbove = Double.MAX_VALUE;
        int lessThanCount = 0;
        for (double d : numbers) {
            if (d <= x && d > closestMatchBelow) closestMatchBelow = d;
            if (d > x && d < closestMatchAbove) closestMatchAbove = d;
            if (d < x) lessThanCount++;
        }
        double count = numbers.length + 1;
        if (closestMatchBelow == x) {
            if (numbers.length == 1) {
                // Excel gives 1 for the only number
                return new NumberEval(1);
            }
            BigDecimal result = BigDecimal.valueOf((lessThanCount + 1) / count);
            return new NumberEval(PercentRank.round(result, significance));
        }
        // x is between two neighbours in the sorted numbers, equal numbers have a position each
        int intermediateSignificance = significance < 5 ? 8 : significance + 3;
        NumberEval belowRank = new NumberEval(PercentRank.round(BigDecimal.valueOf(lessThanCount / count), intermediateSignificance));
        NumberEval aboveRank = new NumberEval(PercentRank.round(BigDecimal.valueOf((lessThanCount + 1) / count), intermediateSignificance));
        return PercentRank.interpolate(x, closestMatchBelow, closestMatchAbove, belowRank, aboveRank, significance);
    }
}
