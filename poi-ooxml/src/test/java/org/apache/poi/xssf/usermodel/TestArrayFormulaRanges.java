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

package org.apache.poi.xssf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

final class TestArrayFormulaRanges {

    @Test
    void findsRangeHoldingCell() {
        ArrayFormulaRanges ranges = new ArrayFormulaRanges();
        ranges.add(CellRangeAddress.valueOf("B2:C3"));
        ranges.add(CellRangeAddress.valueOf("E2"));

        assertEquals(CellRangeAddress.valueOf("B2:C3"), ranges.find(1, 1));
        assertEquals(CellRangeAddress.valueOf("B2:C3"), ranges.find(2, 2));
        assertEquals(CellRangeAddress.valueOf("E2"), ranges.find(1, 4));
        assertNull(ranges.find(0, 1), "row above the range");
        assertNull(ranges.find(1, 3), "column between the ranges");
        assertNull(ranges.find(3, 1), "row below the range");
    }

    @Test
    void findsRangeSpanningRowBlocks() {
        ArrayFormulaRanges ranges = new ArrayFormulaRanges();
        // rows 50 to 300 cross several 64-row blocks
        CellRangeAddress tall = CellRangeAddress.valueOf("A51:B301");
        ranges.add(tall);

        for (int row = 50; row <= 300; row++) {
            assertEquals(tall, ranges.find(row, 0));
            assertEquals(tall, ranges.find(row, 1));
        }
        assertNull(ranges.find(49, 0));
        assertNull(ranges.find(301, 0));
        assertNull(ranges.find(100, 2));

        ranges.remove(tall);
        for (int row = 50; row <= 300; row++) {
            assertNull(ranges.find(row, 0));
        }
    }

    @Test
    void removeOnlyForgetsThatRange() {
        ArrayFormulaRanges ranges = new ArrayFormulaRanges();
        ranges.add(CellRangeAddress.valueOf("A1:A100"));
        ranges.add(CellRangeAddress.valueOf("B10:B20"));

        ranges.remove(ranges.find(15, 0));

        assertNull(ranges.find(15, 0));
        assertEquals(CellRangeAddress.valueOf("B10:B20"), ranges.find(15, 1));
    }

    @Test
    void addingAnEqualRangeTwiceRecordsItOnce() {
        ArrayFormulaRanges ranges = new ArrayFormulaRanges();
        ranges.add(CellRangeAddress.valueOf("A1:A2"));
        ranges.add(CellRangeAddress.valueOf("A1:A2"));

        ranges.remove(CellRangeAddress.valueOf("A1:A2"));

        assertNull(ranges.find(0, 0));
    }

    @Test
    void laterChangesToTheAddedRangeAreIgnored() {
        ArrayFormulaRanges ranges = new ArrayFormulaRanges();
        CellRangeAddress range = CellRangeAddress.valueOf("A1:A2");
        ranges.add(range);

        range.setLastRow(500);

        assertEquals(CellRangeAddress.valueOf("A1:A2"), ranges.find(1, 0));
        assertNull(ranges.find(400, 0));
    }

    @Test
    void findsRangesOfAnyHeight() {
        // one row block, several of the smallest blocks, and the heights at which larger blocks are used
        int[] lastRows = {0, 63, 64, 4095, 4096, 262143, 262144, 1048575, 16777216, 1073741824, Integer.MAX_VALUE - 1};
        for (int firstRow : new int[]{0, 1, 63, 64, 5000}) {
            for (int lastRow : lastRows) {
                if (lastRow < firstRow) {
                    continue;
                }
                ArrayFormulaRanges ranges = new ArrayFormulaRanges();
                CellRangeAddress range = new CellRangeAddress(firstRow, lastRow, 2, 3);
                ranges.add(range);

                String msg = range.formatAsString();
                assertEquals(range, ranges.find(firstRow, 2), msg);
                assertEquals(range, ranges.find(lastRow, 3), msg);
                assertEquals(range, ranges.find(firstRow + (lastRow - firstRow) / 2, 2), msg);
                assertNull(ranges.find(firstRow, 1), msg);
                assertNull(ranges.find(lastRow, 4), msg);
                if (firstRow > 0) {
                    assertNull(ranges.find(firstRow - 1, 2), msg);
                }
                if (lastRow < Integer.MAX_VALUE - 1) {
                    assertNull(ranges.find(lastRow + 1, 2), msg);
                }

                ranges.remove(ranges.find(firstRow, 2));
                assertNull(ranges.find(firstRow, 2), msg);
                assertNull(ranges.find(lastRow, 3), msg);
            }
        }
    }

    @Test
    @Timeout(60)
    void manyRangesDownWholeColumns() {
        ArrayFormulaRanges ranges = new ArrayFormulaRanges();
        int lastRow = SpreadsheetVersion.EXCEL2007.getLastRowIndex();
        int count = 5000;
        for (int col = 0; col < count; col++) {
            // every second one goes beyond the rows of a sheet, as a range read from a file can
            ranges.add(new CellRangeAddress(col % 7, col % 2 == 0 ? lastRow : Integer.MAX_VALUE - 1, col, col));
        }

        for (int col = 0; col < count; col++) {
            CellRangeAddress found = ranges.find(lastRow, col);
            assertEquals(col, found.getFirstColumn());
            assertEquals(col % 7, found.getFirstRow());
            assertEquals(found, ranges.find(col % 7, col));
            if (col % 7 > 0) {
                assertNull(ranges.find(col % 7 - 1, col));
            }
        }
        assertNull(ranges.find(100, count));

        for (int col = 0; col < count; col += 2) {
            ranges.remove(ranges.find(lastRow, col));
        }
        for (int col = 0; col < count; col++) {
            assertEquals(col % 2 == 0, ranges.find(lastRow, col) == null);
        }
    }

    @Test
    void findsTheEarliestOfOverlappingRangesOfDifferentHeights() {
        CellRangeAddress small = CellRangeAddress.valueOf("A5:A6");
        CellRangeAddress medium = CellRangeAddress.valueOf("A1:A10000");
        CellRangeAddress tall = CellRangeAddress.valueOf("A1:B1048576");
        CellRangeAddress[][] orders = {
            {small, medium, tall}, {small, tall, medium}, {medium, small, tall},
            {medium, tall, small}, {tall, small, medium}, {tall, medium, small},
        };
        for (CellRangeAddress[] order : orders) {
            ArrayFormulaRanges ranges = new ArrayFormulaRanges();
            for (CellRangeAddress range : order) {
                ranges.add(range);
            }
            // row 5 is in all of them
            assertEquals(order[0], ranges.find(4, 0));
            ranges.remove(order[0]);
            assertEquals(order[1], ranges.find(4, 0));
            ranges.remove(order[1]);
            assertEquals(order[2], ranges.find(4, 0));
            ranges.remove(order[2]);
            assertNull(ranges.find(4, 0));
        }
    }
}
