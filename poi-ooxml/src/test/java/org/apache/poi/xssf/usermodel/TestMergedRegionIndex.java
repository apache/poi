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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTMergeCell;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorksheet;

final class TestMergedRegionIndex {

    private static CellRangeAddress range(String ref) {
        return CellRangeAddress.valueOf(ref);
    }

    @Test
    void findsOverlapInAnyRowBlock() {
        MergedRegionIndex index = new MergedRegionIndex();
        index.add(range("B51:C301"));

        assertTrue(index.intersects(range("A1:B51")));
        assertTrue(index.intersects(range("C200:D200")));
        assertTrue(index.intersects(range("C301:C400")));
        assertFalse(index.intersects(range("A1:Z50")), "rows above, partly in the same block");
        assertFalse(index.intersects(range("A302:Z400")), "rows below, partly in the same block");
        assertFalse(index.intersects(range("D51:D301")), "column next to it");
    }

    @Test
    void findsOverlapWithWholeColumns() {
        MergedRegionIndex index = new MergedRegionIndex();
        index.add(range("B1:C1048576"));
        index.add(range("E5:F5"));

        assertTrue(index.intersects(range("A900000:B900000")));
        assertTrue(index.intersects(range("F1:G1048576")));
        assertFalse(index.intersects(range("G1:H1048576")));

        index.remove(range("B1:C1048576"));
        assertFalse(index.intersects(range("A900000:B900000")));
    }

    @Test
    void removeForgetsOneOfEqualRegions() {
        MergedRegionIndex index = new MergedRegionIndex();
        index.add(range("A1:B100"));
        index.add(range("A1:B100"));

        index.remove(range("A1:B100"));
        assertTrue(index.intersects(range("B80:C80")));
        index.remove(range("A1:B100"));
        assertFalse(index.intersects(range("B80:C80")));
    }

    @Test
    void laterChangesToAddedRegionAreIgnored() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            CellRangeAddress region = range("A1:B2");
            sheet.addMergedRegion(region);
            region.setLastRow(500);
            region.setFirstRow(400);

            assertAddMatchesScan(sheet, range("B2:C3"));
            assertAddMatchesScan(sheet, range("A450:B450"));
        }
    }

    /** Such a region used to be written to the sheet, after which the merged regions could not be read. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void invertedRegionIsRejectedBeforeTheSheetIsChanged(boolean getBeanFirst) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            if (getBeanFirst) {
                sheet.getCTWorksheet();
            }
            sheet.addMergedRegion(range("X1:Y1"));

            // inverted rows and columns, so that the number of cells is positive
            CellRangeAddress inverted = range("A1:B1");
            inverted.setFirstRow(200);
            inverted.setLastRow(100);
            inverted.setFirstColumn(3);
            inverted.setLastColumn(0);
            assertEquals(198, inverted.getNumberOfCells());

            assertThrows(IllegalArgumentException.class, () -> sheet.addMergedRegion(inverted));
            assertThrows(IllegalArgumentException.class, () -> sheet.addMergedRegionUnsafe(inverted));
            assertEquals(Arrays.asList(range("X1:Y1")), sheet.getMergedRegions());

            assertAddMatchesScan(sheet, new CellRangeAddress(90, 210, 0, 3));
            assertAddMatchesScan(sheet, range("B150:C150"));
        }
    }

    /** The bean may have been obtained before or after the merged regions were first checked. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void noticesChangesMadeThroughTheBeans(boolean getBeanFirst) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            CTWorksheet early = getBeanFirst ? sheet.getCTWorksheet() : null;
            sheet.addMergedRegion(range("A1:B2"));
            sheet.addMergedRegion(range("A5:B6"));
            CTWorksheet bean = getBeanFirst ? early : sheet.getCTWorksheet();

            CTMergeCell first = bean.getMergeCells().getMergeCellArray(0);
            first.setRef("D1:E2");
            assertAddMatchesScan(sheet, range("E2:F3"));
            assertAddMatchesScan(sheet, range("A1:B2"));

            first.setRef("H1:I2");
            assertAddMatchesScan(sheet, range("I2:J3"));

            bean.getMergeCells().addNewMergeCell().setRef("A100:B200");
            assertAddMatchesScan(sheet, range("B150:C150"));

            bean.getMergeCells().removeMergeCell(1);
            assertAddMatchesScan(sheet, range("A5:B6"));

            // a removal through the sheet must not hide an earlier change to the beans
            bean.getMergeCells().addNewMergeCell().setRef("K1:L2");
            sheet.removeMergedRegion(0);
            assertAddMatchesScan(sheet, range("L2:M3"));

            // nor must an addition that is not checked
            bean.getMergeCells().addNewMergeCell().setRef("K11:L12");
            sheet.addMergedRegionUnsafe(range("K21:L22"));
            assertAddMatchesScan(sheet, range("L12:M13"));

            bean.unsetMergeCells();
            assertAddMatchesScan(sheet, range("A1:Z100"));
            assertEquals(1, sheet.getNumMergedRegions());
        }
    }

    @Test
    void cloneAndReadBackHaveTheirOwnRegions() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            sheet.addMergedRegion(range("A1:B2"));
            XSSFSheet clone = wb.cloneSheet(0);
            clone.addMergedRegion(range("D1:E2"));
            clone.removeMergedRegion(0);

            assertAddMatchesScan(sheet, range("B2:C3"));
            assertAddMatchesScan(sheet, range("D1:E2"));
            assertAddMatchesScan(clone, range("B2:C3"));
            assertAddMatchesScan(clone, range("E2:F3"));

            try (XSSFWorkbook readBack = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                assertAddMatchesScan(readBack.getSheetAt(0), range("B2:C3"));
                assertAddMatchesScan(readBack.getSheetAt(1), range("B2:C2"));
            }
        }
    }

    /**
     * Mixes everything that can change the merged regions and compares each checked addition with a
     * scan of the regions in the XML.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void matchesScanAfterRandomChanges(boolean changeBeans) throws IOException {
        for (int seed = 0; seed < 8; seed++) {
            Random random = new Random(seed);
            try (XSSFWorkbook wb = new XSSFWorkbook()) {
                XSSFSheet sheet = wb.createSheet();
                for (int step = 0; step < 1000; step++) {
                    randomStep(sheet, random, changeBeans);
                }
            }
        }
    }

    private static void randomStep(XSSFSheet sheet, Random random, boolean changeBeans) {
        int count = sheet.getNumMergedRegions();
        int start = random.nextInt(300);
        switch (random.nextInt(changeBeans ? 24 : 21)) {
            case 0:
                sheet.addMergedRegionUnsafe(randomRegion(random));
                break;
            case 1:
            case 2:
                if (count > 0) {
                    sheet.removeMergedRegion(random.nextInt(count));
                }
                break;
            case 3:
                if (count > 2) {
                    sheet.removeMergedRegions(Arrays.asList(0, random.nextInt(count)));
                }
                break;
            case 4:
                shift(() -> sheet.shiftRows(start, start + random.nextInt(100), random.nextInt(90) + 1));
                break;
            case 5:
                shift(() -> sheet.shiftColumns(random.nextInt(10), 10 + random.nextInt(10), random.nextInt(3) + 1));
                break;
            case 6:
                sheet.createRow(start).createCell(random.nextInt(20)).setCellValue(start);
                break;
            case 21:
                sheet.getCTWorksheet();
                break;
            case 22:
                if (count > 0) {
                    sheet.getCTWorksheet().getMergeCells().getMergeCellArray(random.nextInt(count))
                            .setRef(randomRegion(random).formatAsString());
                }
                break;
            case 23:
                if (count > 1) {
                    sheet.getCTWorksheet().getMergeCells().removeMergeCell(random.nextInt(count));
                }
                break;
            default:
                assertAddMatchesScan(sheet, randomRegion(random));
        }
    }

    /** Shifting adds the moved regions with the check, which fails if the sheet has overlaps already. */
    private static void shift(Runnable shift) {
        try {
            shift.run();
        } catch (IllegalStateException e) {
            assertTrue(e.getMessage().startsWith("Cannot add merged region"), e.getMessage());
        }
    }

    private static CellRangeAddress randomRegion(Random random) {
        int row = random.nextInt(400);
        int column = random.nextInt(30);
        int height = random.nextInt(40) == 0 ? random.nextInt(6000) : random.nextInt(4);
        return new CellRangeAddress(row, row + height, column, column + 1 + random.nextInt(3));
    }

    private static void assertAddMatchesScan(XSSFSheet sheet, CellRangeAddress candidate) {
        List<CellRangeAddress> before = sheet.getMergedRegions();
        CellRangeAddress overlapped = before.stream().filter(r -> r.intersects(candidate)).findFirst().orElse(null);
        if (overlapped == null) {
            assertDoesNotThrow(() -> sheet.addMergedRegion(candidate));
            assertEquals(before.size() + 1, sheet.getNumMergedRegions());
        } else {
            IllegalStateException e = assertThrows(IllegalStateException.class, () -> sheet.addMergedRegion(candidate),
                    () -> candidate.formatAsString() + " overlaps with " + overlapped.formatAsString());
            assertEquals("Cannot add merged region " + candidate.formatAsString()
                    + " to sheet because it overlaps with an existing merged region ("
                    + overlapped.formatAsString() + ").", e.getMessage());
            assertEquals(before, sheet.getMergedRegions());
        }
    }
}
