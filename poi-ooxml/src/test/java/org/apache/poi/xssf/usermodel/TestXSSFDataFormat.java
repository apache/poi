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

import static org.apache.poi.xssf.XSSFTestDataSamples.openSampleWorkbook;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Date;
import java.util.Locale;

import org.apache.poi.ss.formula.ConditionalFormattingEvaluator;
import org.apache.poi.ss.formula.WorkbookEvaluatorProvider;
import org.apache.poi.ss.usermodel.BaseTestDataFormat;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.XSSFITestDataProvider;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTNumFmt;

/**
 * Tests for {@link XSSFDataFormat}
 */
public final class TestXSSFDataFormat extends BaseTestDataFormat {

    public TestXSSFDataFormat() {
        super(XSSFITestDataProvider.instance);
    }

    /**
     * [Bug 58778] Built-in number formats can be overridden with XSSFDataFormat.putFormat(int id, String fmt)
     */
    @Test
    void test58778() throws IOException {
        try (XSSFWorkbook wb1 = new XSSFWorkbook()) {
            Cell cell = wb1.createSheet("bug58778").createRow(0).createCell(0);
            cell.setCellValue(5.25);
            CellStyle style = wb1.createCellStyle();

            XSSFDataFormat dataFormat = wb1.createDataFormat();

            short poundFmtIdx = 6;
            dataFormat.putFormat(poundFmtIdx, POUND_FMT);
            style.setDataFormat(poundFmtIdx);
            cell.setCellStyle(style);
            // Cell should appear as "<poundsymbol>5"

            try (XSSFWorkbook wb2 = XSSFTestDataSamples.writeOutCloseAndReadBack(wb1)) {
                cell = wb2.getSheet("bug58778").getRow(0).getCell(0);
                assertEquals(5.25, cell.getNumericCellValue(), 0);

                style = cell.getCellStyle();
                assertEquals(POUND_FMT, style.getDataFormatString());
                assertEquals(poundFmtIdx, style.getDataFormat());

                // manually check the file to make sure the cell is rendered as "<poundsymbol>5"
                // Verified with LibreOffice 4.2.8.2 on 2015-12-28
            }
        }
    }

    /**
     * A workbook may declare {@code <numFmt numFmtId="0" formatCode=""/>}, format 0 is still General
     * and, like any General cell, does not use the default number format
     */
    @Test
    void testEmptyFormatStringForGeneral() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            wb.getStylesSource().putNumberFormat((short) 0, "");
            Cell cell = wb.createSheet().createRow(0).createCell(0);
            DataFormatter formatter = new DataFormatter(Locale.US);

            cell.setCellValue(3);
            assertEquals("3", formatter.formatCellValue(cell));
            cell.setCellValue(14359000);
            assertEquals("14359000", formatter.formatCellValue(cell));
            assertEquals("14359000", formatter.formatRawCellContents(14359000, 0, ""));

            DataFormatter withDefault = new DataFormatter(Locale.US);
            withDefault.setDefaultNumberFormat(new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.US)));
            assertEquals("14359000", withDefault.formatCellValue(cell));
            assertEquals("14359000", withDefault.formatRawCellContents(14359000, 0, ""));
        }
    }

    /**
     * Excel shows an empty format string as General whatever the index, also that of a built-in date format
     */
    @Test
    void testEmptyFormatStringForAnyIndex() throws IOException {
        for (short index : new short[] {0, 2, 14, 164}) {
            try (XSSFWorkbook wb = new XSSFWorkbook()) {
                Cell cell = createCellWithFormat(wb, index, "");
                for (boolean emulateCSV : new boolean[] {false, true}) {
                    DataFormatter formatter = new DataFormatter(Locale.US, emulateCSV);
                    assertFormatted("3", formatter, cell, 3);
                    assertFormatted("14359000", formatter, cell, 14359000);
                    assertFormatted("1.23457E+11", formatter, cell, 123456789012d);
                    assertFormatted("0.1", formatter, cell, 0.1);
                    assertFormatted("-5.5", formatter, cell, -5.5);
                    assertFormatted("0", formatter, cell, 0);
                    assertFormatted("1234.56789", formatter, cell, 1234.56789012345);
                    assertFormatted("45000", formatter, cell, 45000);
                }
                assertFalse(DateUtil.isCellDateFormatted(cell));
                assertEquals("45000", new DataFormatter(Locale.US).createFormat(cell).format(45000));
            }
        }
    }

    /**
     * Spaces are literal text, so Excel hides the number and only shows the sign of a negative one
     */
    @Test
    void testFormatStringWithOnlySpaces() throws IOException {
        for (short index : new short[] {0, 14, 165}) {
            for (String spaces : new String[] {" ", "  "}) {
                try (XSSFWorkbook wb = new XSSFWorkbook()) {
                    Cell cell = createCellWithFormat(wb, index, spaces);
                    DataFormatter formatter = new DataFormatter(Locale.US);
                    assertFormatted("", formatter, cell, 3);
                    assertFormatted("", formatter, cell, 0);
                    assertFormatted("", formatter, cell, 45000);
                    assertFormatted("-", formatter, cell, -5.5);
                    assertFalse(DateUtil.isCellDateFormatted(cell));
                }
            }
        }
    }

    /**
     * A conditional format with an empty format string leaves the number format of the cell as it is
     */
    @Test
    void testEmptyFormatStringInConditionalFormat() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Cell cell = createCellWithFormat(wb, (short) 2, "0.00");
            cell.setCellValue(3);
            XSSFSheetConditionalFormatting formatting = wb.getSheetAt(0).getSheetConditionalFormatting();
            XSSFConditionalFormattingRule rule = formatting.createConditionalFormattingRule("TRUE");
            rule.createPatternFormatting().setFillBackgroundColor(IndexedColors.YELLOW.getIndex());
            formatting.addConditionalFormatting(
                    new CellRangeAddress[] {CellRangeAddress.valueOf("A1")}, rule);
            CTNumFmt numFmt = wb.getStylesSource().getDxfAt((int) rule.getCTCfRule().getDxfId()).addNewNumFmt();
            numFmt.setNumFmtId(168);
            numFmt.setFormatCode("");

            XSSFFormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            ConditionalFormattingEvaluator cfEvaluator = new ConditionalFormattingEvaluator(wb, evaluator);
            assertEquals(1, cfEvaluator.getConditionalFormattingForCell(cell).size());
            assertEquals("3.00", new DataFormatter(Locale.US).formatCellValue(cell, evaluator, cfEvaluator));
        }
    }

    private static Cell createCellWithFormat(XSSFWorkbook wb, short index, String format) {
        wb.getStylesSource().putNumberFormat(index, format);
        XSSFCellStyle style = wb.createCellStyle();
        style.setDataFormat(index);
        Cell cell = wb.createSheet().createRow(0).createCell(0);
        cell.setCellStyle(style);
        return cell;
    }

    private static void assertFormatted(String expected, DataFormatter formatter, Cell cell, double value) {
        cell.setCellValue(value);
        CellStyle style = cell.getCellStyle();
        String message = value + " with format " + style.getDataFormat();
        assertEquals(expected, formatter.formatCellValue(cell), message);
        assertEquals(expected, formatter.formatRawCellContents(
                value, style.getDataFormat(), style.getDataFormatString()), message);
    }

    @Test
    void testConditionalFormattingEvaluation() throws IOException {
        try (Workbook wb = openSampleWorkbook("61060-conditional-number-formatting.xlsx")) {

            final DataFormatter formatter = new DataFormatter();
            final FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            final ConditionalFormattingEvaluator cfEvaluator = new ConditionalFormattingEvaluator(wb, (WorkbookEvaluatorProvider) evaluator);

            CellReference ref = new CellReference("A1");
            Cell cell = wb.getSheetAt(0).getRow(ref.getRow()).getCell(ref.getCol());
            assertEquals("0.10", formatter.formatCellValue(cell, evaluator, cfEvaluator));
            // verify cell format without the conditional rule applied
            assertEquals("0.1", formatter.formatCellValue(cell, evaluator));

            ref = new CellReference("A3");
            cell = wb.getSheetAt(0).getRow(ref.getRow()).getCell(ref.getCol());
            assertEquals("-2.00E+03", formatter.formatCellValue(cell, evaluator, cfEvaluator));
            // verify cell format without the conditional rule applied
            assertEquals("-2000", formatter.formatCellValue(cell, evaluator));

            ref = new CellReference("A4");
            cell = wb.getSheetAt(0).getRow(ref.getRow()).getCell(ref.getCol());
            assertEquals("100", formatter.formatCellValue(cell, evaluator, cfEvaluator));

            ref = new CellReference("A5");
            cell = wb.getSheetAt(0).getRow(ref.getRow()).getCell(ref.getCol());
            assertEquals("$1,000", formatter.formatCellValue(cell, evaluator, cfEvaluator));
            // verify cell format without the conditional rule applied
            assertEquals("1000", formatter.formatCellValue(cell, evaluator));
        }
    }

    @Test
    void testSetUseCachedValuesForFormulaCells() throws Exception {
        try (XSSFWorkbook wb = openSampleWorkbook("formula-eval.xlsx")) {
            final DataFormatter formatter = new DataFormatter();
            XSSFSheet sheet = wb.getSheetAt(0);
            XSSFRow row = sheet.getRow(0);
            XSSFCell d1 = row.getCell(3);
            // the cached value is used by default since POI 6.0.0
            assertEquals("6.75", formatter.formatCellValue(d1));
            formatter.setUseCachedValuesForFormulaCells(false);
            assertEquals("SUM(A1:C1)", formatter.formatCellValue(d1));
            formatter.setUseCachedValuesForFormulaCells(true);
            assertEquals("6.75", formatter.formatCellValue(d1));
        }
    }

    @Test
    public void testFormatCellValue() throws IOException {
        DataFormatter df = new DataFormatter();

        assertEquals("", df.formatCellValue(null));

        try (Workbook wb = new XSSFWorkbook()) {
            Cell cell = wb.createSheet("test").createRow(0).createCell(0);
            assertEquals("", df.formatCellValue(cell));

            cell.setCellValue(123);
            assertEquals("123", df.formatCellValue(cell));

            /* This is flaky, likely because of timezone
            cell.setCellValue(new Date(234092383));
            assertEquals("25571.75107", df.formatCellValue(cell));
            */

            cell.setCellValue("abcdefgh");
            assertEquals("abcdefgh", df.formatCellValue(cell));

            cell.setCellValue(true);
            assertEquals("TRUE", df.formatCellValue(cell));

            CellStyle cellStyle = wb.createCellStyle();
            cellStyle.setDataFormat((short) 14);
            cell.setCellStyle(cellStyle);
            cell.setCellValue(new Date(234092383));
            assertEquals("1/3/70", df.formatCellValue(cell));

            /* This is flaky, likely because of timezone
            cellStyle.setDataFormat((short)9999);
            assertEquals("25571.751069247686", df.formatCellValue(cell));
            */
        }
    }

    @Test
    public void testGitHub650() throws IOException {
        // https://github.com/apache/poi/pull/650
        DataFormatter df = new DataFormatter();

        try (Workbook wb = _testDataProvider.openSampleWorkbook("decimal-format.xlsx")) {
            Sheet sheet = wb.getSheetAt(0);
            Cell cell1 = sheet.getRow(0).getCell(0);
            assertEquals("1.01", df.formatCellValue(cell1));
            Cell cell2 = sheet.getRow(1).getCell(0);
            assertEquals("1.00", df.formatCellValue(cell2));
        }
    }

}
