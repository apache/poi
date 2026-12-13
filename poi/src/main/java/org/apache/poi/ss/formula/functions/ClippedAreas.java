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

import java.util.Arrays;

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.FormulaParseException;
import org.apache.poi.ss.formula.TwoDEval;
import org.apache.poi.ss.formula.eval.AreaEval;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.CountUtils.I_MatchPredicate;

/**
 * Helps the functions that take several areas of the same size, or that count cells, to deal
 * with areas that were cut short at the last row in use (see
 * {@link TwoDEval#getReferencedHeight()}). Two whole-column ranges of different sheets are cut
 * short at different rows although they are the same size, and the rows that were cut off are
 * all the same - blank in an area of a sheet - which matters to a function that counts cells.
 */
final class ClippedAreas {
    private ClippedAreas() {
    }

    /**
     * @param areas the areas that have to be the same height, {@code null}s are ignored
     * @return the number of rows to visit to see every row in use of every area, or {@code -1}
     * if the areas are not the same height. Each area can be read up to this row, also when it
     * was cut short before it.
     */
    static int rowsToVisit(TwoDEval... areas) {
        // the areas of a sheet say how many rows they refer to. An array that was calculated may
        // not: if it was calculated from an area that was cut short, by a function that does not
        // keep the rows after that, it is only as high as that area was
        int referencedHeight = -1;
        for (TwoDEval area : areas) {
            if (area != null && !(area instanceof CacheAreaEval)) {
                if (referencedHeight != -1 && area.getReferencedHeight() != referencedHeight) {
                    return -1;
                }
                referencedHeight = area.getReferencedHeight();
            }
        }
        if (referencedHeight == -1) {
            for (TwoDEval area : areas) {
                if (area != null) {
                    referencedHeight = area.getReferencedHeight();
                    break;
                }
            }
        }
        int rows = -1;
        for (TwoDEval area : areas) {
            if (area != null && area.getReferencedHeight() == referencedHeight) {
                rows = Math.max(rows, area.getHeight());
            }
        }
        for (TwoDEval area : areas) {
            if (area != null && area.getReferencedHeight() != referencedHeight && area.getHeight() != rows) {
                return -1;
            }
        }
        return rows;
    }

    /**
     * @param rows the result of {@link #rowsToVisit(TwoDEval...)}
     * @return the number of rows after those, that every area was cut short by, which is 0 if
     * one of the areas ends there. In each area these rows are all the same, so the row at
     * index {@code rows} can be read to stand for them.
     */
    static int rowsNotVisited(int rows, TwoDEval... areas) {
        int notVisited = Integer.MAX_VALUE;
        for (TwoDEval area : areas) {
            if (area != null) {
                notVisited = Math.min(notVisited, area.getReferencedHeight() - rows);
            }
        }
        return notVisited == Integer.MAX_VALUE ? 0 : Math.max(notVisited, 0);
    }

    /**
     * @return the number of cells that the area was cut short by that match the predicate, which
     * have to be added to the count of the matching cells
     */
    static long matchingCellsNotVisited(TwoDEval area, I_MatchPredicate predicate) {
        int rows = rowsNotVisited(area.getHeight(), area);
        if (predicate == null || rows == 0) {
            return 0;
        }
        long result = 0;
        for (int c = 0; c < area.getWidth(); c++) {
            if (predicate.matches(area.getValue(area.getHeight(), c))) {
                result += rows;
            }
        }
        return result;
    }

    /**
     * @return the number of rows that the argument refers to, which is more than its height
     * when it is an area that was cut short at the last row in use
     */
    static int referencedHeight(ValueEval arg) {
        return arg instanceof AreaEval ae ? ae.getReferencedHeight() : 1;
    }

    /**
     * @return the value of the argument that goes with the element in row i and column j of
     * the result, or the error that it comes to
     */
    static ValueEval element(ValueEval arg, int firstRow, int firstCol, int i, int j) {
        if (arg instanceof AreaEval ae && i >= ae.getHeight() && i < ae.getReferencedHeight()) {
            // a row that the area was cut short by
            int width = ae.getWidth();
            if (width == 1) {
                return ae.getRelativeValue(i, 0);
            }
            return j < width ? ae.getRelativeValue(i, j) : ErrorEval.NA;
        }
        if (arg instanceof AreaEval ae && (ae.getReferencedHeight() > 1 && i >= ae.getReferencedHeight()
                || ae.getWidth() > 1 && j >= ae.getWidth())) {
            // the other arrays are larger
            return ErrorEval.NA;
        }
        if (arg instanceof CacheAreaEval ae) {
            return ae.getRelativeValue(ae.getReferencedHeight() == 1 ? 0 : i, ae.getWidth() == 1 ? 0 : j);
        }
        try {
            return OperandResolver.getSingleValue(arg, firstRow + i, firstCol + j);
        } catch (FormulaParseException e) {
            return ErrorEval.NAME_INVALID;
        } catch (EvaluationException e) {
            return e.getErrorEval();
        } catch (RuntimeException e) {
            if(e.getMessage().startsWith("Don't know how to evaluate name")){
                return ErrorEval.NAME_INVALID;
            } else {
                throw e;
            }
        }
    }

    /**
     * @param vals the rows of the result, followed by the row that stands for the rows after
     * them when {@code referencedHeight} is more than {@code height}
     */
    static ValueEval result(int srcRowIndex, int srcColumnIndex, int height, int width,
            int referencedHeight, ValueEval[] vals) {
        if (referencedHeight <= height) {
            if (vals.length == 1) {
                return vals[0];
            }
            return new CacheAreaEval(srcRowIndex, srcColumnIndex, srcRowIndex + height - 1, srcColumnIndex + width - 1, vals);
        }
        ValueEval[] body = Arrays.copyOf(vals, height * width);
        ValueEval[] rest = Arrays.copyOfRange(vals, height * width, vals.length);
        return new CacheAreaEval(srcRowIndex, srcColumnIndex, srcRowIndex + height - 1, srcColumnIndex + width - 1,
                body, rest, referencedHeight);
    }
}
