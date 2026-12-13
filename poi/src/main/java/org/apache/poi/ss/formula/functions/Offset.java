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

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;
/**
 * Implementation for Excel function OFFSET()<p>
 *
 * OFFSET returns an area reference that is a specified number of rows and columns from a
 * reference cell or area.<p>
 *
 * <b>Syntax</b>:<br>
 * <b>OFFSET</b>(<b>reference</b>, <b>rows</b>, <b>cols</b>, height, width)<p>
 * <b>reference</b> is the base reference.<br>
 * <b>rows</b> is the number of rows up or down from the base reference.<br>
 * <b>cols</b> is the number of columns left or right from the base reference.<br>
 * <b>height</b> (default same height as base reference) is the row count for the returned area reference.<br>
 * <b>width</b> (default same width as base reference) is the column count for the returned area reference.<br>
 */
public final class Offset implements Function, FreeRefFunction {

    /**
     * A one dimensional base + offset.  Represents either a row range or a column range.
     * Two instances of this class together specify an area range.
     */
    /* package */ static final class LinearOffsetRange {

        // held as longs so that an offset or a length near the limits of an int cannot wrap around
        private final long _offset;
        private final long _length;

        public LinearOffsetRange(int offset, int length) {
            this((long) offset, (long) length);
        }

        private LinearOffsetRange(long offset, long length) {
            if(length == 0) {
                // handled that condition much earlier
                throw new IllegalStateException("length may not be zero");
            }
            _offset = offset;
            _length = length;
        }

        public long getFirstIndex() {
            return _offset;
        }
        /**
         * @return the index of the last row or column, which is only the far end of the range
         * once the range has been {@link #normaliseAndTranslate(int) normalised}
         */
        public long getLastIndex() {
            return (_offset + _length - 1);
        }
        /**
         * Moves the range by the specified translation amount.<p>
         *
         * This method also 'normalises' the range: Excel specifies that the width and height
         * parameters (length field here) cannot be negative.  However, OFFSET() does produce
         * sensible results in these cases.  That behavior is replicated here. <p>
         *
         * @param translationAmount may be zero negative or positive
         *
         * @return the equivalent {@code LinearOffsetRange} with a positive length, moved by the
         * specified translationAmount.
         */
        public LinearOffsetRange normaliseAndTranslate(int translationAmount) {
            if (_length > 0) {
                if(translationAmount == 0) {
                    return this;
                }
                return new LinearOffsetRange(translationAmount + _offset, _length);
            }
            return new LinearOffsetRange(translationAmount + _offset + _length + 1, -_length);
        }

        public boolean isOutOfBounds(int lowValidIx, int highValidIx) {
            return _offset < lowValidIx || getLastIndex() > highValidIx;
        }
        public String toString() {
            return getClass().getName() + " [" + _offset + "..." + getLastIndex() + "]";
        }
    }

    /**
     * Encapsulates either an area or cell reference which may be 2d or 3d.
     */
    private static final class BaseRef {
        private final int _firstRowIndex;
        private final int _firstColumnIndex;
        private final int _width;
        private final int _height;
        private final RefEval _refEval;
        private final AreaEval _areaEval;

        public BaseRef(RefEval re) {
            _refEval = re;
            _areaEval = null;
            _firstRowIndex = re.getRow();
            _firstColumnIndex = re.getColumn();
            _height = 1;
            _width = 1;
        }

        public BaseRef(AreaEval ae) {
            _refEval = null;
            _areaEval = ae;
            _firstRowIndex = ae.getFirstRow();
            _firstColumnIndex = ae.getFirstColumn();
            // not getHeight(), which is less when the area was cut short at the last row in use
            _height = ae.getReferencedHeight();
            _width = ae.getLastColumn() - ae.getFirstColumn() + 1;
        }

        public int getWidth() {
            return _width;
        }
        public int getHeight() {
            return _height;
        }
        public int getFirstRowIndex() {
            return _firstRowIndex;
        }
        public int getFirstColumnIndex() {
            return _firstColumnIndex;
        }

        public AreaEval offset(int relFirstRowIx, int relLastRowIx,
                int relFirstColIx, int relLastColIx) {
            if (_refEval == null) {
                return _areaEval.offset(relFirstRowIx, relLastRowIx, relFirstColIx, relLastColIx);
            }
            return _refEval.offset(relFirstRowIx, relLastRowIx, relFirstColIx, relLastColIx);
        }
    }

    /**
     * Evaluates OFFSET without knowing the workbook, so the result is only checked against the
     * limits of {@link SpreadsheetVersion#EXCEL2007}, the largest sheet. Prefer
     * {@link #evaluate(ValueEval[], OperationEvaluationContext)}, which uses the limits of the
     * workbook that is being evaluated.
     */
    @Override
    public ValueEval evaluate(ValueEval[] args, int srcCellRow, int srcCellCol) {
        return evaluate(args, srcCellRow, srcCellCol, SpreadsheetVersion.EXCEL2007);
    }

    /**
     * Evaluates OFFSET, answering {@code #REF!} when the result is not within a sheet of the
     * workbook that is being evaluated: a reference past column {@code IV} or row {@code 65536}
     * is an error in a {@code .xls} workbook.
     *
     * @since 6.1.0
     */
    @Override
    public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
        return evaluate(args, ec.getRowIndex(), ec.getColumnIndex(), ec.getWorkbook().getSpreadsheetVersion());
    }

    @SuppressWarnings("fallthrough")
    private static ValueEval evaluate(ValueEval[] args, int srcCellRow, int srcCellCol,
            SpreadsheetVersion ssVersion) {
        if(args.length < 3 || args.length > 5) {
            return ErrorEval.VALUE_INVALID;
        }

        try {
            BaseRef baseRef = evaluateBaseRef(args[0]);
            // optional arguments
            // If offsets are omitted, it is assumed to be 0.
            int rowOffset = (args[1] instanceof MissingArgEval) ? 0 : evaluateIntArg(args[1], srcCellRow, srcCellCol);
            int columnOffset = (args[2] instanceof MissingArgEval) ? 0 : evaluateIntArg(args[2], srcCellRow, srcCellCol);
            int height = baseRef.getHeight();
            int width = baseRef.getWidth();
            // optional arguments
            // If height or width are omitted, it is assumed to be the same height or width as reference.
            switch(args.length) {
                case 5:
                    if(!(args[4] instanceof MissingArgEval)) {
                        width = evaluateIntArg(args[4], srcCellRow, srcCellCol);
                    }
                    // fall-through to pick up height
                case 4:
                    if(!(args[3] instanceof MissingArgEval)) {
                        height = evaluateIntArg(args[3], srcCellRow, srcCellCol);
                    }
                    break;
                //case 3:
                    // nothing to do
                default:
                    break;
            }
            // Zero height or width raises #REF! error
            if(height == 0 || width == 0) {
                return ErrorEval.REF_INVALID;
            }
            LinearOffsetRange rowOffsetRange = new LinearOffsetRange(rowOffset, height);
            LinearOffsetRange colOffsetRange = new LinearOffsetRange(columnOffset, width);
            return createOffset(baseRef, rowOffsetRange, colOffsetRange, ssVersion);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
    }

    private static AreaEval createOffset(BaseRef baseRef,
            LinearOffsetRange orRow, LinearOffsetRange orCol, SpreadsheetVersion ssVersion)
            throws EvaluationException {
        LinearOffsetRange absRows = orRow.normaliseAndTranslate(baseRef.getFirstRowIndex());
        LinearOffsetRange absCols = orCol.normaliseAndTranslate(baseRef.getFirstColumnIndex());

        if(absRows.isOutOfBounds(0, ssVersion.getLastRowIndex())) {
            throw new EvaluationException(ErrorEval.REF_INVALID);
        }
        if(absCols.isOutOfBounds(0, ssVersion.getLastColumnIndex())) {
            throw new EvaluationException(ErrorEval.REF_INVALID);
        }
        // the normalised ranges are within the sheet, so they fit an int, and they have the first index
        // before the last one also when the height or the width is negative
        int baseRow = baseRef.getFirstRowIndex();
        int baseCol = baseRef.getFirstColumnIndex();
        return baseRef.offset(
                (int) absRows.getFirstIndex() - baseRow, (int) absRows.getLastIndex() - baseRow,
                (int) absCols.getFirstIndex() - baseCol, (int) absCols.getLastIndex() - baseCol);
    }

    private static BaseRef evaluateBaseRef(ValueEval eval) throws EvaluationException {

        if(eval instanceof RefEval re) {
            return new BaseRef(re);
        }
        if(eval instanceof AreaEval ae) {
            return new BaseRef(ae);
        }
        if (eval instanceof ErrorEval ee) {
            throw new EvaluationException(ee);
        }
        throw new EvaluationException(ErrorEval.VALUE_INVALID);
    }

    /**
     * OFFSET's numeric arguments (2..5) have similar processing rules
     */
    static int evaluateIntArg(ValueEval eval, int srcCellRow, int srcCellCol) throws EvaluationException {
        ValueEval ve = OperandResolver.getSingleValue(eval, srcCellRow, srcCellCol);
        return OperandResolver.coerceValueToInt(ve);
    }
}
