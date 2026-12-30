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

import java.util.function.Supplier;

import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NotImplementedException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.StringValueEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.CountUtils.I_MatchPredicate;
import org.apache.poi.util.Internal;
import org.apache.poi.util.LocaleUtil;
import org.apache.poi.util.StringUtil;

/**
 * This class performs a D* calculation. It takes an {@link IDStarAlgorithm} object and
 * uses it for calculating the result value. Iterating a database and checking the
 * entries against the set of conditions is done here.
 *
 * TODO:
 * - functions as conditions
 */
@Internal
public final class DStarRunner implements Function3Arg {
    /**
     * Enum for convenience to identify and source implementations of the D* functions
     */
    public enum DStarAlgorithmEnum {
        /** @see DGet */
        DGET(DGet::new),
        /** @see DMin */
        DMIN(DMin::new),
        /** @see DMax */
        DMAX(DMax::new),
        /** @see DSum */
        DSUM(DSum::new),
        /** @see DCount */
        DCOUNT(DCount::new),
        /** @see DCountA */
        DCOUNTA(DCountA::new),
        /** @see DAverage */
        DAVERAGE(DAverage::new),
        /** @see DStdev */
        DSTDEV(DStdev::new),
        /** @see DStdevp */
        DSTDEVP(DStdevp::new),
        /** @see DVar */
        DVAR(DVar::new),
        /** @see DVarp */
        DVARP(DVarp::new),
        /** @see DProduct */
        DPRODUCT(DProduct::new),
        ;

        private final Supplier<IDStarAlgorithm> implSupplier;

        DStarAlgorithmEnum(Supplier<IDStarAlgorithm> implSupplier) {
            this.implSupplier = implSupplier;
        }

        /**
         * @return a new function implementation instance
         */
        public IDStarAlgorithm newInstance() {
            return implSupplier.get();
        }
    }
    private final DStarAlgorithmEnum algoType;

    /**
     * @param algorithm to implement
     */
    public DStarRunner(DStarAlgorithmEnum algorithm) {
        this.algoType = algorithm;
    }

    public ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
        if(args.length == 3) {
            return evaluate(srcRowIndex, srcColumnIndex, args[0], args[1], args[2]);
        }
        else {
            return ErrorEval.VALUE_INVALID;
        }
    }

    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex,
            ValueEval database, ValueEval filterColumn, ValueEval conditionDatabase) {
        // Input processing and error checks.
        if(!(database instanceof AreaEval db) || !(conditionDatabase instanceof AreaEval cdb)) {
            return ErrorEval.VALUE_INVALID;
        }

        // Create an algorithm runner.
        final IDStarAlgorithm algorithm = algoType.newInstance();

        int fc = -1;
        try {
            filterColumn = OperandResolver.getSingleValue(filterColumn, srcRowIndex, srcColumnIndex);
            if (filterColumn instanceof NumericValueEval num) {
                //fc is zero based while Excel uses 1 based column numbering
                fc = Math.toIntExact(Math.round(num.getNumberValue())) - 1;
            } else {
                fc = getColumnForName(filterColumn, db);
            }
            if(fc == -1 && !algorithm.allowEmptyMatchField()) {
                // column not found
                return ErrorEval.VALUE_INVALID;
            }
        } catch (EvaluationException e) {
            if (!algorithm.allowEmptyMatchField()) {
                return e.getErrorEval();
            }
        } catch (Exception e) {
            if (!algorithm.allowEmptyMatchField()) {
                return ErrorEval.VALUE_INVALID;
            }
        }


        // Iterate over all DB entries.
        final int height = db.getHeight();
        for(int row = 1; row < height; ++row) {
            boolean matches;
            try {
                matches = fulfillsConditions(db, row, cdb);
            }
            catch (EvaluationException e) {
                return ErrorEval.VALUE_INVALID;
            }
            // Filter each entry.
            if (matches) {
                ValueEval currentValueEval = resolveReference(db, row, fc);
                if (fc < 0 && algorithm.allowEmptyMatchField() && !(currentValueEval instanceof NumericValueEval)) {
                    currentValueEval = NumberEval.ZERO;
                }
                // Pass the match to the algorithm and conditionally abort the search.
                boolean shouldContinue = algorithm.processMatch(currentValueEval);
                if(! shouldContinue) {
                    break;
                }
            }
        }

        // Return the result of the algorithm.
        return algorithm.getResult();
    }

    /**
     *
     *
     * @param nameValueEval Must not be a RefEval or AreaEval. Thus make sure resolveReference() is called on the value first!
     * @param db Database
     * @return Corresponding column number.
     * @throws EvaluationException If it's not possible to turn all headings into strings.
     */
    private static int getColumnForName(ValueEval nameValueEval, AreaEval db)
            throws EvaluationException {
        if (nameValueEval instanceof NumericValueEval) {
            int columnNo =  OperandResolver.coerceValueToInt(nameValueEval) - 1;
            if (columnNo < 0 || columnNo >= db.getWidth()) {
                return -1;
            }
            return columnNo;
        }
        else {
            String name = OperandResolver.coerceValueToString(nameValueEval);
            return getColumnForString(db, name);
        }
    }

    /**
     * For a given database returns the column number for a column heading.
     * Comparison is case-insensitive.
     *
     * @param db Database.
     * @param name Column heading.
     * @return Corresponding column number.
     */
    private static int getColumnForString(AreaEval db, String name) {
        int resultColumn = -1;
        final int width = db.getWidth();
        for(int column = 0; column < width; ++column) {
            ValueEval columnNameValueEval = resolveReference(db, 0, column);
            if(columnNameValueEval instanceof BlankEval) {
                continue;
            }
            if(columnNameValueEval instanceof ErrorEval) {
                continue;
            }
            String columnName = OperandResolver.coerceValueToString(columnNameValueEval);
            if(StringUtil.equalsIgnoreCase(name, columnName)) {
                resultColumn = column;
                break;
            }
        }
        return resultColumn;
    }

    /**
     * Checks a row in a database against a condition database.
     *
     * @param db Database.
     * @param row The row in the database to check.
     * @param cdb The condition database to use for checking.
     * @return Whether the row matches the conditions.
     * @throws EvaluationException If references could not be resolved or comparison
     * operators and operands didn't match.
     */
    private static boolean fulfillsConditions(AreaEval db, int row, AreaEval cdb)
            throws EvaluationException {
        // Only one row must match to accept the input, so rows are ORed.
        // Each row is made up of cells where each cell is a condition,
        // all have to match, so they are ANDed.
        final int height = cdb.getHeight();
        for(int conditionRow = 1; conditionRow < height; ++conditionRow) {
            boolean matches = true;
            final int width = cdb.getWidth();
            for(int column = 0; column < width; ++column) { // columns are ANDed
                // Whether the condition column matches a database column, if not it's a
                // special column that accepts formulas.
                boolean columnCondition = true;
                ValueEval condition;

                // The condition to apply.
                condition = resolveReference(cdb, conditionRow, column);

                // If the condition is empty it matches.
                if(condition instanceof BlankEval)
                    continue;
                // The column in the DB to apply the condition to.
                ValueEval targetHeader = resolveReference(cdb, 0, column);

                if(!(targetHeader instanceof StringValueEval)) {
                    throw new EvaluationException(ErrorEval.VALUE_INVALID);
                }

                if (getColumnForName(targetHeader, db) == -1)
                    // No column found, it's again a special column that accepts formulas.
                    columnCondition = false;

                if(columnCondition) { // normal column condition
                    // Should not throw, checked above.
                    ValueEval value = resolveReference(db, row, getColumnForName(targetHeader, db));
                    if(!testNormalCondition(value, condition)) {
                        matches = false;
                        break;
                    }
                } else { // It's a special formula condition.
                    // TODO: Check whether the condition cell contains a formula and return #VALUE! if it doesn't.
                    if(OperandResolver.coerceValueToString(condition).isEmpty()) {
                        throw new EvaluationException(ErrorEval.VALUE_INVALID);
                    }
                    throw new NotImplementedException(
                            "D* function with formula conditions");
                }
            }
            if (matches) {
                return true;
            }
        }
        return false;
    }

    /**
     * Test a value against a simple (< > <= >= = <> starts-with) condition string, or a value. The conditions are
     * those of COUNTIF, other than that text without an operator matches the values that start with it.
     *
     * @param value The value to check.
     * @param condition The condition to check for.
     * @return Whether the condition holds.
     */
    private static boolean testNormalCondition(ValueEval value, ValueEval condition) {
        if (condition instanceof StringEval se) {
            switch (se.getStringValue()) {
                case "":
                    return value instanceof StringEval;
                case "=":
                    return value instanceof BlankEval;
                case "<", ">", "<=", ">=":
                    return false;
                default:
                    break;
            }
        }
        I_MatchPredicate predicate = Countif.createCriteriaPredicate(condition, 0, 0);
        if (condition instanceof StringEval se && predicate instanceof Countif.StringMatcher
                && "<>=".indexOf(se.getStringValue().charAt(0)) < 0) {
            return startsWith(value, se.getStringValue());
        }
        return predicate.matches(value);
    }

    private static boolean startsWith(ValueEval value, String condition) {
        if (value instanceof ErrorEval) {
            return false;
        }
        String valueString = value instanceof BlankEval ? "" : OperandResolver.coerceValueToString(value);
        final String lowerValue = valueString.toLowerCase(LocaleUtil.getUserLocale());
        final String lowerCondition = condition.toLowerCase(LocaleUtil.getUserLocale());
        final WildcardMatcher wildCardMatcher = WildcardMatcher.compile(lowerCondition);
        return wildCardMatcher == null ? lowerValue.startsWith(lowerCondition) : wildCardMatcher.matches(lowerValue);
    }

    /**
     * Resolve a ValueEval that's in an AreaEval.
     *
     * @param db AreaEval from which the cell to resolve is retrieved.
     * @param dbRow Relative row in the AreaEval.
     * @param dbCol Relative column in the AreaEval.
     * @return A ValueEval that is a NumberEval, StringEval, BoolEval, BlankEval or ErrorEval.
     */
    private static ValueEval resolveReference(AreaEval db, int dbRow, int dbCol) {
        try {
            return OperandResolver.getSingleValue(db.getValue(dbRow, dbCol), db.getFirstRow()+dbRow, db.getFirstColumn()+dbCol);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }
}
