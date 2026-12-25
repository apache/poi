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

import java.util.Iterator;
import java.util.NoSuchElementException;

import org.apache.poi.ss.usermodel.CellRange;
import org.apache.poi.ss.util.CellRangeAddress;

/**
 * The cells of a range of a sheet. A cell of the range that the sheet doesn't have is created when
 * it is asked for, not before, so that a range far larger than the cells of the sheet costs nothing
 * until its cells are used.
 */
final class XSSFSheetCellRange implements CellRange<XSSFCell> {
    private final XSSFSheet sheet;
    private final CellRangeAddress range;
    private final int height;
    private final int width;

    XSSFSheetCellRange(XSSFSheet sheet, CellRangeAddress range) {
        this.sheet = sheet;
        this.range = range.copy();
        this.height = range.getLastRow() - range.getFirstRow() + 1;
        this.width = range.getLastColumn() - range.getFirstColumn() + 1;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    /**
     * @return the number of cells, {@link Integer#MAX_VALUE} if the range has more
     */
    @Override
    public int size() {
        return (int) Math.min(Integer.MAX_VALUE, cellCount());
    }

    private long cellCount() {
        return (long) height * width;
    }

    @Override
    public String getReferenceText() {
        return range.formatAsString();
    }

    @Override
    public XSSFCell getTopLeftCell() {
        return getCell(0, 0);
    }

    @Override
    public XSSFCell getCell(int relativeRowIndex, int relativeColumnIndex) {
        if (relativeRowIndex < 0 || relativeRowIndex >= height) {
            throw new ArrayIndexOutOfBoundsException("Specified row " + relativeRowIndex
                    + " is outside the allowable range (0.." + (height - 1) + ").");
        }
        if (relativeColumnIndex < 0 || relativeColumnIndex >= width) {
            throw new ArrayIndexOutOfBoundsException("Specified column " + relativeColumnIndex
                    + " is outside the allowable range (0.." + (width - 1) + ").");
        }
        int rowIndex = range.getFirstRow() + relativeRowIndex;
        int columnIndex = range.getFirstColumn() + relativeColumnIndex;
        XSSFRow row = sheet.getRow(rowIndex);
        if (row == null) {
            row = sheet.createRow(rowIndex);
        }
        XSSFCell cell = row.getCell(columnIndex);
        if (cell == null) {
            cell = row.createCell(columnIndex);
        }
        return cell;
    }

    /**
     * @throws ArithmeticException if the range has more cells than an array can hold
     */
    @Override
    public XSSFCell[] getFlattenedCells() {
        XSSFCell[] cells = new XSSFCell[Math.toIntExact(cellCount())];
        int i = 0;
        for (XSSFCell cell : this) {
            cells[i++] = cell;
        }
        return cells;
    }

    @Override
    public XSSFCell[][] getCells() {
        XSSFCell[][] cells = new XSSFCell[height][width];
        for (int r = 0; r < height; r++) {
            for (int c = 0; c < width; c++) {
                cells[r][c] = getCell(r, c);
            }
        }
        return cells;
    }

    /**
     * @return the cells row by row
     */
    @Override
    public Iterator<XSSFCell> iterator() {
        return new Iterator<>() {
            private int row;
            private int column;

            @Override
            public boolean hasNext() {
                return row < height && column < width;
            }

            @Override
            public XSSFCell next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                XSSFCell cell = getCell(row, column);
                if (++column == width) {
                    column = 0;
                    row++;
                }
                return cell;
            }
        };
    }
}
