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

import org.apache.poi.ss.formula.FormulaEvaluationLimits;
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
import org.apache.poi.ss.util.NumberComparer;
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

    private enum operator {
        largerThan,
        largerEqualThan,
        smallerThan,
        smallerEqualThan,
        equal,
        notEqual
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
     * Test a value against a simple (< > <= >= = <> starts-with) condition string.
     *
     * @param value The value to check.
     * @param condition The condition to check for.
     * @return Whether the condition holds.
     * @throws EvaluationException If comparison operator and operands don't match.
     */
    private static boolean testNormalCondition(ValueEval value, ValueEval condition)
            throws EvaluationException {
        if(condition instanceof StringEval se) {
            String conditionString = se.getStringValue();

            if(conditionString.startsWith("<")) { // It's a </<=/<> condition.
                String number = conditionString.substring(1);
                if(number.startsWith("=")) {
                    number = number.substring(1);
                    return testNumericCondition(value, operator.smallerEqualThan, number);
                } else if (number.startsWith(">")) {
                    number = number.substring(1);
                    boolean itsANumber = isNumber(number);
                    if (itsANumber) {
                        return testNumericCondition(value, operator.notEqual, number);
                    } else {
                        return testStringCondition(value, operator.notEqual, number);
                    }
                } else {
                    return testNumericCondition(value, operator.smallerThan, number);
                }
            } else if(conditionString.startsWith(">")) { // It's a >/>= condition.
                String number = conditionString.substring(1);
                if(number.startsWith("=")) {
                    number = number.substring(1);
                    return testNumericCondition(value, operator.largerEqualThan, number);
                } else {
                    return testNumericCondition(value, operator.largerThan, number);
                }
            } else if(conditionString.startsWith("=")) { // It's a = condition.
                String stringOrNumber = conditionString.substring(1);

                if(stringOrNumber.isEmpty()) {
                    return value instanceof BlankEval;
                }
                // Distinguish between string and number.
                boolean itsANumber = isNumber(stringOrNumber);
                if(itsANumber) {
                    return testNumericCondition(value, operator.equal, stringOrNumber);
                } else { // It's a string.
                    return testStringCondition(value, operator.equal, stringOrNumber);
                }
            } else { // It's a text starts-with condition.
                if(conditionString.isEmpty()) {
                    return value instanceof StringEval;
                } else {
                    String valueString = value instanceof BlankEval ? "" : OperandResolver.coerceValueToString(value);
                    final String lowerValue = valueString.toLowerCase(LocaleUtil.getUserLocale());
                    final String lowerCondition = conditionString.toLowerCase(LocaleUtil.getUserLocale());
                    final WildcardMatcher wildCardMatcher = WildcardMatcher.compile(lowerCondition);
                    if (wildCardMatcher == null) {
                        return lowerValue.startsWith(lowerCondition);
                    } else {
                        return wildCardMatcher.matches(lowerValue);
                    }
                }
            }
        } else if(condition instanceof NumericValueEval num) {
            double conditionNumber = num.getNumberValue();
            Double valueNumber = getNumberFromValueEval(value);
            return valueNumber != null && conditionNumber == valueNumber;
        } else if(condition instanceof ErrorEval conditionError) {
            if(value instanceof ErrorEval valueError) {
                return conditionError.getErrorCode() == valueError.getErrorCode();
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    /**
     * Test whether a value matches a numeric condition.
     * @param valueEval Value to check.
     * @param op Comparator to use.
     * @param condition Value to check against.
     * @return whether the condition holds.
     * @throws EvaluationException If it's impossible to turn the condition into a number.
     */
    private static boolean testNumericCondition(
            ValueEval valueEval, operator op, String condition)
            throws EvaluationException {
        // Construct double from ValueEval.
        if(!(valueEval instanceof NumericValueEval num))
            return false;
        double value = num.getNumberValue();

        // Construct double from condition.
        double conditionValue;
        if (!FormulaEvaluationLimits.isNumberTextLengthAllowed(condition)) {
            throw new EvaluationException(ErrorEval.VALUE_INVALID);
        }
        try {
            conditionValue = Integer.parseInt(condition);
        } catch (NumberFormatException e) { // It's not an int.
            try {
                conditionValue = Double.parseDouble(condition);
            } catch (NumberFormatException e2) { // It's not a double.
                throw new EvaluationException(ErrorEval.VALUE_INVALID);
            }
        }

        int result = NumberComparer.compare(value, conditionValue);
        return switch (op) {
            case largerThan -> result > 0;
            case largerEqualThan -> result >= 0;
            case smallerThan -> result < 0;
            case smallerEqualThan -> result <= 0;
            case equal -> result == 0;
            case notEqual -> result != 0;
        };
    }

    /**
     * Test whether a value matches a text condition.
     * @param valueEval Value to check.
     * @param op Comparator to use.
     * @param condition Value to check against.
     * @return whether the condition holds.
     */
    private static boolean testStringCondition(
        ValueEval valueEval, operator op, String condition) {

        String valueString = valueEval instanceof BlankEval ? "" : OperandResolver.coerceValueToString(valueEval);
        return switch (op) {
            case equal -> StringUtil.equalsIgnoreCase(valueString, condition);
            case notEqual -> !StringUtil.equalsIgnoreCase(valueString, condition);
            default -> false;
        };
    }

    private static Double getNumberFromValueEval(ValueEval value) {
        if(value instanceof NumericValueEval num) {
            return num.getNumberValue();
        }
        else if(value instanceof StringValueEval sve) {
            String stringValue = sve.getStringValue();
            if (!FormulaEvaluationLimits.isNumberTextLengthAllowed(stringValue)) {
                return null;
            }
            try {
                return Double.parseDouble(stringValue);
            } catch (NumberFormatException e2) {
                return null;
            }
        }
        else {
            return null;
        }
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

    /**
     * Determines whether a given string represents a valid number.
     *
     * @param value The string to be checked if it represents a number.
     * @return {@code true} if the string can be parsed as either an integer or
     *         a double; {@code false} otherwise.
     */
    private static boolean isNumber(String value) {
        boolean itsANumber;
        if (!FormulaEvaluationLimits.isNumberTextLengthAllowed(value)) {
            return false;
        }
        try {
            Integer.parseInt(value);
            itsANumber = true;
        } catch (NumberFormatException e) { // It's not an int.
            try {
                Double.parseDouble(value);
                itsANumber = true;
            } catch (NumberFormatException e2) { // It's a string.
                itsANumber = false;
            }
        }
        return itsANumber;
    }
}
