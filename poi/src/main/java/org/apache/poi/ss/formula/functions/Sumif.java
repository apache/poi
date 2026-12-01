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

import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.CountUtils.I_MatchPredicate;

/**
 * Implementation for the Excel function SUMIF<p>
 *
 * Syntax : <br>
 *  SUMIF ( <b>range</b>, <b>criteria</b>, sum_range ) <br>
 *    <table>
 *      <caption>Parameter descriptions</caption>
 *      <tr><th>range</th><td>The range over which criteria is applied.  Also used for addend values when the third parameter is not present</td></tr>
 *      <tr><th>criteria</th><td>The value or expression used to filter rows from <b>range</b></td></tr>
 *      <tr><th>sum_range</th><td>Locates the top-left corner of the corresponding range of addends - values to be added (after being selected by the criteria)</td></tr>
 *    </table><br>
 */
public final class Sumif extends Var2or3ArgFunction implements ArrayFunction {

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1) {

        AreaEval aeRange;
        try {
            aeRange = convertRangeArg(arg0);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        return eval(srcRowIndex, srcColumnIndex, arg1, aeRange, aeRange);
    }

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1,
            ValueEval arg2) {

        AreaEval aeRange;
        AreaEval aeSum;
        try {
            aeRange = convertRangeArg(arg0);
            aeSum = createSumRange(arg2, aeRange);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        return eval(srcRowIndex, srcColumnIndex, arg1, aeRange, aeSum);
    }

    /**
     * Evaluated in array context (the result feeds an array-mode function such as SUMPRODUCT, or
     * the cell is part of an array formula): a multi-cell range as criteria means one sum per
     * criterion.
     * @since 6.0.0
     */
    @Override
    public ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if (args.length < 2 || args.length > 3) {
            return ErrorEval.VALUE_INVALID;
        }
        AreaEval aeRange;
        AreaEval aeSum;
        try {
            aeRange = convertRangeArg(args[0]);
            aeSum = args.length == 3 ? createSumRange(args[2], aeRange) : aeRange;
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        return eval(srcRowIndex, srcColumnIndex, args[1], aeRange, aeSum, true);
    }

    private static ValueEval eval(int srcRowIndex, int srcColumnIndex, ValueEval arg1, AreaEval aeRange, AreaEval aeSum) {
        return eval(srcRowIndex, srcColumnIndex, arg1, aeRange, aeSum, false);
    }

    private static ValueEval eval(int srcRowIndex, int srcColumnIndex, ValueEval arg1, AreaEval aeRange, AreaEval aeSum,
            boolean arrayContext) {
        if (Countif.isArrayCriteria(arg1, arrayContext)) {
            // one result per criterion
            return Countif.evaluateForEachCriterion((AreaEval) arg1,
                    criterion -> eval(srcRowIndex, srcColumnIndex, criterion, aeRange, aeSum, false));
        }
        I_MatchPredicate mp = Countif.createCriteriaPredicate(arg1, srcRowIndex, srcColumnIndex);
        if (mp == null) {
            return NumberEval.ZERO;
        } else {
            try {
                double result = sumMatchingCells(aeRange, mp, aeSum);
                return new NumberEval(result);
            } catch (EvaluationException var) {
                return var.getErrorEval();
            }

        }
    }

    private static double sumMatchingCells(AreaEval aeRange, I_MatchPredicate mp, AreaEval aeSum) throws EvaluationException {
        // the two ranges are the same size, but may have been cut short at different rows
        int height = Math.max(aeRange.getHeight(), aeSum.getHeight());
        int width = aeRange.getWidth();
        double result = 0.0D;

        for(int r = 0; r < height; ++r) {
            for(int c = 0; c < width; ++c) {
                result += accumulate(aeRange, mp, aeSum, r, c);
            }
        }

        return result;
    }

    private static double accumulate(AreaEval aeRange, I_MatchPredicate mp, AreaEval aeSum, int relRowIndex, int relColIndex) throws EvaluationException {
        if (!mp.matches(aeRange.getRelativeValue(relRowIndex, relColIndex))) {
            return 0.0D;
        } else {
            ValueEval addend = aeSum.getRelativeValue(relRowIndex, relColIndex);
            if (addend instanceof NumberEval ne) {
                return ne.getNumberValue();
            } else if (addend instanceof ErrorEval ee) {
                throw new EvaluationException(ee);
            } else {
                // everything else (including string and boolean values) counts as zero
                return 0.0;
            }
        }
    }

    /**
     * @return a range of the same dimensions as aeRange using eval to define the top left corner.
     * @throws EvaluationException if eval is not a reference
     */
    private static AreaEval createSumRange(ValueEval eval, AreaEval aeRange) throws EvaluationException {
        if (eval instanceof AreaEval ae) {
            return ae.offset(0, aeRange.getReferencedHeight()-1, 0, aeRange.getWidth()-1);
        }
        if (eval instanceof RefEval re) {
            return re.offset(0, aeRange.getReferencedHeight()-1, 0, aeRange.getWidth()-1);
        }
        throw new EvaluationException(ErrorEval.VALUE_INVALID);
    }

    private static AreaEval convertRangeArg(ValueEval eval) throws EvaluationException {
        if (eval instanceof AreaEval ae) {
            return ae;
        }
        if (eval instanceof RefEval re) {
            return re.offset(0, 0, 0, 0);
        }
        throw new EvaluationException(ErrorEval.VALUE_INVALID);
    }

}
