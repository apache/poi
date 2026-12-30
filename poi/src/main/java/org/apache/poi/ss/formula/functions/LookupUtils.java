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

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;

import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.BoolEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.NumericValueEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.StringEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.util.Internal;

/**
 * Common functionality used by VLOOKUP, HLOOKUP, LOOKUP and MATCH
 */
@Internal
public final class LookupUtils {

    /**
     * The longest text that VLOOKUP, HLOOKUP, LOOKUP and MATCH look up in Excel, and the longest that they match
     * with wildcards. XLOOKUP and XMATCH do not have this limit.
     */
    private static final int MAX_LOOKUP_TEXT_LENGTH = 255;

    public enum MatchMode {
        ExactMatch(0),
        ExactMatchFallbackToSmallerValue(-1),
        ExactMatchFallbackToLargerValue(1),
        WildcardMatch(2);

        private final int intValue;

        MatchMode(final int intValue) {
            this.intValue = intValue;
        }

        public int getIntValue() { return intValue; }
    }

    public enum SearchMode {
        IterateForward(1),
        IterateBackward(-1),
        BinarySearchForward(2),
        BinarySearchBackward(-2);

        private final int intValue;

        SearchMode(final int intValue) {
            this.intValue = intValue;
        }

        public int getIntValue() { return intValue; }
    }

    private static final Map<Integer, MatchMode> matchModeMap;
    private static final Map<Integer, SearchMode> searchModeMap;

    static {
        final Map<Integer, MatchMode> mmMap = new HashMap<>();
        for (MatchMode mode : MatchMode.values()) {
            mmMap.put(mode.getIntValue(), mode);
        }
        matchModeMap = Collections.unmodifiableMap(mmMap);
        final Map<Integer, SearchMode> smMap = new HashMap<>();
        for (SearchMode mode : SearchMode.values()) {
            smMap.put(mode.getIntValue(), mode);
        }
        searchModeMap = Collections.unmodifiableMap(smMap);
    }

    public static MatchMode matchMode(int m) {
        MatchMode mode = matchModeMap.get(m);
        if (mode == null) {
            throw new IllegalArgumentException("unknown match mode " + m);
        }
        return mode;
    }

    public static SearchMode searchMode(int s) {
        SearchMode mode = searchModeMap.get(s);
        if (mode == null) {
            throw new IllegalArgumentException("unknown search mode " + s);
        }
        return mode;
    }

    /**
     * Represents a single row or column within an {@code AreaEval}.
     */
    public interface ValueVector {
        ValueEval getItem(int index);
        int getSize();

        default Iterator<Integer> indexIterator() {
            return new Iterator<Integer>() {
                private int pos = 0;

                @Override
                public boolean hasNext() {
                    return pos < getSize();
                }

                @Override
                public Integer next() {
                    if (!hasNext()) throw new NoSuchElementException();
                    return pos++;
                }
            };
        }

        default Iterator<Integer> reverseIndexIterator() {
            return new Iterator<Integer>() {
                // the index after the next one, so that the first one is the last item
                private int pos = getSize();

                @Override
                public boolean hasNext() {
                    return pos > 0;
                }

                @Override
                public Integer next() {
                    pos--;
                    if (pos < 0) throw new NoSuchElementException();
                    return pos;
                }
            };
        }
    }

    private static final class RowVector implements ValueVector {

        private final TwoDEval _tableArray;
        private final int _size;
        private final int _rowIndex;

        public RowVector(TwoDEval tableArray, int rowIndex) {
            _rowIndex = rowIndex;
            int lastRowIx =  tableArray.getHeight() - 1;
            if(rowIndex < 0 || rowIndex > lastRowIx) {
                throw new IllegalArgumentException("Specified row index (" + rowIndex
                        + ") is outside the allowed range (0.." + lastRowIx + ")");
            }
            _tableArray = tableArray;
            _size = tableArray.getWidth();
        }

        @Override
        public ValueEval getItem(int index) {
            if(index > _size) {
                throw new ArrayIndexOutOfBoundsException("Specified index (" + index
                        + ") is outside the allowed range (0.." + (_size-1) + ")");
            }
            return _tableArray.getValue(_rowIndex, index);
        }

        @Override
        public int getSize() {
            return _size;
        }
    }

    private static final class ColumnVector implements ValueVector {

        private final TwoDEval _tableArray;
        private final int _size;
        private final int _columnIndex;

        public ColumnVector(TwoDEval tableArray, int columnIndex) {
            this(tableArray, columnIndex, false);
        }

        /**
         * @param withCutOffRows whether to have one more item, for the rows that the area was
         * cut short by, which can be read from the area as the row after its last one
         */
        public ColumnVector(TwoDEval tableArray, int columnIndex, boolean withCutOffRows) {
            _columnIndex = columnIndex;
            int lastColIx =  tableArray.getWidth()-1;
            if(columnIndex < 0 || columnIndex > lastColIx) {
                throw new IllegalArgumentException("Specified column index (" + columnIndex
                        + ") is outside the allowed range (0.." + lastColIx + ")");
            }
            _tableArray = tableArray;
            _size = _tableArray.getHeight() + (withCutOffRows ? 1 : 0);
        }

        @Override
        public ValueEval getItem(int index) {
            if(index > _size) {
                throw new ArrayIndexOutOfBoundsException("Specified index (" + index
                        + ") is outside the allowed range (0.." + (_size-1) + ")");
            }
            return _tableArray.getValue(index, _columnIndex);
        }
        @Override
        public int getSize() {
            return _size;
        }
    }

    private static final class SheetVector implements ValueVector {
        private final RefEval _re;
        private final int _size;

        public SheetVector(RefEval re) {
            _size = re.getNumberOfSheets();
            _re = re;
        }

        @Override
        public ValueEval getItem(int index) {
            if(index >= _size) {
                throw new ArrayIndexOutOfBoundsException("Specified index (" + index
                        + ") is outside the allowed range (0.." + (_size-1) + ")");
            }
            int sheetIndex = _re.getFirstSheetIndex() + index;
            return _re.getInnerValueEval(sheetIndex);
        }
        @Override
        public int getSize() {
            return _size;
        }
    }

    public static ValueVector createRowVector(TwoDEval tableArray, int relativeRowIndex) {
        return new RowVector(tableArray, relativeRowIndex);
    }
    public static ValueVector createColumnVector(TwoDEval tableArray, int relativeColumnIndex) {
        return new ColumnVector(tableArray, relativeColumnIndex);
    }

    /**
     * A column vector for a search that has to see the rows that the area was cut short by, at
     * the last row in use (see {@link TwoDEval#getReferencedHeight()}). Those rows are all the
     * same, so the vector has a single item for them, after the items for the rows of the area:
     * its index is the height of the area. {@link #cutOffRowIndex(TwoDEval, int, boolean)} gives
     * the row that it stands for.
     *
     * @return a vector with one more item than the area has rows, when the area was cut short,
     * and otherwise the same as {@link #createColumnVector(TwoDEval, int)}
     * @since 6.1.0
     */
    public static ValueVector createColumnVectorWithCutOffRows(TwoDEval tableArray, int relativeColumnIndex) {
        return new ColumnVector(tableArray, relativeColumnIndex,
                tableArray.getReferencedHeight() > tableArray.getHeight());
    }

    /**
     * @param index an index in a vector from {@link #createColumnVectorWithCutOffRows(TwoDEval, int)}
     * @param last whether the last of the matching rows is wanted, and not the first
     * @return the index of the row: {@code index}, unless that is the item that stands for the
     * rows that the area was cut short by and the last of them is wanted
     * @since 6.1.0
     */
    public static int cutOffRowIndex(TwoDEval tableArray, int index, boolean last) {
        if (last && index >= tableArray.getHeight() && tableArray.getReferencedHeight() > tableArray.getHeight()) {
            return tableArray.getReferencedHeight() - 1;
        }
        return index;
    }
    /**
     * @return {@code null} if the supplied area is neither a single row nor a single column
     */
    public static ValueVector createVector(TwoDEval ae) {
        if (ae.isColumn()) {
            return createColumnVector(ae, 0);
        }
        if (ae.isRow()) {
            return createRowVector(ae, 0);
        }
        return null;
    }

    public static ValueVector createVector(RefEval re) {
        return new SheetVector(re);
    }

    /**
     * Enumeration to support <b>4</b> valued comparison results.<p>
     * Excel lookup functions have complex behaviour in the case where the lookup array has mixed
     * types, and/or is unordered.  Contrary to suggestions in some Excel documentation, there
     * does not appear to be a universal ordering across types.  The binary search algorithm used
     * changes behaviour when the evaluated 'mid' value has a different type to the lookup value.<p>
     *
     * A simple int might have done the same job, but there is risk in confusion with the well
     * known {@code Comparable.compareTo()} and {@code Comparator.compare()} which both use
     * a ubiquitous 3 value result encoding.
     */
    public static final class CompareResult {
        private final boolean _isTypeMismatch;
        private final boolean _isLessThan;
        private final boolean _isEqual;
        private final boolean _isGreaterThan;

        private CompareResult(boolean isTypeMismatch, int simpleCompareResult) {
            if(isTypeMismatch) {
                _isTypeMismatch = true;
                _isLessThan = false;
                _isEqual = false;
                _isGreaterThan = false;
            } else {
                _isTypeMismatch = false;
                _isLessThan = simpleCompareResult < 0;
                _isEqual = simpleCompareResult == 0;
                _isGreaterThan = simpleCompareResult > 0;
            }
        }
        public static final CompareResult TYPE_MISMATCH = new CompareResult(true, 0);
        public static final CompareResult LESS_THAN = new CompareResult(false, -1);
        public static final CompareResult EQUAL = new CompareResult(false, 0);
        public static final CompareResult GREATER_THAN = new CompareResult(false, +1);

        public static CompareResult valueOf(int simpleCompareResult) {
            if(simpleCompareResult < 0) {
                return LESS_THAN;
            }
            if(simpleCompareResult > 0) {
                return GREATER_THAN;
            }
            return EQUAL;
        }

        public static CompareResult valueOf(boolean matches) {
            if(matches) {
                return EQUAL ;
            }
            return LESS_THAN;
        }


        public boolean isTypeMismatch() {
            return _isTypeMismatch;
        }
        public boolean isLessThan() {
            return _isLessThan;
        }
        public boolean isEqual() {
            return _isEqual;
        }
        public boolean isGreaterThan() {
            return _isGreaterThan;
        }
        public String toString() {
            return getClass().getName() + " [" +
                    formatAsString() +
                    "]";
        }

        private String formatAsString() {
            if(_isTypeMismatch) {
                return "TYPE_MISMATCH";
            }
            if(_isLessThan) {
                return "LESS_THAN";
            }
            if(_isEqual) {
                return "EQUAL";
            }
            if(_isGreaterThan) {
                return "GREATER_THAN";
            }
            // toString must be reliable
            return "??error??";
        }
    }

    public interface LookupValueComparer {
        /**
         * @return one of 4 instances or {@code CompareResult}: {@code LESS_THAN}, {@code EQUAL},
         * {@code GREATER_THAN} or {@code TYPE_MISMATCH}
         */
        CompareResult compareTo(ValueEval other);
    }

    private static abstract class LookupValueComparerBase implements LookupValueComparer {

        private final Class<? extends ValueEval> _targetClass;
        protected LookupValueComparerBase(ValueEval targetValue) {
            if(targetValue == null) {
                throw new IllegalStateException("targetValue cannot be null");
            }
            _targetClass = targetValue.getClass();
        }
        @Override
        public final CompareResult compareTo(ValueEval other) {
            if (other == null) {
                throw new IllegalStateException("compare to value cannot be null");
            }
            if (_targetClass != other.getClass()) {
                return CompareResult.TYPE_MISMATCH;
            }
            return compareSameType(other);
        }
        public String toString() {
            return getClass().getName() + " [" +
                    getValueAsString() +
                    "]";
        }
        protected abstract CompareResult compareSameType(ValueEval other);
        /** used only for debug purposes */
        protected abstract String getValueAsString();
    }

    private static class StringLookupComparer extends LookupValueComparerBase {

        private final String _value;
        /** {@code null} if the value has no wildcards, or if they have no special meaning */
        private final WildcardMatcher _wildCardMatcher;
        /** the length of the text above which the wildcards match nothing */
        private final int _maxWildcardTextLength;

        /**
         * @param wildcards whether wildcards have their special meaning in the value
         */
        StringLookupComparer(StringEval se, boolean wildcards) {
            this(se, wildcards ? WildcardMatcher.compileLookupValue(se.getStringValue()) : null, MAX_LOOKUP_TEXT_LENGTH);
        }

        StringLookupComparer(StringEval se, WildcardMatcher wildcardMatcher, int maxWildcardTextLength) {
            super(se);
            _value = se.getStringValue();
            _wildCardMatcher = wildcardMatcher;
            _maxWildcardTextLength = maxWildcardTextLength;
        }

        protected String convertToString(ValueEval other) {
            StringEval se = (StringEval) other;
            return se.getStringValue();
        }

        @Override
        protected CompareResult compareSameType(ValueEval other) {
            String stringValue = convertToString(other);
            if (_wildCardMatcher != null) {
                return CompareResult.valueOf(stringValue.length() <= _maxWildcardTextLength
                        && _wildCardMatcher.matches(stringValue));
            }

            return CompareResult.valueOf(_value.compareToIgnoreCase(stringValue));
        }
        @Override
        protected String getValueAsString() {
            return _value;
        }
    }

    private static final class TolerantStringLookupComparer extends StringLookupComparer {

        static StringEval convertToStringEval(ValueEval eval) {
            if (eval instanceof StringEval se) {
                return se;
            }
            String sv = OperandResolver.coerceValueToString(eval);
            return new StringEval(sv);
        }

        TolerantStringLookupComparer(ValueEval eval, boolean wildcards) {
            this(convertToStringEval(eval), wildcards);
        }

        private TolerantStringLookupComparer(StringEval se, boolean wildcards) {
            super(se, wildcards ? WildcardMatcher.compileLookupValue(se.getStringValue()) : null, Integer.MAX_VALUE);
        }

        @Override
        protected String convertToString(ValueEval other) {
            return OperandResolver.coerceValueToString(other);
        }
    }

    private static final class NumberLookupComparer extends LookupValueComparerBase {
        private final double _value;

        protected NumberLookupComparer(NumberEval ne) {
            super(ne);
            _value = ne.getNumberValue();
        }
        @Override
        protected CompareResult compareSameType(ValueEval other) {
            NumberEval ne = (NumberEval) other;
            return CompareResult.valueOf(Double.compare(_value, ne.getNumberValue()));
        }
        @Override
        protected String getValueAsString() {
            return String.valueOf(_value);
        }
    }
    private static final class BooleanLookupComparer extends LookupValueComparerBase {
        private final boolean _value;

        protected BooleanLookupComparer(BoolEval be) {
            super(be);
            _value = be.getBooleanValue();
        }
        @Override
        protected CompareResult compareSameType(ValueEval other) {
            BoolEval be = (BoolEval) other;
            boolean otherVal = be.getBooleanValue();
            if(_value == otherVal) {
                return CompareResult.EQUAL;
            }
            // TRUE > FALSE
            if(_value) {
                return CompareResult.GREATER_THAN;
            }
            return CompareResult.LESS_THAN;
        }
        @Override
        protected String getValueAsString() {
            return String.valueOf(_value);
        }
    }

    /**
     * The evaluation of VLOOKUP and HLOOKUP. An error in an argument comes before the result of the search, in the
     * order of the arguments. That the index is out of range only matters if the value is found, and so does
     * all that is wrong with an index that is read from a cell, which is #REF! whatever is in the cell.
     *
     * @param index the third argument: the 1-based column of the result for VLOOKUP, or the row for HLOOKUP
     * @param vertical whether to search the first column (VLOOKUP) or the first row (HLOOKUP)
     */
    static ValueEval lookupInTable(int srcRowIndex, int srcColumnIndex, ValueEval lookupValue, ValueEval table,
            ValueEval index, ValueEval rangeLookup, boolean vertical) {
        try {
            ValueEval value = OperandResolver.getSingleValue(lookupValue, srcRowIndex, srcColumnIndex);
            // null for a number, which is no table but only #N/A if there is no other error
            TwoDEval tableArray = isNumber(table) ? null : resolveLookupArrayArg(table);
            boolean indexFromCell = index instanceof RefEval || index instanceof AreaEval;
            double oneBasedIndex = indexFromCell ? 0 : resolveIndex(index, srcRowIndex, srcColumnIndex);
            boolean isRangeLookup = resolveRangeLookupArg(rangeLookup, srcRowIndex, srcColumnIndex);
            if (tableArray == null) {
                throw new EvaluationException(ErrorEval.NA);
            }

            int found = lookupFirstIndexOfValue(value,
                    vertical ? createColumnVector(tableArray, 0) : createRowVector(tableArray, 0), isRangeLookup);
            if (indexFromCell) {
                try {
                    oneBasedIndex = resolveIndex(index, srcRowIndex, srcColumnIndex);
                } catch (EvaluationException e) {
                    throw EvaluationException.invalidRef();
                }
            }
            if (oneBasedIndex < 1) {
                throw EvaluationException.invalidValue();
            }
            if (oneBasedIndex > (vertical ? tableArray.getWidth() : tableArray.getHeight())) {
                throw EvaluationException.invalidRef();
            }
            int resultIndex = (int) oneBasedIndex - 1;
            return vertical ? tableArray.getValue(found, resultIndex) : tableArray.getValue(resultIndex, found);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static double resolveIndex(ValueEval index, int srcRowIndex, int srcColumnIndex) throws EvaluationException {
        ValueEval value = OperandResolver.getSingleValue(index, srcRowIndex, srcColumnIndex);
        return Math.floor(OperandResolver.coerceValueToDouble(value));
    }

    /**
     * Resolves the area that VLOOKUP, HLOOKUP or LOOKUP searches, as {@link #resolveTableArrayArg(ValueEval)} other
     * than for the errors: an error is passed on, and a number, a boolean or the text of a number is #N/A.
     */
    static TwoDEval resolveLookupArrayArg(ValueEval eval) throws EvaluationException {
        if (eval instanceof ErrorEval error) {
            throw new EvaluationException(error);
        }
        if (isNumber(eval)) {
            throw new EvaluationException(ErrorEval.NA);
        }
        return resolveTableArrayArg(eval);
    }

    private static boolean isNumber(ValueEval eval) {
        return eval instanceof NumericValueEval
                || eval instanceof StringEval se && OperandResolver.parseDouble(se.getStringValue()) != null;
    }

    /**
     * The second argument (table_array) should be an area ref, but can actually be a cell ref, in
     * which case it is interpreted as a 1x1 area ref.  Other scalar values cause #VALUE! error.
     */
    public static TwoDEval resolveTableArrayArg(ValueEval eval) throws EvaluationException {
        if (eval instanceof TwoDEval twoDEval) {
            return twoDEval;
        }

        if(eval instanceof RefEval refEval) {
            // Make this cell ref look like a 1x1 area ref.

            // It doesn't matter if eval is a 2D or 3D ref, because that detail is never asked of AreaEval.
            return refEval.offset(0, 0, 0, 0);
        }
        throw EvaluationException.invalidValue();
    }


    /**
     * Resolves the last (optional) parameter (<b>range_lookup</b>) to the VLOOKUP and HLOOKUP functions.
     * @param rangeLookupArg must not be {@code null}
     */
    public static boolean resolveRangeLookupArg(ValueEval rangeLookupArg, int srcCellRow, int srcCellCol) throws EvaluationException {

        ValueEval valEval = OperandResolver.getSingleValue(rangeLookupArg, srcCellRow, srcCellCol);
        if(valEval == MissingArgEval.instance) {
            // Tricky:
            // forth arg exists but is not supplied: "=VLOOKUP(A1,A2:A4,2,)"
            return false;
        }
        if(valEval instanceof BlankEval) {
            // Tricky:
            // fourth arg supplied but evaluates to blank
            // this does not get the default value
            return false;
        }
        if(valEval instanceof BoolEval boolEval) {
            // Happy day flow
            return boolEval.getBooleanValue();
        }

        if (valEval instanceof StringEval stringEval) {
            String stringValue = stringEval.getStringValue();
            if(stringValue.isEmpty()) {
                // More trickiness:
                // Empty string is not the same as BlankEval.  It causes #VALUE! error
                throw EvaluationException.invalidValue();
            }
            // TODO move parseBoolean to OperandResolver
            Boolean b = Countif.parseBoolean(stringValue);
            if(b != null) {
                // string converted to boolean OK
                return b;
            }
            // Even more trickiness:
            // Note - even if the StringEval represents a number value (for example "1"),
            // Excel does not resolve it to a boolean.
            throw EvaluationException.invalidValue();
            // This is in contrast to the code below,, where NumberEvals values (for
            // example 0.01) *do* resolve to equivalent boolean values.
        }
        if (valEval instanceof NumericValueEval nve) {
            // zero is FALSE, everything else is TRUE
            return 0.0 != nve.getNumberValue();
        }
        throw new IllegalStateException("Unexpected eval type (" + valEval + ")");
    }

    public static int lookupFirstIndexOfValue(ValueEval lookupValue, ValueVector vector, boolean isRangeLookup) throws EvaluationException {
        LookupValueComparer lookupComparer = createLookupComparer(lookupValue, !isRangeLookup);
        int result;
        if(isRangeLookup) {
            result = performBinarySearch(vector, lookupComparer);
        } else {
            result = lookupFirstIndexOfValue(lookupComparer, vector, MatchMode.ExactMatch);
        }
        if(result < 0) {
            throw new EvaluationException(ErrorEval.NA);
        }
        return result;
    }

    public static int xlookupIndexOfValue(ValueEval lookupValue, ValueVector vector, MatchMode matchMode, SearchMode searchMode) throws EvaluationException {
        ValueEval modifiedLookup = lookupValue;
        if (lookupValue instanceof StringEval se &&
                (matchMode == MatchMode.ExactMatchFallbackToLargerValue || matchMode == MatchMode.ExactMatchFallbackToSmallerValue)) {
            String lookupText = se.getStringValue();
            StringBuilder sb = new StringBuilder(lookupText.length());
            boolean containsWildcard = false;
            for (char c : lookupText.toCharArray()) {
                switch (c) {
                    case '~', '?', '*' -> containsWildcard = true;
                    default -> sb.append(c);
                }
                if (containsWildcard)
                    break;
            }
            if (containsWildcard) {
                modifiedLookup = new StringEval(sb.toString());
            }
        }
        LookupValueComparer lookupComparer = createTolerantLookupComparer(modifiedLookup, matchMode == MatchMode.WildcardMatch);
        int result;
        if (searchMode == SearchMode.BinarySearchForward) {
            result = binarySearchIndexOfValue(lookupComparer, vector, matchMode, false);
        } else if (searchMode == SearchMode.BinarySearchBackward) {
            result = binarySearchIndexOfValue(lookupComparer, vector, matchMode, true);
        } else if (searchMode == SearchMode.IterateBackward) {
            result = lookupLastIndexOfValue(lookupComparer, vector, matchMode);
        } else {
            result = lookupFirstIndexOfValue(lookupComparer, vector, matchMode);
        }
        if(result < 0) {
            throw new EvaluationException(ErrorEval.NA);
        }
        return result;
    }

    /**
     * Finds first (lowest index) matching occurrence of specified value.
     * @param lookupComparer the value to be found in column or row vector
     * @param vector the values to be searched. For VLOOKUP this is the first column of the
     *  tableArray. For HLOOKUP this is the first row of the tableArray.
     * @param matchMode
     * @return zero based index into the vector, -1 if value cannot be found
     */
    private static int lookupFirstIndexOfValue(LookupValueComparer lookupComparer, ValueVector vector,
                                               MatchMode matchMode) {
        return lookupIndexOfValue(lookupComparer, vector, matchMode, false);
    }

    /**
     * Finds last (greatest index) matching occurrence of specified value.
     * @param lookupComparer the value to be found in column or row vector
     * @param vector the values to be searched. For VLOOKUP this is the first column of the
     *  tableArray. For HLOOKUP this is the first row of the tableArray.
     * @param matchMode
     * @return zero based index into the vector, -1 if value cannot be found
     */
    private static int lookupLastIndexOfValue(LookupValueComparer lookupComparer, ValueVector vector,
                                              MatchMode matchMode) {
        return lookupIndexOfValue(lookupComparer, vector, matchMode, true);
    }

    private static int lookupIndexOfValue(LookupValueComparer lookupComparer, ValueVector vector,
                                          MatchMode matchMode, boolean reverse) {
        int bestMatchIdx = -1;
        ValueEval bestMatchEval = null;
        Iterator<Integer> idxIter = reverse ? vector.reverseIndexIterator() : vector.indexIterator();
        while (idxIter.hasNext()) {
            int i = idxIter.next();
            ValueEval valueEval = vector.getItem(i);
            CompareResult result = lookupComparer.compareTo(valueEval);
            if (result.isEqual()) {
                return i;
            }
            switch (matchMode) {
                case ExactMatchFallbackToLargerValue -> {
                    if (result.isLessThan()) {
                        if (bestMatchEval == null) {
                            bestMatchIdx = i;
                            bestMatchEval = valueEval;
                        } else {
                            LookupValueComparer matchComparer = createTolerantLookupComparer(valueEval, false);
                            if (matchComparer.compareTo(bestMatchEval).isLessThan()) {
                                bestMatchIdx = i;
                                bestMatchEval = valueEval;
                            }
                        }
                    }
                }
                case ExactMatchFallbackToSmallerValue -> {
                    if (result.isGreaterThan()) {
                        if (bestMatchEval == null) {
                            bestMatchIdx = i;
                            bestMatchEval = valueEval;
                        } else {
                            LookupValueComparer matchComparer = createTolerantLookupComparer(valueEval, false);
                            if (matchComparer.compareTo(bestMatchEval).isGreaterThan()) {
                                bestMatchIdx = i;
                                bestMatchEval = valueEval;
                            }
                        }
                    }
                }
            }
        }
        return bestMatchIdx;
    }

    private static int binarySearchIndexOfValue(LookupValueComparer lookupComparer, ValueVector vector,
                                                MatchMode matchMode, boolean reverse) {
        int bestMatchIdx = -1;
        ValueEval bestMatchEval = null;
        HashSet<Integer> alreadySearched = new HashSet<>();
        BinarySearchIndexes bsi = new BinarySearchIndexes(vector.getSize());
        while (true) {
            int i = bsi.getMidIx();
            if(i < 0 || alreadySearched.contains(i)) {
                return bestMatchIdx;
            }
            alreadySearched.add(i);
            ValueEval valueEval = vector.getItem(i);
            CompareResult result = lookupComparer.compareTo(valueEval);
            if (result.isEqual()) {
                return i;
            }
            switch (matchMode) {
                case ExactMatchFallbackToLargerValue -> {
                    if (result.isLessThan()) {
                        if (bestMatchEval == null) {
                            bestMatchIdx = i;
                            bestMatchEval = valueEval;
                        } else {
                            LookupValueComparer matchComparer = createTolerantLookupComparer(valueEval, false);
                            if (matchComparer.compareTo(bestMatchEval).isLessThan()) {
                                bestMatchIdx = i;
                                bestMatchEval = valueEval;
                            }
                        }
                    }
                }
                case ExactMatchFallbackToSmallerValue -> {
                    if (result.isGreaterThan()) {
                        if (bestMatchEval == null) {
                            bestMatchIdx = i;
                            bestMatchEval = valueEval;
                        } else {
                            LookupValueComparer matchComparer = createTolerantLookupComparer(valueEval, false);
                            if (matchComparer.compareTo(bestMatchEval).isGreaterThan()) {
                                bestMatchIdx = i;
                                bestMatchEval = valueEval;
                            }
                        }
                    }
                }
            }
            if (result.isTypeMismatch()) {
                int newIdx = handleMidValueTypeMismatch(lookupComparer, vector, bsi, i, reverse);
                if (newIdx >= 0) {
                    return newIdx;
                }
            } else if (reverse) {
                bsi.narrowSearch(i, result.isGreaterThan());
            } else {
                bsi.narrowSearch(i, result.isLessThan());
            }
        }
    }

    /**
     * Encapsulates some standard binary search functionality so the unusual Excel behaviour can
     * be clearly distinguished.
     */
    private static final class BinarySearchIndexes {

        private int _lowIx;
        private int _highIx;

        public BinarySearchIndexes(int highIx) {
            _lowIx = -1;
            _highIx = highIx;
        }

        /**
         * @return -1 if the search range is empty
         */
        public int getMidIx() {
            int ixDiff = _highIx - _lowIx;
            if(ixDiff < 2) {
                return -1;
            }
            return _lowIx + (ixDiff / 2);
        }

        public int getLowIx() {
            return _lowIx;
        }
        public int getHighIx() {
            return _highIx;
        }
        public void narrowSearch(int midIx, boolean isLessThan) {
            if(isLessThan) {
                _highIx = midIx;
            } else {
                _lowIx = midIx;
            }
        }
    }
    /**
     * Excel has funny behaviour when the some elements in the search vector are the wrong type.
     *
     */
    static int performBinarySearch(ValueVector vector, LookupValueComparer lookupComparer) {
        // both low and high indexes point to values assumed too low and too high.
        BinarySearchIndexes bsi = new BinarySearchIndexes(vector.getSize());

        while(true) {
            int midIx = bsi.getMidIx();

            if(midIx < 0) {
                return bsi.getLowIx();
            }
            CompareResult cr = lookupComparer.compareTo(vector.getItem(midIx));
            if(cr.isTypeMismatch()) {
                int newMidIx = handleMidValueTypeMismatch(lookupComparer, vector, bsi, midIx, false);
                if(newMidIx < 0) {
                    continue;
                }
                midIx = newMidIx;
                cr = lookupComparer.compareTo(vector.getItem(midIx));
            }
            if(cr.isEqual()) {
                return findLastIndexInRunOfEqualValues(lookupComparer, vector, midIx, bsi.getHighIx());
            }
            bsi.narrowSearch(midIx, cr.isLessThan());
        }
    }
    /**
     * Excel seems to handle mismatched types initially by just stepping 'mid' ix forward to the
     * first compatible value.
     * @param midIx 'mid' index (value which has the wrong type)
     * @param reverse the data is sorted in reverse order
     * @return usually -1, signifying that the BinarySearchIndex has been narrowed to the new mid
     * index.  Zero or greater signifies that an exact match for the lookup value was found
     */
    private static int handleMidValueTypeMismatch(LookupValueComparer lookupComparer, ValueVector vector,
            BinarySearchIndexes bsi, int midIx, boolean reverse) {
        int newMid = midIx;
        int highIx = bsi.getHighIx();

        while(true) {
            newMid++;
            if(newMid == highIx) {
                // every element from midIx to highIx was the wrong type
                // move highIx down to the low end of the mid values
                bsi.narrowSearch(midIx, true);
                return -1;
            }
            CompareResult cr = lookupComparer.compareTo(vector.getItem(newMid));
            if(cr.isLessThan() && !reverse && newMid == highIx-1) {
                // move highIx down to the low end of the mid values
                bsi.narrowSearch(midIx, true);
                return -1;
                // but only when "newMid == highIx-1"? slightly weird.
                // It would seem more efficient to always do this.
            } else if(cr.isGreaterThan() && reverse && newMid == highIx-1) {
                // move highIx down to the low end of the mid values
                bsi.narrowSearch(midIx, true);
                return -1;
                // but only when "newMid == highIx-1"? slightly weird.
                // It would seem more efficient to always do this.
            }
            if(cr.isTypeMismatch()) {
                // keep stepping over values until the right type is found
                continue;
            }
            if(cr.isEqual()) {
                return newMid;
            }
            // Note - if moving highIx down (due to lookup<vector[newMid]),
            // this execution path only moves highIx it down as far as newMid, not midIx,
            // which would be more efficient.
            if (reverse) {
                bsi.narrowSearch(newMid, cr.isGreaterThan());
            } else {
                bsi.narrowSearch(newMid, cr.isLessThan());
            }
            return -1;
        }
    }
    /**
     * Once the binary search has found a single match, (V/H)LOOKUP steps one by one over subsequent
     * values to choose the last matching item.
     */
    private static int findLastIndexInRunOfEqualValues(LookupValueComparer lookupComparer, ValueVector vector,
                int firstFoundIndex, int maxIx) {
        for(int i=firstFoundIndex+1; i<maxIx; i++) {
            if(!lookupComparer.compareTo(vector.getItem(i)).isEqual()) {
                return i-1;
            }
        }
        return maxIx - 1;
    }

    /**
     * @param wildcards whether wildcards have their special meaning in the lookup value, if it is text
     * @throws EvaluationException (#VALUE!) if the lookup value is longer than Excel allows
     */
    static LookupValueComparer createLookupComparer(ValueEval lookupValue, boolean wildcards) throws EvaluationException {

        if (lookupValue == BlankEval.instance || lookupValue == MissingArgEval.instance) {
            // a blank or an argument that is left out translates to zero
            // Note - a blank eval in the lookup column/row never matches anything
            // empty string in the lookup column/row can only be matched by explicit empty string
            return new NumberLookupComparer(NumberEval.ZERO);
        }
        if (lookupValue instanceof StringEval stringEval) {
            if (stringEval.getStringValue().length() > MAX_LOOKUP_TEXT_LENGTH) {
                throw EvaluationException.invalidValue();
            }
            return new StringLookupComparer(stringEval, wildcards);
        }
        if (lookupValue instanceof NumberEval numberEval) {
            return new NumberLookupComparer(numberEval);
        }
        if (lookupValue instanceof BoolEval boolEval) {
            return new BooleanLookupComparer(boolEval);
        }
        throw new IllegalArgumentException("Bad lookup value type (" + lookupValue.getClass().getName() + ")");
    }

    private static LookupValueComparer createTolerantLookupComparer(ValueEval lookupValue, boolean wildcards) {
        if (lookupValue == BlankEval.instance || lookupValue == MissingArgEval.instance) {
            return new TolerantStringLookupComparer(new StringEval(""), wildcards);
        }
        if (lookupValue instanceof BoolEval boolEval) {
            return new BooleanLookupComparer(boolEval);
        }
        if (!wildcards && lookupValue instanceof NumberEval numberEval) {
            return new NumberLookupComparer(numberEval);
        }
        return new TolerantStringLookupComparer(lookupValue, wildcards);
    }
}
