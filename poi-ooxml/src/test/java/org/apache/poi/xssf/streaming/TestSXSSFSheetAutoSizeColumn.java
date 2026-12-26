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
package org.apache.poi.xssf.streaming;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.util.Collections;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.SheetUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;


/**
 * Tests the auto-sizing behaviour of {@link SXSSFSheet} when not all
 * rows fit into the memory window size etc.
 *
 * see Bug #57450 which reported the original misbehaviour
 */
class TestSXSSFSheetAutoSizeColumn {

    private static final String SHORT_CELL_VALUE = "Ben";
    private static final String LONG_CELL_VALUE = "B Be Ben Beni Benif Benify Benif Beni Ben Be B";

    // Approximate threshold to decide whether test is PASS or FAIL:
    //  shortCellValue ends up with approx column width 1_000 (on my machine),
    //  longCellValue ends up with approx. column width 10_000 (on my machine)
    //  so shortCellValue can be expected to be < 5000 for all fonts
    //  and longCellValue can be expected to be > 5000 for all fonts
    private static final int COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG = 4000;
    private static final int MAX_COLUMN_WIDTH = 255*256;

    private static final SortedSet<Integer> columns;
    static {
        SortedSet<Integer>_columns = new TreeSet<>();
        _columns.add(0);
        _columns.add(1);
        _columns.add(3);
        columns = Collections.unmodifiableSortedSet(_columns);
    }


    private SXSSFSheet sheet;
    private SXSSFWorkbook workbook;

    public static Stream<Arguments> data() {
        return Stream.of(Arguments.of(false), Arguments.of(true));
    }

    @AfterEach
    void tearDownSheetAndWorkbook() throws IOException {
        if (sheet != null) {
            sheet.dispose();
        }
        if (workbook != null) {
            workbook.close();
        }
    }

    @ParameterizedTest
    @MethodSource("data")
    void test_EmptySheet_NoException(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        for (int i = 0; i < 10; i++) {
            int i2 = i;
            assertDoesNotThrow(() -> sheet.autoSizeColumn(i2, useMergedCells));
        }
    }

    @ParameterizedTest
    @MethodSource("data")
    void test_WindowSizeDefault_AllRowsFitIntoWindowSize(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        final Cell cellRow0 = createRowWithCellValues(sheet, 0, LONG_CELL_VALUE);

        assumeRequiredFontsAreInstalled(workbook, cellRow0);

        createRowWithCellValues(sheet, 1, SHORT_CELL_VALUE);

        sheet.autoSizeColumn(0, useMergedCells);

        assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(0), COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG, MAX_COLUMN_WIDTH);
    }

    @ParameterizedTest
    @MethodSource("data")
    void test_WindowSizeEqualsOne_ConsiderFlushedRows(boolean useMergedCells) {
        workbook = new SXSSFWorkbook(null, 1); // Window size 1 so only last row will be in memory
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        final Cell cellRow0 = createRowWithCellValues(sheet, 0, LONG_CELL_VALUE);

        assumeRequiredFontsAreInstalled(workbook, cellRow0);

        createRowWithCellValues(sheet, 1, SHORT_CELL_VALUE);

        sheet.autoSizeColumn(0, useMergedCells);

        assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(0), COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG, MAX_COLUMN_WIDTH);
    }

    @ParameterizedTest
    @MethodSource("data")
    void test_WindowSizeEqualsOne_lastRowIsNotWidest(boolean useMergedCells) {
        workbook = new SXSSFWorkbook(null, 1); // Window size 1 so only last row will be in memory
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        final Cell cellRow0 = createRowWithCellValues(sheet, 0, LONG_CELL_VALUE);

        assumeRequiredFontsAreInstalled(workbook, cellRow0);

        createRowWithCellValues(sheet, 1, SHORT_CELL_VALUE);

        sheet.autoSizeColumn(0, useMergedCells);

        assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(0), COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG, MAX_COLUMN_WIDTH);
    }

    @ParameterizedTest
    @MethodSource("data")
    void test_WindowSizeEqualsOne_lastRowIsWidest(boolean useMergedCells) {
        workbook = new SXSSFWorkbook(null, 1); // Window size 1 so only last row will be in memory
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        final Cell cellRow0 = createRowWithCellValues(sheet, 0, SHORT_CELL_VALUE);

        assumeRequiredFontsAreInstalled(workbook, cellRow0);

        createRowWithCellValues(sheet, 1, LONG_CELL_VALUE);

        sheet.autoSizeColumn(0, useMergedCells);

        assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(0), COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG, MAX_COLUMN_WIDTH);
    }

    // fails only for useMergedCell=true
    @ParameterizedTest
    @MethodSource("data")
    void test_WindowSizeEqualsOne_flushedRowHasMergedCell(boolean useMergedCells) {
        workbook = new SXSSFWorkbook(null, 1); // Window size 1 so only last row will be in memory
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        Cell a1 = createRowWithCellValues(sheet, 0, LONG_CELL_VALUE);

        assumeRequiredFontsAreInstalled(workbook, a1);
        assertEquals(0, sheet.addMergedRegion(CellRangeAddress.valueOf("A1:B1")));

        createRowWithCellValues(sheet, 1, SHORT_CELL_VALUE, SHORT_CELL_VALUE);

        /*
         *    A      B
         * 1 LONGMERGED
         * 2 SHORT SHORT
         */

        sheet.autoSizeColumn(0, useMergedCells);
        sheet.autoSizeColumn(1, useMergedCells);

        if (useMergedCells) {
            // Excel and LibreOffice behavior: ignore merged cells for auto-sizing.
            // POI behavior: evenly distribute the column width among the merged columns.
            //               each column must be auto-sized in order for the column widths
            //               to add up to the best fit width.
            final int colspan = 2;
            final int expectedWidth = (10000 + 1000)/colspan; //average of 1_000 and 10_000
            final int minExpectedWidth = expectedWidth / 2;
            final int maxExpectedWidth = expectedWidth * 3 / 2;
            assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(0), minExpectedWidth, maxExpectedWidth); //short
        } else {
            assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(0), 950, MAX_COLUMN_WIDTH); //long
        }
        assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(1), 0, COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG); //short
    }

    @ParameterizedTest
    @MethodSource("data")
    void autoSizeColumn_trackColumnForAutoSizing(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();
        sheet.trackColumnForAutoSizing(0);

        SortedSet<Integer> expected = new TreeSet<>();
        expected.add(0);
        assertEquals(expected, sheet.getTrackedColumnsForAutoSizing());

        sheet.autoSizeColumn(0, useMergedCells);
        assertThrows(IllegalStateException.class, () -> sheet.autoSizeColumn(1, useMergedCells),
            "Should not be able to auto-size an untracked column");
    }

    @ParameterizedTest
    @MethodSource("data")
    void autoSizeColumn_trackColumnsForAutoSizing(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();

        sheet.trackColumnsForAutoSizing(columns);
        SortedSet<Integer> sorted = new TreeSet<>(columns);
        assertEquals(sorted, sheet.getTrackedColumnsForAutoSizing());

        sheet.autoSizeColumn(sorted.first(), useMergedCells);
        assumeFalse(columns.contains(5));

        assertThrows(IllegalStateException.class, () -> sheet.autoSizeColumn(5, useMergedCells),
            "Should not be able to auto-size an untracked column");
    }

    @ParameterizedTest
    @MethodSource("data")
    void autoSizeColumn_untrackColumnForAutoSizing(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();

        sheet.trackColumnsForAutoSizing(columns);
        sheet.untrackColumnForAutoSizing(columns.first());

        assumeTrue(sheet.getTrackedColumnsForAutoSizing().contains(columns.last()));
        sheet.autoSizeColumn(columns.last(), useMergedCells);
        assumeFalse(sheet.getTrackedColumnsForAutoSizing().contains(columns.first()));

        assertThrows(IllegalStateException.class, () -> sheet.autoSizeColumn(columns.first(), useMergedCells),
            "Should not be able to auto-size an untracked column");
    }

    @ParameterizedTest
    @MethodSource("data")
    void autoSizeColumn_untrackColumnsForAutoSizing(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();

        sheet.trackColumnForAutoSizing(15);
        sheet.trackColumnsForAutoSizing(columns);
        sheet.untrackColumnsForAutoSizing(columns);

        assumeTrue(sheet.getTrackedColumnsForAutoSizing().contains(15));
        sheet.autoSizeColumn(15, useMergedCells);
        assumeFalse(sheet.getTrackedColumnsForAutoSizing().contains(columns.first()));

        assertThrows(IllegalStateException.class, () -> sheet.autoSizeColumn(columns.first(), useMergedCells),
            "Should not be able to auto-size an untracked column");
    }

    @Test
    void autoSizeColumn_isColumnTrackedForAutoSizing() {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();

        sheet.trackColumnsForAutoSizing(columns);
        for (int column : columns) {
            assertTrue(sheet.isColumnTrackedForAutoSizing(column));

            assumeFalse(columns.contains(column+10));
            assertFalse(sheet.isColumnTrackedForAutoSizing(column+10));
        }
    }

    @ParameterizedTest
    @MethodSource("data")
    void autoSizeColumn_trackAllColumns(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();

        sheet.trackAllColumnsForAutoSizing();
        sheet.autoSizeColumn(0, useMergedCells);

        sheet.untrackAllColumnsForAutoSizing();
        assertThrows(IllegalStateException.class, () -> sheet.autoSizeColumn(0, useMergedCells),
            "Should not be able to auto-size an implicitly untracked column");
    }

    @ParameterizedTest
    @MethodSource("data")
    void autoSizeColumn_trackAllColumns_explicitUntrackColumn(boolean useMergedCells) {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();

        sheet.trackColumnsForAutoSizing(columns);
        sheet.trackAllColumnsForAutoSizing();

        boolean untracked = sheet.untrackColumnForAutoSizing(0);
        assertTrue(untracked);
        assertThrows(IllegalStateException.class, () -> sheet.autoSizeColumn(0, useMergedCells),
            "Should not be able to auto-size an explicitly untracked column");
    }


    @ParameterizedTest
    @MethodSource("data")
    void test_MergedRegionsAddedAndRemovedWhileRowsAreFlushed(boolean useMergedCells) throws IOException {
        workbook = new SXSSFWorkbook(2); // Window size 2 so that most rows are measured when they are flushed
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        try (XSSFWorkbook xssfWorkbook = new XSSFWorkbook()) {
            final Sheet xssfSheet = xssfWorkbook.createSheet();
            for (Sheet sh : new Sheet[]{sheet, xssfSheet}) {
                // the regions for some rows are known long before the rows are created
                sh.addMergedRegion(CellRangeAddress.valueOf("B21:C21"));
                sh.addMergedRegion(CellRangeAddress.valueOf("A19:A20"));
                for (int i = 0; i < 24; i++) {
                    final Cell cell = createRowWithCellValues(sh, i, "row" + i, SHORT_CELL_VALUE, SHORT_CELL_VALUE);
                    if (i == 0) {
                        assumeRequiredFontsAreInstalled(sh.getWorkbook(), cell);
                    } else if (i == 10) {
                        cell.setCellValue(LONG_CELL_VALUE + LONG_CELL_VALUE + LONG_CELL_VALUE);
                        sh.addMergedRegion(CellRangeAddress.valueOf("A11:B11"));
                    } else if (i == 18) {
                        // not merged anymore, so that the cell in A19 is measured in any case
                        cell.setCellValue(SHORT_CELL_VALUE + LONG_CELL_VALUE);
                        sh.removeMergedRegion(1);
                        sh.addMergedRegionUnsafe(CellRangeAddress.valueOf("B19:C19"));
                        cell.getRow().getCell(1).setCellValue(LONG_CELL_VALUE);
                    } else if (i == 20) {
                        cell.getRow().getCell(1).setCellValue(LONG_CELL_VALUE + LONG_CELL_VALUE + LONG_CELL_VALUE);
                    }
                }
            }

            for (int column = 0; column < 3; column++) {
                sheet.autoSizeColumn(column, useMergedCells);
                xssfSheet.autoSizeColumn(column, useMergedCells);
                assertEquals(xssfSheet.getColumnWidth(column), sheet.getColumnWidth(column), "column " + column);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("data")
    void test_RowWithoutFirstCellOfMergedRegion(boolean useMergedCells) throws IOException {
        workbook = new SXSSFWorkbook();
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        final Cell a1 = createRowWithCellValues(sheet, 0, LONG_CELL_VALUE, SHORT_CELL_VALUE, SHORT_CELL_VALUE);
        assumeRequiredFontsAreInstalled(workbook, a1);
        // the row has a cell in the merged region, but none in the first column of the region
        sheet.createRow(1).createCell(2).setCellValue(LONG_CELL_VALUE + LONG_CELL_VALUE);
        sheet.addMergedRegion(CellRangeAddress.valueOf("B2:D2"));

        // the widths of rows are measured when they are flushed
        sheet.flushRows();

        sheet.autoSizeColumn(0, useMergedCells);
        sheet.autoSizeColumn(2, useMergedCells);
        assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(0), COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG, MAX_COLUMN_WIDTH);
        // the text in C2 doesn't count, with or without merged cells
        assertColumnWidthStrictlyWithinRange(sheet.getColumnWidth(2), 0, COLUMN_WIDTH_THRESHOLD_BETWEEN_SHORT_AND_LONG);
    }

    @ParameterizedTest
    @MethodSource("data")
    void test_MergedRegionsOfXSSFSheetChangedWhileRowsAreFlushed(boolean useMergedCells) throws IOException {
        workbook = new SXSSFWorkbook(1); // Window size 1 so that a row is measured when the next one is created
        sheet = workbook.createSheet();
        sheet.trackAllColumnsForAutoSizing();

        try (XSSFWorkbook xssfWorkbook = new XSSFWorkbook()) {
            final Sheet xssfSheet = xssfWorkbook.createSheet();
            // the sheets and, for each of them, the sheet that regions are added to and removed from directly
            final Sheet[][] sheets = {{sheet, workbook.getXSSFWorkbook().getSheetAt(0)}, {xssfSheet, xssfSheet}};
            for (Sheet[] sh : sheets) {
                final Sheet rows = sh[0];
                final Sheet direct = sh[1];
                assumeRequiredFontsAreInstalled(rows.getWorkbook(),
                        createRowWithCellValues(rows, 0, SHORT_CELL_VALUE, SHORT_CELL_VALUE, SHORT_CELL_VALUE));
                createRowWithCellValues(rows, 1, SHORT_CELL_VALUE);

                // a region is added directly, after the regions were read for the first row
                direct.addMergedRegion(CellRangeAddress.valueOf("A3:B3"));
                createRowWithCellValues(rows, 2, LONG_CELL_VALUE, SHORT_CELL_VALUE, SHORT_CELL_VALUE);
                createRowWithCellValues(rows, 3, SHORT_CELL_VALUE);

                // a region is added directly and then another one to the sheet, before a row is flushed
                direct.addMergedRegion(CellRangeAddress.valueOf("B5:C5"));
                rows.addMergedRegion(CellRangeAddress.valueOf("A6:B6"));
                createRowWithCellValues(rows, 4, SHORT_CELL_VALUE, LONG_CELL_VALUE + LONG_CELL_VALUE);
                createRowWithCellValues(rows, 5, LONG_CELL_VALUE + LONG_CELL_VALUE + LONG_CELL_VALUE);

                // a region is removed directly, so that the long text in A8 counts
                rows.addMergedRegion(CellRangeAddress.valueOf("A8:B8"));
                createRowWithCellValues(rows, 6, SHORT_CELL_VALUE);
                assertEquals(CellRangeAddress.valueOf("A8:B8"), direct.getMergedRegion(3));
                direct.removeMergedRegion(3);
                createRowWithCellValues(rows, 7, LONG_CELL_VALUE + LONG_CELL_VALUE, SHORT_CELL_VALUE);

                // one is removed and one is added directly, the number of regions is the same as before
                direct.removeMergedRegion(0);
                direct.addMergedRegion(CellRangeAddress.valueOf("B10:C10"));
                createRowWithCellValues(rows, 8, SHORT_CELL_VALUE);
                createRowWithCellValues(rows, 9, SHORT_CELL_VALUE, LONG_CELL_VALUE + LONG_CELL_VALUE + LONG_CELL_VALUE);
                createRowWithCellValues(rows, 10, SHORT_CELL_VALUE);
            }
            assertEquals(xssfSheet.getMergedRegions(), sheet.getMergedRegions());

            for (int column = 0; column < 3; column++) {
                sheet.autoSizeColumn(column, useMergedCells);
                xssfSheet.autoSizeColumn(column, useMergedCells);
                assertEquals(xssfSheet.getColumnWidth(column), sheet.getColumnWidth(column), "column " + column);
            }
        }
    }

    private static void assumeRequiredFontsAreInstalled(final Workbook workbook, final Cell cell) {
        // autoSize will fail if required fonts are not installed, skip this test then
        Font font = workbook.getFontAt(cell.getCellStyle().getFontIndex());
        assumeTrue(SheetUtil.canComputeColumnWidth(font),
            "Cannot verify autoSizeColumn() because the necessary Fonts are not installed on this machine: " + font);
    }

    private static Cell createRowWithCellValues(final Sheet sheet, final int rowNumber, final String... cellValues) {
        Row row = sheet.createRow(rowNumber);
        int cellIndex = 0;
        Cell firstCell = null;
        for (final String cellValue : cellValues) {
            Cell cell = row.createCell(cellIndex++);
            if (firstCell == null) {
                firstCell = cell;
            }
            cell.setCellValue(cellValue);
        }
        return firstCell;
    }

    private static void assertColumnWidthStrictlyWithinRange(final int actualColumnWidth, final int lowerBoundExclusive, final int upperBoundExclusive) {
        assertTrue(actualColumnWidth > lowerBoundExclusive,
            "Expected a column width greater than " + lowerBoundExclusive + " but found " + actualColumnWidth);
        assertTrue(actualColumnWidth < upperBoundExclusive,
            "Expected column width less than " + upperBoundExclusive + " but found " + actualColumnWidth);
    }

}
