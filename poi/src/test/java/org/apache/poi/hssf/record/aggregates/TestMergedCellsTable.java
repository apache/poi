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

package org.apache.poi.hssf.record.aggregates;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class TestMergedCellsTable {

    /** A MergeCellsRecord has at most 1027 regions */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 1026, 1027, 1028, 2054, 2055})
    void recordSizeIsTheSizeOfTheRecords(int regions) {
        MergedCellsTable table = new MergedCellsTable();
        for (int i = 0; i < regions; i++) {
            table.addArea(i, 0, i, 1);
        }
        AtomicInteger size = new AtomicInteger();
        table.visitContainedRecords(r -> size.addAndGet(r.getRecordSize()));
        assertEquals(size.get(), table.getRecordSize());
    }
}
