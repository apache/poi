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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Iterator;

import org.apache.poi.ss.usermodel.BaseTestSheetUpdateArrayFormulas;
import org.apache.poi.ss.usermodel.CellRange;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.XSSFITestDataProvider;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCell;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCellFormula;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellFormulaType;

/**
 * Test array formulas in XSSF
 */
public final class TestXSSFSheetUpdateArrayFormulas extends BaseTestSheetUpdateArrayFormulas {

    public TestXSSFSheetUpdateArrayFormulas() {
        super(XSSFITestDataProvider.instance);
    }

    // Test methods common with HSSF are in superclass
    // Local methods here test XSSF-specific details of updating array formulas
    @Test
    void testXSSFSetArrayFormula_singleCell() throws IOException {
        CellRange<XSSFCell> cells;

        XSSFWorkbook workbook = new XSSFWorkbook();
        XSSFSheet sheet = workbook.createSheet();

        // 1. single-cell array formula
        String formula1 = "123";
        CellRangeAddress range = CellRangeAddress.valueOf("C3:C3");
        cells = sheet.setArrayFormula(formula1, range);
        assertEquals(1, cells.size());

        // check getFirstCell...
        XSSFCell firstCell = cells.getTopLeftCell();
        assertSame(firstCell, sheet.getFirstCellInArrayFormula(firstCell));
        //retrieve the range and check it is the same
        assertEquals(range.formatAsString(), firstCell.getArrayFormulaRange().formatAsString());
        confirmArrayFormulaCell(firstCell, "C3", formula1, "C3");

        workbook.close();
    }

    @Test
    void testXSSFSetArrayFormula_multiCell() throws IOException {
        CellRange<XSSFCell> cells;

        String formula2 = "456";
        XSSFWorkbook workbook = new XSSFWorkbook();
        XSSFSheet sheet = workbook.createSheet();

        CellRangeAddress range = CellRangeAddress.valueOf("C4:C6");
        cells = sheet.setArrayFormula(formula2, range);
        assertEquals(3, cells.size());

        // sheet.setArrayFormula creates rows and cells for the designated range
        /*
         * From the spec:
         * For a multi-cell formula, the c elements for all cells except the top-left
         * cell in that range shall not have an f element;
         */
        // Check that each cell exists and that the formula text is set correctly on the first cell
        XSSFCell firstCell = cells.getTopLeftCell();
        confirmArrayFormulaCell(firstCell, "C4", formula2, "C4:C6");
        confirmArrayFormulaCell(cells.getCell(1, 0), "C5");
        confirmArrayFormulaCell(cells.getCell(2, 0), "C6");

        assertSame(firstCell, sheet.getFirstCellInArrayFormula(firstCell));
        workbook.close();
    }

    @Test
    void testManyArrayFormulas() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet();
            // one 2-row array formula per pair of rows in column B, plus a tall one in column D
            for (int row = 0; row < 1000; row += 2) {
                sheet.setArrayFormula("1", new CellRangeAddress(row, row + 1, 1, 1));
            }
            sheet.setArrayFormula("2", CellRangeAddress.valueOf("D1:D1000"));

            try (XSSFWorkbook read = XSSFTestDataSamples.writeOutAndReadBack(workbook)) {
                XSSFSheet readSheet = read.getSheetAt(0);
                for (int row = 0; row < 1000; row++) {
                    XSSFCell cell = readSheet.getRow(row).getCell(1);
                    assertTrue(cell.isPartOfArrayFormulaGroup());
                    int firstRow = row - row % 2;
                    assertEquals(new CellRangeAddress(firstRow, firstRow + 1, 1, 1), cell.getArrayFormulaRange());
                    assertEquals("D1:D1000", readSheet.getRow(row).getCell(3).getArrayFormulaRange().formatAsString());
                }
                assertFalse(readSheet.getRow(500).createCell(2).isPartOfArrayFormulaGroup());

                readSheet.removeArrayFormula(readSheet.getRow(501).getCell(1));
                assertFalse(readSheet.getRow(500).getCell(1).isPartOfArrayFormulaGroup());
                assertFalse(readSheet.getRow(501).getCell(1).isPartOfArrayFormulaGroup());
                assertTrue(readSheet.getRow(502).getCell(1).isPartOfArrayFormulaGroup());
                assertTrue(readSheet.getRow(501).getCell(3).isPartOfArrayFormulaGroup());
            }
        }
    }

    @Test
    @Timeout(60)
    void testArrayFormulasWithTallRangesInFile() throws IOException {
        // the range of an array formula is read as the file has it, also if it goes down the whole
        // column or beyond the rows of a sheet
        String[] lastRows = {"1048576", "20000000", "2147483647"};
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet();
            for (int row = 0; row < 30; row++) {
                for (int col = 0; col < 100; col++) {
                    sheet.setArrayFormula("1", new CellRangeAddress(row, row, col, col));
                    String ref = new CellRangeAddress(row, row, col, col).formatAsString();
                    sheet.getRow(row).getCell(col).getCTCell().getF().setRef(ref + ":" + ref.replaceAll("\\d+", lastRows[row % 3]));
                }
            }

            try (XSSFWorkbook read = XSSFTestDataSamples.writeOutAndReadBack(workbook)) {
                XSSFSheet readSheet = read.getSheetAt(0);
                for (int row = 0; row < 30; row++) {
                    for (int col = 0; col < 100; col++) {
                        XSSFCell cell = readSheet.getRow(row).getCell(col);
                        assertTrue(cell.isPartOfArrayFormulaGroup());
                        // the range of row 0 holds the cells below it, so it is the one found
                        assertSame(readSheet.getRow(0).getCell(col), readSheet.getFirstCellInArrayFormula(cell));
                        assertEquals("1", cell.getCellFormula());
                    }
                }
                assertFalse(readSheet.getRow(0).createCell(100).isPartOfArrayFormulaGroup());
                assertTrue(readSheet.createRow(5000).createCell(0).isPartOfArrayFormulaGroup());
            }
        }
    }

    @Test
    @Timeout(60)
    void testRemoveArrayFormulaWithRangeLargerThanSheetInFile() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet();
            sheet.setArrayFormula("1", CellRangeAddress.valueOf("A1"));
            sheet.getRow(0).createCell(2).setCellValue("in the first row");
            sheet.createRow(3).createCell(1).setCellValue(5);
            sheet.createRow(20).createCell(16383).setCellValue(true);
            // the range of an array formula is read as the file has it
            sheet.getRow(0).getCell(0).getCTCell().getF().setRef("A1:XFD1048576");

            try (XSSFWorkbook read = XSSFTestDataSamples.writeOutAndReadBack(workbook)) {
                XSSFSheet readSheet = read.getSheetAt(0);
                XSSFCell b4 = readSheet.getRow(3).getCell(1);
                assertTrue(b4.isPartOfArrayFormulaGroup());

                CellRange<XSSFCell> removed = readSheet.removeArrayFormula(b4);

                assertEquals("A1:XFD1048576", removed.getReferenceText());
                assertEquals(1048576, removed.getHeight());
                assertEquals(16384, removed.getWidth());
                assertEquals(Integer.MAX_VALUE, removed.size());
                // the cells that the sheet has are blank now and no others were created
                assertEquals(3, readSheet.getPhysicalNumberOfRows());
                assertEquals(2, readSheet.getRow(0).getPhysicalNumberOfCells());
                assertEquals(1, readSheet.getRow(3).getPhysicalNumberOfCells());
                assertEquals(1, readSheet.getRow(20).getPhysicalNumberOfCells());
                for (XSSFCell cell : new XSSFCell[]{readSheet.getRow(0).getCell(0), readSheet.getRow(0).getCell(2),
                        b4, readSheet.getRow(20).getCell(16383)}) {
                    assertEquals(CellType.BLANK, cell.getCellType());
                    assertFalse(cell.isPartOfArrayFormulaGroup());
                    assertFalse(cell.getCTCell().isSetF());
                }

                // the returned range gives the cells of the sheet, and creates one that is asked for
                assertSame(readSheet.getRow(0).getCell(0), removed.getTopLeftCell());
                assertSame(b4, removed.getCell(3, 1));
                assertSame(readSheet.getRow(20).getCell(16383), removed.getCell(20, 16383));
                Iterator<XSSFCell> iterator = removed.iterator();
                assertSame(readSheet.getRow(0).getCell(0), iterator.next());
                assertNull(readSheet.getRow(0).getCell(1));
                XSSFCell b1 = iterator.next();
                assertSame(readSheet.getRow(0).getCell(1), b1);
                assertEquals(CellType.BLANK, b1.getCellType());
                assertSame(readSheet.getRow(0).getCell(2), iterator.next());
                assertNull(readSheet.getRow(1048575));
                XSSFCell last = removed.getCell(1048575, 16383);
                assertSame(readSheet.getRow(1048575).getCell(16383), last);
                assertThrows(ArrayIndexOutOfBoundsException.class, () -> removed.getCell(1048576, 0));
                assertThrows(ArrayIndexOutOfBoundsException.class, () -> removed.getCell(0, 16384));
                assertThrows(ArrayIndexOutOfBoundsException.class, () -> removed.getCell(-1, 0));
                assertThrows(ArithmeticException.class, removed::getFlattenedCells);

                assertThrows(IllegalArgumentException.class, () -> readSheet.removeArrayFormula(b4));
                try (XSSFWorkbook readAgain = XSSFTestDataSamples.writeOutAndReadBack(read)) {
                    XSSFCell a1 = readAgain.getSheetAt(0).getRow(0).getCell(0);
                    assertFalse(a1.isPartOfArrayFormulaGroup());
                    assertEquals(CellType.BLANK, a1.getCellType());
                }
            }
        }
    }

    @Test
    void testRemoveArrayFormulaReturnsCellsOfRange() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            XSSFSheet sheet = workbook.createSheet();
            // a file with the range D2:E4 that doesn't have the cell E3 of it
            sheet.setArrayFormula("A1:B3*2", CellRangeAddress.valueOf("D2"));
            sheet.getRow(1).createCell(4).setCellValue(1);
            sheet.createRow(2).createCell(3).setCellValue(2);
            sheet.createRow(3).createCell(3).setCellValue(3);
            sheet.getRow(3).createCell(4).setCellValue(4);
            sheet.getRow(1).getCell(3).getCTCell().getF().setRef("D2:E4");

            try (XSSFWorkbook read = XSSFTestDataSamples.writeOutAndReadBack(workbook)) {
                XSSFSheet readSheet = read.getSheetAt(0);
                assertNull(readSheet.getRow(2).getCell(4));

                CellRange<XSSFCell> removed = readSheet.removeArrayFormula(readSheet.getRow(3).getCell(3));

                assertEquals("D2:E4", removed.getReferenceText());
                assertEquals(3, removed.getHeight());
                assertEquals(2, removed.getWidth());
                assertEquals(6, removed.size());
                assertNull(readSheet.getRow(2).getCell(4));

                XSSFCell[] flattened = removed.getFlattenedCells();
                XSSFCell[][] cells = removed.getCells();
                assertEquals(6, flattened.length);
                assertEquals(3, cells.length);
                int i = 0;
                for (XSSFCell cell : removed) {
                    int row = 1 + i / 2;
                    int column = 3 + i % 2;
                    assertSame(readSheet.getRow(row).getCell(column), cell);
                    assertSame(cell, flattened[i]);
                    assertSame(cell, cells[i / 2][i % 2]);
                    assertSame(cell, removed.getCell(i / 2, i % 2));
                    assertEquals(CellType.BLANK, cell.getCellType());
                    assertFalse(cell.isPartOfArrayFormulaGroup());
                    i++;
                }
                assertEquals(6, i);
                assertSame(readSheet.getRow(1).getCell(3), removed.getTopLeftCell());
                assertNotNull(readSheet.getRow(2).getCell(4));
            }
        }
    }

    private static void confirmArrayFormulaCell(XSSFCell c, String cellRef) {
        confirmArrayFormulaCell(c, cellRef, null, null);
    }
    private static void confirmArrayFormulaCell(XSSFCell c, String cellRef, String formulaText, String arrayRangeRef) {
        assertNotNull(c, "Cell should not be null.");
        CTCell ctCell = c.getCTCell();
        assertEquals(cellRef, ctCell.getR());
        if (formulaText == null) {
            assertFalse(ctCell.isSetF());
            assertNull(ctCell.getF());
        } else {
            CTCellFormula f = ctCell.getF();
            assertEquals(arrayRangeRef, f.getRef());
            assertEquals(formulaText, f.getStringValue());
            assertEquals(STCellFormulaType.ARRAY, f.getT());
        }
    }

}
