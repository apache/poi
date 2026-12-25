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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.util.CellRangeAddress;

/**
 * The ranges of the array formulas in a sheet, indexed so that finding the range holding a cell
 * doesn't need to check every array formula in the sheet.
 * <p>
 * Each range is registered against every block of rows that it spans, so a lookup only checks the
 * ranges that share the cell's row block. Indexing by row block rather than by cell keeps a large
 * array formula from costing one entry per cell it covers.
 * <p>
 * The blocks come in several sizes, 64 rows for the smallest and 64 times the previous size for each
 * of the others. A range is registered with the smallest size at which it spans fewer than 64 blocks,
 * so that an array formula down a whole column doesn't cost thousands of entries either. The rows of
 * a range read from a file are not limited to those of a sheet, the largest size covers any of them.
 */
final class ArrayFormulaRanges {
    private static final int ROW_BLOCK_SHIFT = 6;
    private static final int LEVEL_SHIFT = 6;
    private static final int MAX_BLOCKS_PER_RANGE = 64;
    /** the blocks of the last level hold 2^30 rows, so no range of int rows spans more than 4 of them */
    private static final int LEVELS = 5;

    private final Map<CellRangeAddress, Entry> ranges = new HashMap<>();
    /** per level, the entries of each row block in the order they were added */
    private final List<Map<Integer, List<Entry>>> levels = new ArrayList<>(LEVELS);
    private long added;

    ArrayFormulaRanges() {
        for (int level = 0; level < LEVELS; level++) {
            levels.add(new HashMap<>());
        }
    }

    /**
     * Records {@code range}. Does nothing if an equal range is already recorded.
     */
    void add(CellRangeAddress range) {
        if (ranges.containsKey(range)) {
            return;
        }
        // copy, so that a caller changing its range later doesn't corrupt the index
        Entry entry = new Entry(range.copy(), added++);
        ranges.put(entry.range, entry);
        int shift = shift(entry.level);
        Map<Integer, List<Entry>> rowBlocks = levels.get(entry.level);
        for (int block = entry.range.getFirstRow() >> shift; block <= entry.range.getLastRow() >> shift; block++) {
            rowBlocks.computeIfAbsent(block, k -> new ArrayList<>()).add(entry);
        }
    }

    /**
     * Forgets {@code range}, which must be one returned by {@link #find(int, int)}.
     */
    void remove(CellRangeAddress range) {
        Entry entry = ranges.remove(range);
        if (entry == null) {
            return;
        }
        int shift = shift(entry.level);
        Map<Integer, List<Entry>> rowBlocks = levels.get(entry.level);
        for (int block = entry.range.getFirstRow() >> shift; block <= entry.range.getLastRow() >> shift; block++) {
            List<Entry> inBlock = rowBlocks.get(block);
            if (inBlock != null) {
                inBlock.remove(entry);
                if (inBlock.isEmpty()) {
                    rowBlocks.remove(block);
                }
            }
        }
    }

    /**
     * @return the earliest recorded range holding the cell, or {@code null} if none does
     */
    CellRangeAddress find(int rowIndex, int columnIndex) {
        Entry found = null;
        for (int level = 0; level < LEVELS; level++) {
            Map<Integer, List<Entry>> rowBlocks = levels.get(level);
            if (rowBlocks.isEmpty()) {
                continue;
            }
            List<Entry> inBlock = rowBlocks.get(rowIndex >> shift(level));
            if (inBlock == null) {
                continue;
            }
            for (Entry entry : inBlock) {
                if (found != null && entry.order > found.order) {
                    // the entries of a block are in the order they were added
                    break;
                }
                if (entry.range.isInRange(rowIndex, columnIndex)) {
                    found = entry;
                    break;
                }
            }
        }
        return found == null ? null : found.range;
    }

    private static int shift(int level) {
        return ROW_BLOCK_SHIFT + level * LEVEL_SHIFT;
    }

    private static final class Entry {
        private final CellRangeAddress range;
        private final long order;
        private final int level;

        Entry(CellRangeAddress range, long order) {
            this.range = range;
            this.order = order;
            int level = 0;
            while (level < LEVELS - 1
                    && (range.getLastRow() >> shift(level)) - (range.getFirstRow() >> shift(level)) >= MAX_BLOCKS_PER_RANGE) {
                level++;
            }
            this.level = level;
        }
    }
}
