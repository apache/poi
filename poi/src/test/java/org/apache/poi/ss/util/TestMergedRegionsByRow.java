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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class TestMergedRegionsByRow {
    @Test
    void regionsOfRow() {
        final MergedRegionsByRow regions = new MergedRegionsByRow();
        for (String ref : new String[]{"C8:D9", "A2:B2", "A3:A6", "C2:C4"}) {
            regions.add(CellRangeAddress.valueOf(ref));
        }
        assertRegions(regions, 0);
        assertRegions(regions, 1, "A2:B2", "C2:C4");
        assertRegions(regions, 1, "A2:B2", "C2:C4");
        assertRegions(regions, 2, "A3:A6", "C2:C4");
        assertRegions(regions, 5, "A3:A6");
        // regions can be added on the way, also those that start above the current row
        regions.add(CellRangeAddress.valueOf("E1:E7"));
        regions.add(CellRangeAddress.valueOf("E1:E5"));
        assertRegions(regions, 5, "A3:A6", "E1:E7");
        // rows can be skipped
        assertRegions(regions, 8, "C8:D9");
        assertRegions(regions, 9);
    }

    @Test
    void regionsAreInTheOrderInWhichTheyWereAdded() {
        final MergedRegionsByRow regions = new MergedRegionsByRow();
        for (String ref : new String[]{"A3:B9", "A1:C9", "A2:A9"}) {
            regions.add(CellRangeAddress.valueOf(ref));
        }
        assertRegions(regions, 0, "A1:C9");
        assertRegions(regions, 1, "A1:C9", "A2:A9");
        assertRegions(regions, 2, "A3:B9", "A1:C9", "A2:A9");
        regions.add(CellRangeAddress.valueOf("A1:D9"));
        assertRegions(regions, 2, "A3:B9", "A1:C9", "A2:A9", "A1:D9");
    }

    private static void assertRegions(MergedRegionsByRow regions, int row, String... expected) {
        final List<String> actual = new ArrayList<>();
        regions.get(row).forEach(region -> actual.add(region.formatAsString()));
        assertEquals(Arrays.asList(expected), actual, "row " + row);
    }
}
