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
import org.apache.poi.ss.formula.eval.BlankEval;
import org.apache.poi.ss.formula.functions.CountUtils.I_MatchPredicate;

/**
 * Helps the functions that take several areas of the same size, or that count cells, to deal
 * with areas that were cut short at the last row in use (see
 * {@link TwoDEval#getReferencedHeight()}). Two whole-column ranges of different sheets are cut
 * short at different rows although they are the same size, and the rows that were cut off are
 * all blank, which matters to a function that counts blank cells.
 */
final class ClippedAreas {
    private ClippedAreas() {
    }

    /**
     * @param areas the areas that have to be the same height, {@code null}s are ignored
     * @return the number of rows to visit to see every row in use of every area, or {@code -1}
     * if the areas are not the same height. Each area can be read up to this row, also when it
     * was cut short before it: the rows after that are blank.
     */
    static int rowsToVisit(TwoDEval... areas) {
        boolean sameReferencedHeight = true;
        boolean sameHeight = true;
        int referencedHeight = -1;
        int height = -1;
        int maxHeight = -1;
        for (TwoDEval area : areas) {
            if (area == null) {
                continue;
            }
            if (height == -1) {
                referencedHeight = area.getReferencedHeight();
                height = area.getHeight();
            }
            sameReferencedHeight &= area.getReferencedHeight() == referencedHeight;
            sameHeight &= area.getHeight() == height;
            maxHeight = Math.max(maxHeight, area.getHeight());
        }
        if (sameReferencedHeight) {
            return maxHeight;
        }
        // an area that was cut short and an array that was calculated from such an area
        return sameHeight ? height : -1;
    }

    /**
     * @param visitedRows the number of rows of the area that were visited
     * @return the number of cells in the rows of the area after those, which are all blank
     */
    static long cellsNotVisited(TwoDEval area, int visitedRows) {
        long rows = (long) area.getReferencedHeight() - visitedRows;
        return rows <= 0 ? 0 : rows * area.getWidth();
    }

    /**
     * @return the number of cells that the area was cut short by, when the predicate matches a
     * blank cell, and otherwise 0. They have to be added to the count of the matching cells.
     */
    static long matchingCellsNotVisited(TwoDEval area, I_MatchPredicate predicate) {
        if (predicate == null || area.getReferencedHeight() <= area.getHeight()
                || !predicate.matches(BlankEval.instance)) {
            return 0;
        }
        return cellsNotVisited(area, area.getHeight());
    }
}
