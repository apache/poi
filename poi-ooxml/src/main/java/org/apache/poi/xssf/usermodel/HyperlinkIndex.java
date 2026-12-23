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

import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.ss.util.CellRangeAddress;

/**
 * The hyperlinks of a sheet by row, so that finding the hyperlink of a cell doesn't need to check every
 * hyperlink in the sheet. Hyperlinks spanning many rows are kept in one separate list instead, so that
 * a hyperlink on a whole column doesn't cost an entry per row.
 * <p>
 * It is never updated: the sheet drops it when a hyperlink is added, removed or assigned to other cells.
 */
final class HyperlinkIndex {
    private static final int MAX_ROWS_PER_LINK = 64;

    /** @param position the position in the list of the sheet, as the first hyperlink of a cell is used */
    private record Entry(int position, CellRangeAddress range, XSSFHyperlink link) {
    }

    // final and filled by the constructor, so that threads reading the same sheet never see a partial index
    private final Map<Integer, List<Entry>> rows = new HashMap<>();
    private final List<Entry> tallLinks = new ArrayList<>();

    private HyperlinkIndex(List<XSSFHyperlink> links) {
        for (int i = 0; i < links.size(); i++) {
            XSSFHyperlink link = links.get(i);
            CellRangeAddress range = link.getCellRange();
            Entry entry = new Entry(i, range, link);
            if (range.getLastRow() - range.getFirstRow() >= MAX_ROWS_PER_LINK) {
                tallLinks.add(entry);
                continue;
            }
            for (int row = range.getFirstRow(); row <= range.getLastRow(); row++) {
                rows.computeIfAbsent(row, k -> new ArrayList<>(1)).add(entry);
            }
        }
    }

    /**
     * @return the index, or {@code null} if the cells of a hyperlink could change without {@code sheet}
     *  noticing, or if they can't be read
     */
    static HyperlinkIndex create(XSSFSheet sheet, List<XSSFHyperlink> links) {
        for (XSSFHyperlink link : links) {
            if (!link.reportsCellChangesTo(sheet)) {
                return null;
            }
        }
        try {
            return new HyperlinkIndex(links);
        } catch (RuntimeException e) {
            // a reference that is invalid or whose XML is gone only matters to lookups that get to it
            return null;
        }
    }

    /**
     * @return the first hyperlink in the list of the sheet that covers {@code address}, or {@code null}
     */
    XSSFHyperlink find(CellAddress address) {
        Entry inRow = findFirst(rows.getOrDefault(address.getRow(), Collections.emptyList()), address);
        Entry tall = findFirst(tallLinks, address);
        Entry first = inRow == null || (tall != null && tall.position < inRow.position) ? tall : inRow;
        return first == null ? null : first.link;
    }

    private static Entry findFirst(List<Entry> entries, CellAddress address) {
        for (Entry entry : entries) {
            if (entry.range.isInRange(address.getRow(), address.getColumn())) {
                return entry;
            }
        }
        return null;
    }
}
