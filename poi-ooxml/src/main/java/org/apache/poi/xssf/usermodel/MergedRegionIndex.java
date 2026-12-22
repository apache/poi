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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.util.CellRangeAddress;

/**
 * The merged regions of a sheet, indexed so that checking a new region for overlaps doesn't need to
 * check every merged region in the sheet.
 * <p>
 * Each region is registered against every block of 64 rows that it spans, as in
 * {@link ArrayFormulaRanges}. Regions spanning many blocks are kept in one separate list instead, so
 * that merging whole columns doesn't cost thousands of entries per region. Unlike array formulas,
 * equal or overlapping regions can occur and are all recorded, because
 * {@link XSSFSheet#addMergedRegionUnsafe(CellRangeAddress)} allows them.
 */
final class MergedRegionIndex {
    private static final int ROW_BLOCK_SHIFT = 6;
    private static final int MAX_BLOCKS_PER_REGION = 64;

    private final Map<Integer, List<CellRangeAddress>> rowBlocks = new HashMap<>();
    private final List<CellRangeAddress> tallRegions = new ArrayList<>();

    /**
     * Records {@code region}, which must not be changed afterwards.
     */
    void add(CellRangeAddress region) {
        if (isTall(region)) {
            tallRegions.add(region);
            return;
        }
        for (int block = firstBlock(region); block <= lastBlock(region); block++) {
            rowBlocks.computeIfAbsent(block, k -> new ArrayList<>()).add(region);
        }
    }

    /**
     * Forgets one region equal to {@code region}, if there is any.
     */
    void remove(CellRangeAddress region) {
        if (isTall(region)) {
            tallRegions.remove(region);
            return;
        }
        for (int block = firstBlock(region); block <= lastBlock(region); block++) {
            List<CellRangeAddress> inBlock = rowBlocks.get(block);
            if (inBlock != null) {
                inBlock.remove(region);
                if (inBlock.isEmpty()) {
                    rowBlocks.remove(block);
                }
            }
        }
    }

    /**
     * @return whether any recorded region intersects {@code region}
     */
    boolean intersects(CellRangeAddress region) {
        if (anyIntersects(tallRegions, region)) {
            return true;
        }
        for (int block = firstBlock(region); block <= lastBlock(region); block++) {
            if (anyIntersects(rowBlocks.getOrDefault(block, Collections.emptyList()), region)) {
                return true;
            }
        }
        return false;
    }

    private static boolean anyIntersects(List<CellRangeAddress> regions, CellRangeAddress candidate) {
        for (CellRangeAddress region : regions) {
            if (region.intersects(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isTall(CellRangeAddress region) {
        return lastBlock(region) - firstBlock(region) >= MAX_BLOCKS_PER_REGION;
    }

    private static int firstBlock(CellRangeAddress region) {
        return region.getFirstRow() >> ROW_BLOCK_SHIFT;
    }

    private static int lastBlock(CellRangeAddress region) {
        return region.getLastRow() >> ROW_BLOCK_SHIFT;
    }
}
