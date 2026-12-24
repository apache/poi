/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */
package org.apache.poi.hssf.usermodel;

import org.apache.poi.hssf.HSSFITestDataProvider;
import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.ss.usermodel.BaseTestSheetShiftColumns;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.LocaleUtil;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Random;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TestHSSFSheetShiftColumns extends BaseTestSheetShiftColumns {
    public TestHSSFSheetShiftColumns() {
        super();
        workbook = new HSSFWorkbook();
        _testDataProvider = HSSFITestDataProvider.instance;
    }

    protected Workbook openWorkbook(String spreadsheetFileName) {
        return HSSFTestDataSamples.openSampleWorkbook(spreadsheetFileName);
    }

    protected Workbook getReadBackWorkbook(Workbook wb) {
        return HSSFTestDataSamples.writeOutAndReadBack((HSSFWorkbook)wb);
    }

    @Override
    @Disabled("see <https://bz.apache.org/bugzilla/show_bug.cgi?id=62030>")
    protected void testCommentsShifting() {
        // This override is used only in order to test failing for HSSF. Please remove method after code is fixed on hssf,
        // so that original method from BaseTestSheetShiftColumns can be executed.
    }

    @Override
    @Disabled("see <https://bz.apache.org/bugzilla/show_bug.cgi?id=62030>")
    protected void testShiftHyperlinks() {}

    @Test
    void bug60072ShiftColumnsMovesDrawingAnchors() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            for (int j = 0; j < 30; j++) {
                row.createCell(j).setCellValue(j);
            }
            HSSFPatriarch patriarch = sheet.createDrawingPatriarch();
            int picIdx = wb.addPicture("test png data".getBytes(LocaleUtil.CHARSET_1252), HSSFWorkbook.PICTURE_TYPE_PNG);

            // shape left of the shifted area: columns 0-1
            HSSFSimpleShape shape = patriarch.createSimpleShape(new HSSFClientAnchor(0, 0, 0, 0, (short) 0, 0, (short) 1, 3));
            shape.setShapeType(HSSFSimpleShape.OBJECT_TYPE_RECTANGLE);
            // textbox at the start of the shifted area: columns 2-10
            HSSFTextbox textbox = patriarch.createTextbox(new HSSFClientAnchor(0, 0, 0, 0, (short) 2, 1, (short) 10, 8));
            // picture further right: columns 12-15
            HSSFPicture picture = patriarch.createPicture(new HSSFClientAnchor(0, 0, 0, 0, (short) 12, 1, (short) 15, 4), picIdx);

            // insert 3 columns at column 2
            sheet.shiftColumns(2, 29, 3);

            assertAnchorColumns(0, 1, shape.getAnchor());
            assertAnchorColumns(5, 13, textbox.getAnchor());
            assertAnchorColumns(15, 18, picture.getAnchor());

            // move columns 15-18 (the picture) left by 10; the textbox's top-left column is not in the range and stays
            sheet.shiftColumns(15, 18, -10);

            assertAnchorColumns(5, 13, textbox.getAnchor());
            assertAnchorColumns(5, 8, picture.getAnchor());

            try (HSSFWorkbook wbBack = HSSFTestDataSamples.writeOutAndReadBack(wb)) {
                HSSFPatriarch patriarchBack = wbBack.getSheetAt(0).getDrawingPatriarch();
                assertNotNull(patriarchBack);
                assertAnchorColumns(0, 1, patriarchBack.getChildren().get(0).getAnchor());
                assertAnchorColumns(5, 13, patriarchBack.getChildren().get(1).getAnchor());
                assertAnchorColumns(5, 8, patriarchBack.getChildren().get(2).getAnchor());
            }
        }
    }

    @Test
    void shiftRightThenLeftKeepsRecordsInSync() throws IOException {
        try (HSSFWorkbook wb = createRow(3)) {
            HSSFSheet sheet = wb.getSheetAt(0);
            sheet.shiftColumns(1, 2, 1);
            assertRow("A=v0 C=v1 D=v2", wb);
            sheet.shiftColumns(3, 3, -1);
            assertRow("A=v0 C=v2", wb);
        }
    }

    @Test
    void createCellInGapAfterShiftRight() throws IOException {
        try (HSSFWorkbook wb = createRow(3)) {
            HSSFSheet sheet = wb.getSheetAt(0);
            sheet.shiftColumns(1, 2, 1);
            sheet.getRow(0).createCell(1).setCellValue("new");
            assertRow("A=v0 B=new C=v1 D=v2", wb);
        }
    }

    @Test
    void removeCellAfterShiftLeft() throws IOException {
        try (HSSFWorkbook wb = createRow(5)) {
            HSSFSheet sheet = wb.getSheetAt(0);
            sheet.shiftColumns(1, 4, -1);
            HSSFRow row = sheet.getRow(0);
            row.removeCell(row.getCell(2));
            assertRow("A=v1 B=v2 D=v4", wb);
        }
    }

    @Test
    void shiftMissingCellOverExistingCell() throws IOException {
        try (HSSFWorkbook wb = createRow(4)) {
            HSSFSheet sheet = wb.getSheetAt(0);
            HSSFRow row = sheet.getRow(0);
            row.removeCell(row.getCell(1));
            // D1 is overwritten by the missing B1, C1 is neither moved nor overwritten
            sheet.shiftColumns(1, 1, 2);
            assertRow("A=v0 C=v2", wb);
        }
    }

    @Test
    void shiftByZeroColumns() throws IOException {
        try (HSSFWorkbook wb = createRow(3)) {
            HSSFSheet sheet = wb.getSheetAt(0);
            sheet.shiftColumns(0, 2, 0);
            sheet.getRow(0).shiftCellsRight(0, 2, 0);
            sheet.getRow(0).shiftCellsLeft(0, 2, 0);
            assertRow("A=v0 B=v1 C=v2", wb);
        }
    }

    /**
     * Compares sequences of shifts with a simple model, in memory and after saving.
     */
    @Test
    void randomShifts() throws IOException {
        Random random = new Random(62030);
        for (int i = 0; i < 200; i++) {
            try (HSSFWorkbook wb = createRow(8)) {
                TreeMap<Integer, String> model = new TreeMap<>();
                for (int c = 0; c < 8; c++) {
                    model.put(c, "v" + c);
                }
                StringBuilder steps = new StringBuilder();
                for (int j = 0; j < 4; j++) {
                    int start = random.nextInt(12);
                    int end = start + random.nextInt(6);
                    int n = random.nextInt(start + 7) - start;
                    steps.append(start).append('-').append(end).append(" by ").append(n).append("; ");
                    TreeMap<Integer, String> shifted = new TreeMap<>();
                    model.forEach((c, v) -> {
                        if (c >= start && c <= end) {
                            shifted.put(c + n, v);
                        } else if (c - n < start || c - n > end) {
                            shifted.put(c, v);
                        }
                    });
                    model = shifted;
                    wb.getSheetAt(0).shiftColumns(start, end, n);
                }
                String expected = model.entrySet().stream()
                    .map(e -> CellReference.convertNumToColString(e.getKey()) + "=" + e.getValue())
                    .collect(Collectors.joining(" "));
                assertRow(expected, wb, steps.toString());
            }
        }
    }

    private static HSSFWorkbook createRow(int cells) {
        HSSFWorkbook wb = new HSSFWorkbook();
        Row row = wb.createSheet().createRow(0);
        for (int c = 0; c < cells; c++) {
            row.createCell(c).setCellValue("v" + c);
        }
        return wb;
    }

    private static void assertRow(String expected, HSSFWorkbook wb) throws IOException {
        assertRow(expected, wb, "");
    }

    private static void assertRow(String expected, HSSFWorkbook wb, String message) throws IOException {
        assertEquals(expected, describeRow(wb), message + "in memory");
        try (HSSFWorkbook wbBack = HSSFTestDataSamples.writeOutAndReadBack(wb)) {
            assertEquals(expected, describeRow(wbBack), message + "after saving");
        }
    }

    private static String describeRow(HSSFWorkbook wb) {
        StringJoiner joiner = new StringJoiner(" ");
        for (Cell cell : wb.getSheetAt(0).getRow(0)) {
            joiner.add(CellReference.convertNumToColString(cell.getColumnIndex()) + "=" + cell.getStringCellValue());
        }
        return joiner.toString();
    }

    private static void assertAnchorColumns(int col1, int col2, HSSFAnchor anchor) {
        HSSFClientAnchor clientAnchor = (HSSFClientAnchor) anchor;
        assertEquals(col1, clientAnchor.getCol1(), "col1");
        assertEquals(col2, clientAnchor.getCol2(), "col2");
    }
}
