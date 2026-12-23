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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Supplier;

import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTHyperlink;

final class TestHyperlinkIndex {

    private static XSSFHyperlink link(String ref) {
        XSSFHyperlink link = new XSSFHyperlink(HyperlinkType.URL);
        link.setAddress("https://poi.apache.org/");
        link.setCellReference(ref);
        return link;
    }

    private static XSSFHyperlink add(XSSFSheet sheet, String ref) {
        XSSFHyperlink link = link(ref);
        sheet.addHyperlink(link);
        return link;
    }

    private static HyperlinkIndex index(XSSFSheet sheet) {
        return HyperlinkIndex.create(sheet, sheet.getHyperlinkList());
    }

    @Test
    void findsTheFirstHyperlinkOfACell() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink cell = add(sheet, "B5");
            XSSFHyperlink column = add(sheet, "A1:C1048576");
            XSSFHyperlink range = add(sheet, "C5:D70");
            add(sheet, "B5");

            HyperlinkIndex index = index(sheet);
            assertNotNull(index);
            assertSame(cell, index.find(new CellAddress("B5")));
            assertSame(column, index.find(new CellAddress("B6")));
            assertSame(column, index.find(new CellAddress("C5")), "the tall hyperlink comes first");
            assertSame(range, index.find(new CellAddress("D5")));
            assertSame(range, index.find(new CellAddress("D70")));
            assertSame(column, index.find(new CellAddress("A1048576")));
            assertNull(index.find(new CellAddress("D4")));
            assertNull(index.find(new CellAddress("D71")));
            assertNull(index.find(new CellAddress("E5")));
        }
    }

    @Test
    void isNotUsedIfChangesCouldBeMissed() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink link = add(sheet, "A1");
            assertNotNull(index(sheet));

            sheet.addHyperlink(link);
            sheet.removeHyperlink(link);
            assertEquals(1, sheet.getNumHyperlinks());
            assertNull(index(sheet), "still listed, but the hyperlink doesn't know its sheet anymore");
            sheet.removeHyperlink(link);

            XSSFHyperlink subclass = new XSSFHyperlink(HyperlinkType.URL) {
                @Override
                public int getLastRow() {
                    return 9;
                }
            };
            subclass.setCellReference("A1");
            sheet.addHyperlink(subclass);
            assertNull(index(sheet));
            assertLookupsMatchScan(sheet);
            assertSame(subclass, sheet.getHyperlink(9, 0));
        }
    }

    @Test
    void noticesChangesOfAHyperlinkOnTheSheet() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink link = add(sheet, "A1");
            add(sheet, "D4");
            assertLookupsMatchScan(sheet);

            link.setCellReference("B2");
            assertLookupsMatchScan(sheet);
            link.setLastRow(5);
            assertLookupsMatchScan(sheet);
            link.setFirstRow(3);
            assertLookupsMatchScan(sheet);
            link.setLastColumn(6);
            assertLookupsMatchScan(sheet);
            link.setFirstColumn(4);
            assertLookupsMatchScan(sheet);
            assertSame(link, sheet.getHyperlink(5, 6));
        }
    }

    /** Lookups build the index first, so that the bean is obtained while it is in use. */
    @Test
    void noticesChangesMadeThroughTheBeans() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            add(wb.createSheet(), "A1");
            add(wb.getSheetAt(0), "D4");
            try (XSSFWorkbook readBack = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet sheet = readBack.getSheetAt(0);
                assertLookupsMatchScan(sheet);
                CTHyperlink bean = sheet.getHyperlink(0, 0).getCTHyperlink();
                assertLookupsMatchScan(sheet);
                bean.setRef("B2:C3");
                assertLookupsMatchScan(sheet);
                assertNotNull(sheet.getHyperlink(2, 2));
            }
            try (XSSFWorkbook readBack = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet sheet = readBack.getSheetAt(0);
                assertLookupsMatchScan(sheet);
                CTHyperlink bean = sheet.getCTWorksheet().getHyperlinks().getHyperlinkArray(1);
                assertLookupsMatchScan(sheet);
                bean.setRef("E5:F6");
                assertLookupsMatchScan(sheet);
                assertNotNull(sheet.getHyperlink(5, 5));
            }
        }
    }

    @Test
    void movingAHyperlinkToAnotherSheetUpdatesBoth() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet from = wb.createSheet();
            XSSFSheet to = wb.createSheet();
            XSSFHyperlink link = add(from, "A1");
            add(to, "D4");
            assertLookupsMatchScan(from);
            assertLookupsMatchScan(to);

            to.addHyperlink(link);
            assertSame(link, to.getHyperlink(0, 0));
            assertLookupsMatchScan(from);
            assertLookupsMatchScan(to);

            link.setCellReference("B2");
            assertLookupsMatchScan(from);
            assertLookupsMatchScan(to);
            assertNotNull(from.getHyperlink(0, 0), "the other sheet keeps a copy");
        }
    }

    /** An invalid reference has only ever been a problem for lookups that get to it. */
    @Test
    void invalidReferenceOnlyFailsIfReached() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            XSSFHyperlink valid = add(sheet, "A1");
            XSSFHyperlink invalid = add(sheet, "B2");
            invalid.setCellReference("#REF!");
            for (int i = 0; i < 3; i++) {
                assertSame(valid, sheet.getHyperlink(0, 0));
                assertThrows(IllegalArgumentException.class, () -> sheet.getHyperlink(1, 1));
            }
            invalid.setCellReference("B2");
            assertLookupsMatchScan(sheet);
        }
    }

    /** Writing can disconnect the XML of the hyperlinks after a removed one, but not of those before it. */
    @Test
    void lookupsStillWorkAfterRemovingAndWriting() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            add(sheet, "A1");
            add(sheet, "A2");
            add(sheet, "A3");
            try (XSSFWorkbook readBack = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet loaded = readBack.getSheetAt(0);
                XSSFHyperlink first = loaded.getHyperlink(0, 0);
                loaded.removeHyperlink(1, 0);
                XSSFTestDataSamples.writeOutAndReadBack(readBack).close();
                for (int i = 0; i < 3; i++) {
                    assertSame(first, loaded.getHyperlink(0, 0));
                }
            }
        }
    }

    /**
     * Whether an index was built before the sheet was written must not change what lookups do afterwards,
     * also for the hyperlinks after a removed one.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void lookupsAfterWritingDoNotDependOnTheIndex(boolean lookUpBeforeWriting) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            add(sheet, "A1");
            add(sheet, "A2");
            add(sheet, "A3");
            add(sheet, "A4");
            try (XSSFWorkbook readBack = XSSFTestDataSamples.writeOutAndReadBack(wb)) {
                XSSFSheet loaded = readBack.getSheetAt(0);
                loaded.removeHyperlink(1, 0);
                if (lookUpBeforeWriting) {
                    for (int i = 0; i < 3; i++) {
                        assertNotNull(loaded.getHyperlink(3, 0));
                    }
                }
                XSSFTestDataSamples.writeOutAndReadBack(readBack).close();
                for (int i = 0; i < 3; i++) {
                    for (int row = 0; row < 5; row++) {
                        int r = row;
                        assertEquals(outcome(() -> scan(loaded, r, 0)), outcome(() -> loaded.getHyperlink(r, 0)),
                                "row " + row);
                    }
                }
            }
        }
    }

    private static Object outcome(Supplier<XSSFHyperlink> lookup) {
        try {
            return Optional.ofNullable(lookup.get());
        } catch (RuntimeException e) {
            return e.getClass();
        }
    }

    /** Mixes everything that can change the hyperlinks and compares lookups with a scan of the list. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void matchesScanAfterRandomChanges(boolean changeBeans) throws IOException {
        for (int seed = 0; seed < 3; seed++) {
            Random random = new Random(seed);
            XSSFWorkbook wb = new XSSFWorkbook();
            wb.createSheet();
            for (int step = 0; step < 200; step++) {
                if (step % 50 == 25) {
                    // continue with hyperlinks that belong to the XML of the sheet
                    XSSFWorkbook readBack = XSSFTestDataSamples.writeOutAndReadBack(wb);
                    wb.close();
                    wb = readBack;
                }
                randomStep(wb.getSheetAt(0), random, changeBeans);
                assertLookupsMatchScan(wb.getSheetAt(0));
            }
            wb.close();
        }
    }

    private static void randomStep(XSSFSheet sheet, Random random, boolean changeBeans) {
        List<XSSFHyperlink> links = sheet.getHyperlinkList();
        XSSFHyperlink link = links.isEmpty() ? add(sheet, "A1") : links.get(random.nextInt(links.size()));
        int row = random.nextInt(12);
        int column = random.nextInt(8);
        switch (random.nextInt(changeBeans ? 12 : 11)) {
            case 0:
                sheet.removeHyperlink(link);
                break;
            case 1:
            case 2:
                sheet.removeHyperlink(row, column);
                break;
            case 3:
                link.setCellReference(randomRef(random));
                break;
            case 4:
                link.setLastRow(row);
                break;
            case 5:
                sheet.shiftRows(row, row + random.nextInt(5), random.nextInt(3) + 1);
                break;
            case 6:
                sheet.shiftColumns(column, column + random.nextInt(3), 1);
                break;
            case 7:
                sheet.createRow(row).createCell(column).setHyperlink(link("A1"));
                break;
            case 11:
                link.getCTHyperlink().setRef(randomRef(random));
                break;
            default:
                add(sheet, randomRef(random));
        }
    }

    private static String randomRef(Random random) {
        int row = random.nextInt(12);
        int column = random.nextInt(8);
        int rows = random.nextInt(10) == 0 ? 100 : random.nextInt(3);
        return new CellRangeAddress(row, row + rows, column, column + random.nextInt(2)).formatAsString();
    }

    private static void assertLookupsMatchScan(XSSFSheet sheet) {
        for (int row = 0; row < 16; row++) {
            for (int column = 0; column < 10; column++) {
                assertSame(scan(sheet, row, column), sheet.getHyperlink(row, column),
                        new CellAddress(row, column).formatAsString());
            }
        }
    }

    private static XSSFHyperlink scan(XSSFSheet sheet, int row, int column) {
        for (XSSFHyperlink link : sheet.getHyperlinkList()) {
            if (link.getFirstRow() <= row && row <= link.getLastRow()
                    && link.getFirstColumn() <= column && column <= link.getLastColumn()) {
                return link;
            }
        }
        return null;
    }
}
