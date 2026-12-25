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

package org.apache.poi.ss.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

import org.apache.poi.util.Internal;

/**
 * Merged regions for code that goes through the rows of a sheet from top to bottom, so that it doesn't
 * need to check every merged region of the sheet for each row or cell.
 */
@Internal
public final class MergedRegionsByRow {
    private final PriorityQueue<CellRangeAddress> regionsBelow =
            new PriorityQueue<>(Comparator.comparingInt(CellRangeAddress::getFirstRow));
    private final List<CellRangeAddress> regionsInRow = new ArrayList<>();

    /**
     * Adds a merged region, which must not be changed afterwards.
     */
    public void add(CellRangeAddress region) {
        regionsBelow.add(region);
    }

    /**
     * @param row the 0-based row, which must not be above the row of an earlier call
     * @return the added regions that contain cells of the row, valid until the next call
     */
    public List<CellRangeAddress> get(int row) {
        while (!regionsBelow.isEmpty() && regionsBelow.peek().getFirstRow() <= row) {
            regionsInRow.add(regionsBelow.remove());
        }
        regionsInRow.removeIf(region -> region.getLastRow() < row);
        return regionsInRow;
    }
}
