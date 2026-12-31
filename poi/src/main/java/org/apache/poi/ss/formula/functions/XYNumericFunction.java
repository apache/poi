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

import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.LookupUtils.ValueVector;

public abstract class XYNumericFunction extends Fixed2ArgFunction {

    private static abstract class ValueArray implements ValueVector {
        private final int _size;
        protected ValueArray(int size) {
            _size = size;
        }
        @Override
        public ValueEval getItem(int index) {
            if (index < 0 || index > _size) {
                throw new IllegalArgumentException("Specified index " + index
                        + " is outside range (0.." + (_size - 1) + ")");
            }
            return getItemInternal(index);
        }
        protected abstract ValueEval getItemInternal(int index);
        @Override
        public final int getSize() {
            return _size;
        }
    }

    private static final class SingleCellValueArray extends ValueArray {
        private final ValueEval _value;
        public SingleCellValueArray(ValueEval value) {
            super(1);
            _value = value;
        }
        @Override
        protected ValueEval getItemInternal(int index) {
            return _value;
        }
    }

    private static final class RefValueArray extends ValueArray {
        private final RefEval _ref;
        private final int _width;

        public RefValueArray(RefEval ref) {
            super(ref.getNumberOfSheets());
            _ref = ref;
            _width = ref.getNumberOfSheets();
        }
        @Override
        protected ValueEval getItemInternal(int index) {
            int sIx = (index % _width) + _ref.getFirstSheetIndex();
            return _ref.getInnerValueEval(sIx);
        }
    }

    private static final class AreaValueArray extends ValueArray {
        private final TwoDEval _ae;
        private final int _width;

        /**
         * @param height the number of rows to read, which is more than the height of an area
         * that was cut short before the area it is paired with
         */
        public AreaValueArray(TwoDEval ae, int height) {
            super(ae.getWidth() * height);
            _ae = ae;
            _width = ae.getWidth();
        }
        @Override
        protected ValueEval getItemInternal(int index) {
            int rowIx = index / _width;
            int colIx = index % _width;
            return _ae.getValue(rowIx, colIx);
        }
    }

    protected interface Accumulator {
        double accumulate(double x, double y);
    }

    /**
     * Constructs a new instance of the Accumulator used to calculated this function
     */
    protected abstract Accumulator createAccumulator();

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1) {

        double result;
        try {
            ArrayFunctionUtils.checkSingleValue(arg0);
            ArrayFunctionUtils.checkSingleValue(arg1);
            // two areas of the same size may have been cut short at different rows, as
            // whole-column ranges of different sheets are
            int rows = -1;
            if (arg0 instanceof TwoDEval tdX && arg1 instanceof TwoDEval tdY && tdX.getWidth() == tdY.getWidth()) {
                rows = ClippedAreas.rowsToVisit(tdX, tdY);
                if (rows < 0) {
                    return ErrorEval.NA;
                }
            }
            ValueVector vvX = createValueVector(arg0, rows);
            ValueVector vvY = createValueVector(arg1, rows);
            int size = vvX.getSize();
            if (size == 0 || vvY.getSize() != size) {
                return ErrorEval.NA;
            }
            result = evaluateInternal(vvX, vvY, size);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }
        if (Double.isNaN(result) || Double.isInfinite(result)) {
            return ErrorEval.NUM_ERROR;
        }
        return new NumberEval(result);
    }

    private double evaluateInternal(ValueVector x, ValueVector y, int size)
            throws EvaluationException {
        Accumulator acc = createAccumulator();

        // error handling is as if the x is fully evaluated before y
        ErrorEval firstXerr = null;
        ErrorEval firstYerr = null;
        boolean accumlatedSome = false;
        double result = 0.0;

        for (int i = 0; i < size; i++) {
            ValueEval vx = x.getItem(i);
            ValueEval vy = y.getItem(i);
            if (vx instanceof ErrorEval ex) {
                if (firstXerr == null) {
                    firstXerr = ex;
                    continue;
                }
            }
            if (vy instanceof ErrorEval ey) {
                if (firstYerr == null) {
                    firstYerr = ey;
                    continue;
                }
            }
            // only count pairs if both elements are numbers
            if (vx instanceof NumberEval nx && vy instanceof NumberEval ny) {
                accumlatedSome = true;
                result += acc.accumulate(nx.getNumberValue(), ny.getNumberValue());
            } else {
                // all other combinations of value types are silently ignored
            }
        }
        if (firstXerr != null) {
            throw new EvaluationException(firstXerr);
        }
        if (firstYerr != null) {
            throw new EvaluationException(firstYerr);
        }
        if (!accumlatedSome) {
            throw new EvaluationException(ErrorEval.DIV_ZERO);
        }
        return result;
    }

    private static ValueVector createValueVector(ValueEval arg, int rows) throws EvaluationException {
        if (arg instanceof ErrorEval ee) {
            throw new EvaluationException(ee);
        }
        if (arg instanceof TwoDEval td) {
            return new AreaValueArray(td, rows < 0 ? td.getHeight() : rows);
        }
        if (arg instanceof RefEval re) {
            return new RefValueArray(re);
        }
        return new SingleCellValueArray(arg);
    }
}
