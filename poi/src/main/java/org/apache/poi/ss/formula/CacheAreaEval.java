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

package org.apache.poi.ss.formula;

import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.AreaEvalBase;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.ptg.AreaI;
import org.apache.poi.ss.formula.ptg.AreaI.OffsetArea;
import org.apache.poi.ss.util.CellReference;

/**
 * Provides holding structure for temporary values in arrays during the evaluation process.
 * As such, Row/Column references do not actually correspond to data in the file.
 */

public final class CacheAreaEval extends AreaEvalBase {

    /* Value container */
    private final ValueEval[] _values;
    /** the values of each row after the last one, or null: see the constructor */
    private final ValueEval[] _restOfRows;
    private final int _referencedHeight;

    public CacheAreaEval(AreaI ptg, ValueEval[] values) {
        super(ptg);
        _values = values;
        _restOfRows = null;
        _referencedHeight = 0;
    }

    public CacheAreaEval(int firstRow, int firstColumn, int lastRow, int lastColumn, ValueEval[] values) {
        super(firstRow, firstColumn, lastRow, lastColumn);
        _values = values;
        _restOfRows = null;
        _referencedHeight = 0;
    }

    /**
     * An array that was calculated from an area that was cut short at the last row in use (see
     * {@link TwoDEval#getReferencedHeight()}). The rows that the area was cut short by are all
     * the same in the result, so they are held as a single row.
     *
     * @param values the values of the rows from {@code firstRow} to {@code lastRow}
     * @param restOfRows the values of each of the rows after {@code lastRow}, one for each column
     * @param referencedHeight the number of rows of the array, with the rows after {@code lastRow}
     * @since 6.1.0
     */
    public CacheAreaEval(int firstRow, int firstColumn, int lastRow, int lastColumn, ValueEval[] values,
            ValueEval[] restOfRows, int referencedHeight) {
        super(firstRow, firstColumn, lastRow, lastColumn);
        if (restOfRows.length != lastColumn - firstColumn + 1) {
            throw new IllegalArgumentException("restOfRows must have a value for each column");
        }
        if (referencedHeight <= lastRow - firstRow + 1) {
            throw new IllegalArgumentException("referencedHeight must be more than the number of rows");
        }
        _values = values;
        _restOfRows = restOfRows;
        _referencedHeight = referencedHeight;
    }

    @Override
    public int getReferencedHeight() {
        return _restOfRows == null ? getHeight() : _referencedHeight;
    }

    @Override
    public ValueEval getRelativeValue(int relativeRowIndex, int relativeColumnIndex) {
        return getRelativeValue(-1, relativeRowIndex, relativeColumnIndex);
    }

    @Override
    public ValueEval getRelativeValue(int sheetIndex, int relativeRowIndex, int relativeColumnIndex) {
        if (_restOfRows != null && relativeRowIndex >= getHeight() && relativeRowIndex < _referencedHeight) {
            return _restOfRows[relativeColumnIndex];
        }
        int oneDimensionalIndex = relativeRowIndex * getWidth() + relativeColumnIndex;
        return _values[oneDimensionalIndex];
    }

    @Override
    public AreaEval offset(int relFirstRowIx, int relLastRowIx,
            int relFirstColIx, int relLastColIx) {

        AreaI area = new OffsetArea(getFirstRow(), getFirstColumn(),
                relFirstRowIx, relLastRowIx, relFirstColIx, relLastColIx);

        int height = area.getLastRow() - area.getFirstRow() + 1;
        int width = area.getLastColumn() - area.getFirstColumn() + 1;

        ValueEval[] newVals = new ValueEval[height * width];

        int startRow = area.getFirstRow() - getFirstRow();
        int startCol = area.getFirstColumn() - getFirstColumn();

        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                ValueEval temp;

                /* CacheAreaEval is only temporary value representation, does not equal sheet selection
                 * so any attempts going beyond the selection results in BlankEval
                 */
                if (_restOfRows != null && startRow + j >= getHeight() && startRow + j < _referencedHeight
                        && startCol + i >= 0 && startCol + i < getWidth()) {
                    // one of the rows that the array was cut short by
                    temp = _restOfRows[startCol + i];
                }
                else if (startRow + j > getLastRow() || startCol + i > getLastColumn()) {
                    temp = BlankEval.instance;
                }
                else {
                    temp = _values[(startRow + j) * getWidth() + (startCol + i)];
                }
                newVals[j * width + i] = temp;
            }
        }

        return new CacheAreaEval(area, newVals);
    }

    @Override
    public TwoDEval getRow(int rowIndex) {
        if (rowIndex >= getReferencedHeight()) {
            throw new IllegalArgumentException("Invalid rowIndex " + rowIndex
                    + ".  Allowable range is (0.." + getReferencedHeight() + ").");
        }
        int absRowIndex = getFirstRow() + rowIndex;
        ValueEval[] values = new ValueEval[getWidth()];

        for (int i = 0; i < values.length; i++) {
            values[i] = getRelativeValue(rowIndex, i);
        }
        return new CacheAreaEval(absRowIndex, getFirstColumn() , absRowIndex, getLastColumn(), values);
    }

    @Override
    public TwoDEval getColumn(int columnIndex) {
        if (columnIndex >= getWidth()) {
            throw new IllegalArgumentException("Invalid columnIndex " + columnIndex
                    + ".  Allowable range is (0.." + getWidth() + ").");
        }
        int absColIndex = getFirstColumn() + columnIndex;
        ValueEval[] values = new ValueEval[getHeight()];

        for (int i = 0; i < values.length; i++) {
            values[i] = getRelativeValue(i, columnIndex);
        }

        if (_restOfRows != null) {
            return new CacheAreaEval(getFirstRow(), absColIndex, getLastRow(), absColIndex, values,
                    new ValueEval[] { _restOfRows[columnIndex] }, _referencedHeight);
        }
        return new CacheAreaEval(getFirstRow(), absColIndex, getLastRow(), absColIndex, values);
    }

    public String toString() {
        CellReference crA = new CellReference(getFirstRow(), getFirstColumn());
        CellReference crB = new CellReference(getLastRow(), getLastColumn());
        return getClass().getName() + "[" +
                crA.formatAsString() +
                ':' +
                crB.formatAsString() +
                "]";
    }
}
