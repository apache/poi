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

import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.MissingArgEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.RefEval;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.util.Internal;

/**
 * Functions that put arrays together, take them apart or change their shape: VSTACK, HSTACK, TAKE, DROP, CHOOSEROWS,
 * CHOOSECOLS, TOROW, TOCOL, WRAPROWS, WRAPCOLS and EXPAND.
 * <p>
 * As in Excel, empty cells stay empty in their results, though a formula shows 0 for one.
 *
 * @since 6.1.0
 */
@Internal
public final class ArrayShapeFunctions {

    /** the most cells a result may hold */
    private static final long MAX_CELLS = 1L << 24;

    private ArrayShapeFunctions() {
        // no instances of this class
    }

    /** a function of arrays, whose arguments are evaluated as arrays */
    private interface Body {
        ValueEval evaluate(ValueEval[] args, int srcRowIndex, int srcColumnIndex) throws EvaluationException;
    }

    private static final class ShapeFunction implements FreeRefFunction, ArrayFunction, ArrayMode {
        private final int minArgs;
        private final int maxArgs;
        private final Body body;

        ShapeFunction(int minArgs, int maxArgs, Body body) {
            this.minArgs = minArgs;
            this.maxArgs = maxArgs;
            this.body = body;
        }

        @Override
        public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
            return evaluateArray(args, ec.getRowIndex(), ec.getColumnIndex());
        }

        @Override
        public ValueEval evaluateArray(ValueEval[] args, int srcRowIndex, int srcColumnIndex) {
            if (args.length < minArgs || args.length > maxArgs) {
                return ErrorEval.VALUE_INVALID;
            }
            try {
                return body.evaluate(args, srcRowIndex, srcColumnIndex);
            } catch (EvaluationException e) {
                return e.getErrorEval();
            }
        }
    }

    public static final FreeRefFunction VSTACK = new ShapeFunction(1, 254, (args, r, c) -> stack(args, r, c, true));
    public static final FreeRefFunction HSTACK = new ShapeFunction(1, 254, (args, r, c) -> stack(args, r, c, false));
    public static final FreeRefFunction TAKE = new ShapeFunction(2, 3, (args, r, c) -> takeOrDrop(args, r, c, true));
    public static final FreeRefFunction DROP = new ShapeFunction(2, 3, (args, r, c) -> takeOrDrop(args, r, c, false));
    public static final FreeRefFunction CHOOSEROWS = new ShapeFunction(2, 254, (args, r, c) -> choose(args, r, c, true));
    public static final FreeRefFunction CHOOSECOLS = new ShapeFunction(2, 254, (args, r, c) -> choose(args, r, c, false));
    public static final FreeRefFunction TOROW = new ShapeFunction(1, 3, (args, r, c) -> flatten(args, r, c, true));
    public static final FreeRefFunction TOCOL = new ShapeFunction(1, 3, (args, r, c) -> flatten(args, r, c, false));
    public static final FreeRefFunction WRAPROWS = new ShapeFunction(2, 3, (args, r, c) -> wrap(args, r, c, true));
    public static final FreeRefFunction WRAPCOLS = new ShapeFunction(2, 3, (args, r, c) -> wrap(args, r, c, false));
    public static final FreeRefFunction EXPAND = new ShapeFunction(2, 4, ArrayShapeFunctions::expand);

    /** an array of values, by rows */
    private static final class Grid {
        final int height;
        final int width;
        final ValueEval[] values;

        Grid(int height, int width) {
            this.height = height;
            this.width = width;
            this.values = new ValueEval[height * width];
        }

        ValueEval get(int row, int column) {
            return values[row * width + column];
        }

        void set(int row, int column, ValueEval value) {
            values[row * width + column] = value;
        }

        ValueEval toResult(int srcRowIndex, int srcColumnIndex) {
            for (int i = 0; i < values.length; i++) {
                if (values[i] == MissingArgEval.instance) {
                    values[i] = BlankEval.instance;
                }
            }
            if (values.length == 1) {
                return values[0];
            }
            return new CacheAreaEval(srcRowIndex, srcColumnIndex,
                    srcRowIndex + height - 1, srcColumnIndex + width - 1, values);
        }
    }

    private static Grid grid(ValueEval eval) {
        if (eval instanceof RefEval refEval) {
            eval = refEval.offset(0, 0, 0, 0);
        }
        if (eval instanceof TwoDEval area) {
            Grid grid = new Grid(area.getHeight(), area.getWidth());
            for (int r = 0; r < grid.height; r++) {
                for (int c = 0; c < grid.width; c++) {
                    grid.set(r, c, area.getValue(r, c));
                }
            }
            return grid;
        }
        Grid grid = new Grid(1, 1);
        grid.set(0, 0, eval);
        return grid;
    }

    private static boolean isOmitted(ValueEval[] args, int index) {
        return args.length <= index || args[index] == MissingArgEval.instance;
    }

    /** a whole number, truncated like Excel does */
    private static long number(ValueEval arg, int srcRowIndex, int srcColumnIndex) throws EvaluationException {
        ValueEval value = OperandResolver.getSingleValue(arg, srcRowIndex, srcColumnIndex);
        double d = OperandResolver.coerceValueToDouble(value);
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            throw new EvaluationException(ErrorEval.NUM_ERROR);
        }
        return (long) d;
    }

    private static ValueEval stack(ValueEval[] args, int srcRowIndex, int srcColumnIndex, boolean vertical)
            throws EvaluationException {
        List<Grid> grids = new ArrayList<>();
        int length = 0;
        int across = 0;
        for (ValueEval arg : args) {
            if (arg == MissingArgEval.instance) {
                throw EvaluationException.invalidValue();
            }
            Grid grid = grid(arg);
            grids.add(grid);
            length += vertical ? grid.height : grid.width;
            across = Math.max(across, vertical ? grid.width : grid.height);
        }
        Grid result = vertical ? new Grid(length, across) : new Grid(across, length);
        int at = 0;
        for (Grid grid : grids) {
            for (int i = 0; i < (vertical ? grid.height : grid.width); i++) {
                for (int j = 0; j < across; j++) {
                    // the smaller arrays are padded with #N/A
                    if (vertical) {
                        result.set(at + i, j, j < grid.width ? grid.get(i, j) : ErrorEval.NA);
                    } else {
                        result.set(j, at + i, j < grid.height ? grid.get(j, i) : ErrorEval.NA);
                    }
                }
            }
            at += vertical ? grid.height : grid.width;
        }
        return result.toResult(srcRowIndex, srcColumnIndex);
    }

    private static ValueEval takeOrDrop(ValueEval[] args, int srcRowIndex, int srcColumnIndex, boolean take)
            throws EvaluationException {
        Grid grid = grid(args[0]);
        int[] rows = range(args, 1, grid.height, take, srcRowIndex, srcColumnIndex);
        int[] columns = range(args, 2, grid.width, take, srcRowIndex, srcColumnIndex);
        int height = rows[1] - rows[0];
        int width = columns[1] - columns[0];
        if (height <= 0 || width <= 0) {
            throw new EvaluationException(ErrorEval.CALC);
        }
        Grid result = new Grid(height, width);
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                result.set(r, c, grid.get(rows[0] + r, columns[0] + c));
            }
        }
        return result.toResult(srcRowIndex, srcColumnIndex);
    }

    /**
     * @return the first index and the index after the last of what is taken or what is left after dropping
     */
    private static int[] range(ValueEval[] args, int index, int size, boolean take, int srcRowIndex,
                               int srcColumnIndex) throws EvaluationException {
        if (isOmitted(args, index)) {
            return new int[]{0, size};
        }
        long n = number(args[index], srcRowIndex, srcColumnIndex);
        // not Math.abs(n), which stays negative for Long.MIN_VALUE
        int count = n >= size || n <= -size ? size : (int) Math.abs(n);
        if (take) {
            return n >= 0 ? new int[]{0, count} : new int[]{size - count, size};
        }
        return n >= 0 ? new int[]{count, size} : new int[]{0, size - count};
    }

    private static ValueEval choose(ValueEval[] args, int srcRowIndex, int srcColumnIndex, boolean rows)
            throws EvaluationException {
        Grid grid = grid(args[0]);
        int size = rows ? grid.height : grid.width;
        List<Integer> chosen = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            if (args[i] == MissingArgEval.instance) {
                throw EvaluationException.invalidValue();
            }
            for (ValueEval value : grid(args[i]).values) {
                long n = number(value, srcRowIndex, srcColumnIndex);
                if (n == 0 || n < -size || n > size) {
                    throw EvaluationException.invalidValue();
                }
                chosen.add((int) (n > 0 ? n - 1 : size + n));
            }
        }
        Grid result = rows ? new Grid(chosen.size(), grid.width) : new Grid(grid.height, chosen.size());
        for (int r = 0; r < result.height; r++) {
            for (int c = 0; c < result.width; c++) {
                result.set(r, c, rows ? grid.get(chosen.get(r), c) : grid.get(r, chosen.get(c)));
            }
        }
        return result.toResult(srcRowIndex, srcColumnIndex);
    }

    private static ValueEval flatten(ValueEval[] args, int srcRowIndex, int srcColumnIndex, boolean toRow)
            throws EvaluationException {
        Grid grid = grid(args[0]);
        long ignore = isOmitted(args, 1) ? 0 : number(args[1], srcRowIndex, srcColumnIndex);
        if (ignore < 0 || ignore > 3) {
            throw EvaluationException.invalidValue();
        }
        boolean byColumn = !isOmitted(args, 2) && OperandResolver.coerceValueToBoolean(
                OperandResolver.getSingleValue(args[2], srcRowIndex, srcColumnIndex), false);
        List<ValueEval> values = new ArrayList<>();
        for (int i = 0; i < grid.values.length; i++) {
            ValueEval value = byColumn ? grid.get(i % grid.height, i / grid.height) : grid.values[i];
            if ((ignore & 1) != 0 && value == BlankEval.instance || (ignore & 2) != 0 && value instanceof ErrorEval) {
                continue;
            }
            values.add(value);
        }
        if (values.isEmpty()) {
            throw new EvaluationException(ErrorEval.CALC);
        }
        Grid result = toRow ? new Grid(1, values.size()) : new Grid(values.size(), 1);
        values.toArray(result.values);
        return result.toResult(srcRowIndex, srcColumnIndex);
    }

    private static ValueEval wrap(ValueEval[] args, int srcRowIndex, int srcColumnIndex, boolean byRows)
            throws EvaluationException {
        Grid vector = grid(args[0]);
        if (vector.height > 1 && vector.width > 1) {
            throw EvaluationException.invalidValue();
        }
        long count = number(args[1], srcRowIndex, srcColumnIndex);
        if (count < 1) {
            throw new EvaluationException(ErrorEval.NUM_ERROR);
        }
        ValueEval pad = isOmitted(args, 2) ? ErrorEval.NA
                : OperandResolver.getSingleValue(args[2], srcRowIndex, srcColumnIndex);
        int n = vector.values.length;
        int across = (int) Math.min(count, n);
        int lines = (n + across - 1) / across;
        Grid result = byRows ? new Grid(lines, across) : new Grid(across, lines);
        for (int i = 0; i < lines * across; i++) {
            ValueEval value = i < n ? vector.values[i] : pad;
            if (byRows) {
                result.set(i / across, i % across, value);
            } else {
                result.set(i % across, i / across, value);
            }
        }
        return result.toResult(srcRowIndex, srcColumnIndex);
    }

    private static ValueEval expand(ValueEval[] args, int srcRowIndex, int srcColumnIndex)
            throws EvaluationException {
        Grid grid = grid(args[0]);
        long height = isOmitted(args, 1) ? grid.height : number(args[1], srcRowIndex, srcColumnIndex);
        long width = isOmitted(args, 2) ? grid.width : number(args[2], srcRowIndex, srcColumnIndex);
        if (height < grid.height || width < grid.width) {
            throw EvaluationException.invalidValue();
        }
        if (height > Integer.MAX_VALUE || width > Integer.MAX_VALUE) {
            // as in Excel, which gives #VALUE! for a count that does not fit in an int
            throw EvaluationException.invalidValue();
        }
        if (height > MAX_CELLS || width > MAX_CELLS || height * width > MAX_CELLS) {
            throw new EvaluationException(ErrorEval.NUM_ERROR);
        }
        ValueEval pad = isOmitted(args, 3) ? ErrorEval.NA
                : OperandResolver.getSingleValue(args[3], srcRowIndex, srcColumnIndex);
        Grid result = new Grid((int) height, (int) width);
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                result.set(r, c, r < grid.height && c < grid.width ? grid.get(r, c) : pad);
            }
        }
        return result.toResult(srcRowIndex, srcColumnIndex);
    }
}
