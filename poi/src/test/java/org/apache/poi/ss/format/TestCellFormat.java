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
package org.apache.poi.ss.format;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.IllegalFormatConversionException;
import java.util.Locale;
import java.util.TimeZone;
import java.util.stream.Stream;

import javax.swing.JLabel;

import org.apache.poi.hssf.HSSFTestDataSamples;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.util.LocaleUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

@Isolated // modifies the default locale and we don't want to affect other tests running in parallel
class TestCellFormat {

    private static TimeZone userTimeZone;

    @BeforeAll
    static void setTimeZone() {
        userTimeZone = LocaleUtil.getUserTimeZone();
        LocaleUtil.setUserTimeZone(TimeZone.getTimeZone("CET"));
        LocaleUtil.setUserLocale(Locale.US);
    }

    @AfterAll
    static void resetTimeZone() {
        LocaleUtil.setUserTimeZone(userTimeZone);
        LocaleUtil.setUserLocale(Locale.ROOT);
    }


    private static final String _255_POUND_SIGNS = "#".repeat(255);

    @Test
    void testSome() {
        JLabel l = new JLabel();
        CellFormat fmt = CellFormat.getInstance("\"$\"#,##0.00_);[Red]\\(\"$\"#,##0.00\\)");
        fmt.apply(l, 1.1);
        assertEquals("$1.10 ", l.getText());
    }

    @Test
    void testPositiveFormatHasOnePart() {
        CellFormat fmt = CellFormat.getInstance("0.00");
        CellFormatResult result = fmt.apply(12.345);
        assertEquals("12.35", result.text);
    }

    @Test
    void testNegativeFormatHasOnePart() {
        CellFormat fmt = CellFormat.getInstance("0.00");
        CellFormatResult result = fmt.apply(-12.345);
        assertEquals("-12.35", result.text);
    }

    @Test
    void testZeroFormatHasOnePart() {
        CellFormat fmt = CellFormat.getInstance("0.00");
        CellFormatResult result = fmt.apply(0.0);
        assertEquals("0.00", result.text);
    }

    @Test
    void testPositiveFormatHasPosAndNegParts() {
        CellFormat fmt = CellFormat.getInstance("0.00;-0.00");
        CellFormatResult result = fmt.apply(12.345);
        assertEquals("12.35", result.text);
    }

    @Test
    void testNegativeFormatHasPosAndNegParts() {
        CellFormat fmt = CellFormat.getInstance("0.00;-0.00");
        CellFormatResult result = fmt.apply(-12.345);
        assertEquals("-12.35", result.text);
    }

    @Test
    void testNegativeFormatHasPosAndNegParts2() {
        CellFormat fmt = CellFormat.getInstance("0.00;(0.00)");
        CellFormatResult result = fmt.apply(-12.345);
        assertEquals("(12.35)", result.text);
    }

    @Test
    void testZeroFormatHasPosAndNegParts() {
        CellFormat fmt = CellFormat.getInstance("0.00;-0.00");
        CellFormatResult result = fmt.apply(0.0);
        assertEquals("0.00", result.text);
    }

    @Test
    void testFormatWithThreeSections() {
        CellFormat fmt = CellFormat.getInstance("0.00;-0.00;-");

        assertEquals("12.35",  fmt.apply(12.345).text);
        assertEquals("-12.35", fmt.apply(-12.345).text);
        assertEquals("-",      fmt.apply(0.0).text);
        assertEquals("abc",    fmt.apply("abc").text);
    }

    @Test
    void testFormatWithFourSections() {
        CellFormat fmt = CellFormat.getInstance("0.00;-0.00;-; @ ");

        assertEquals("12.35",  fmt.apply(12.345).text);
        assertEquals("-12.35", fmt.apply(-12.345).text);
        assertEquals("-",      fmt.apply(0.0).text);
        assertEquals(" abc ",  fmt.apply("abc").text);
    }

    @Test
    void testApplyCellForGeneralFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);
        Cell cell2 = row.createCell(2);
        Cell cell3 = row.createCell(3);
        Cell cell4 = row.createCell(4);

        CellFormat cf = CellFormat.getInstance("General");

        // case CellType.BLANK
        CellFormatResult result0 = cf.apply(cell0);
        assertEquals("", result0.text);

        // case CellType.BOOLEAN
        cell1.setCellValue(true);
        CellFormatResult result1 = cf.apply(cell1);
        assertEquals("TRUE", result1.text);

        // case CellType.NUMERIC
        cell2.setCellValue(1.23);
        CellFormatResult result2 = cf.apply(cell2);
        assertEquals("1.23", result2.text);

        cell3.setCellValue(123.0);
        CellFormatResult result3 = cf.apply(cell3);
        assertEquals("123", result3.text);

        // case CellType.STRING
        cell4.setCellValue("abc");
        CellFormatResult result4 = cf.apply(cell4);
        assertEquals("abc", result4.text);

        wb.close();
    }

    @Test
    void testApplyCellForAtFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);
        Cell cell2 = row.createCell(2);
        Cell cell3 = row.createCell(3);
        Cell cell4 = row.createCell(4);

        CellFormat cf = CellFormat.getInstance("@");

        // case CellType.BLANK
        CellFormatResult result0 = cf.apply(cell0);
        assertEquals("", result0.text);

        // case CellType.BOOLEAN
        cell1.setCellValue(true);
        CellFormatResult result1 = cf.apply(cell1);
        assertEquals("TRUE", result1.text);

        // case CellType.NUMERIC
        cell2.setCellValue(1.23);
        CellFormatResult result2 = cf.apply(cell2);
        assertEquals("1.23", result2.text);

        cell3.setCellValue(123.0);
        CellFormatResult result3 = cf.apply(cell3);
        assertEquals("123", result3.text);

        // case CellType.STRING
        cell4.setCellValue("abc");
        CellFormatResult result4 = cf.apply(cell4);
        assertEquals("abc", result4.text);

        wb.close();
    }

    @Test
    void testApplyCellForDateFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);

        CellFormat cf = CellFormat.getInstance("dd/mm/yyyy");

        cell0.setCellValue(10);
        CellFormatResult result0 = cf.apply(cell0);
        assertEquals("10/01/1900", result0.text);

        cell1.setCellValue(-1);
        CellFormatResult result1 = cf.apply(cell1);
        assertEquals(_255_POUND_SIGNS, result1.text);

        wb.close();
    }

    @Test
    void testApplyCellForTimeFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("hh:mm");

        cell.setCellValue(DateUtil.convertTime("03:04:05"));
        CellFormatResult result = cf.apply(cell);
        assertEquals("03:04", result.text);

        wb.close();
    }

    @Test
    void testApplyCellForDateFormatAndNegativeFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);

        CellFormat cf = CellFormat.getInstance("dd/mm/yyyy;(0)");

        cell0.setCellValue(10);
        CellFormatResult result0 = cf.apply(cell0);
        assertEquals("10/01/1900", result0.text);

        cell1.setCellValue(-1);
        CellFormatResult result1 = cf.apply(cell1);
        assertEquals("(1)", result1.text);

        wb.close();
    }

    @Test
    void testApplyJLabelCellForGeneralFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);
        Cell cell2 = row.createCell(2);
        Cell cell3 = row.createCell(3);
        Cell cell4 = row.createCell(4);

        CellFormat cf = CellFormat.getInstance("General");

        JLabel label0 = new JLabel();
        JLabel label1 = new JLabel();
        JLabel label2 = new JLabel();
        JLabel label3 = new JLabel();
        JLabel label4 = new JLabel();

        // case CellType.BLANK
        CellFormatResult result0 = cf.apply(label0, cell0);
        assertEquals("", result0.text);
        assertEquals("", label0.getText());

        // case CellType.BOOLEAN
        cell1.setCellValue(true);
        CellFormatResult result1 = cf.apply(label1, cell1);
        assertEquals("TRUE", result1.text);
        assertEquals("TRUE", label1.getText());

        // case CellType.NUMERIC
        cell2.setCellValue(1.23);
        CellFormatResult result2 = cf.apply(label2, cell2);
        assertEquals("1.23", result2.text);
        assertEquals("1.23", label2.getText());

        cell3.setCellValue(123.0);
        CellFormatResult result3 = cf.apply(label3, cell3);
        assertEquals("123", result3.text);
        assertEquals("123", label3.getText());

        // case CellType.STRING
        cell4.setCellValue("abc");
        CellFormatResult result4 = cf.apply(label4, cell4);
        assertEquals("abc", result4.text);
        assertEquals("abc", label4.getText());

        wb.close();
    }

    @Test
    void testApplyJLabelCellForAtFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);
        Cell cell2 = row.createCell(2);
        Cell cell3 = row.createCell(3);
        Cell cell4 = row.createCell(4);

        CellFormat cf = CellFormat.getInstance("@");

        JLabel label0 = new JLabel();
        JLabel label1 = new JLabel();
        JLabel label2 = new JLabel();
        JLabel label3 = new JLabel();
        JLabel label4 = new JLabel();

        // case CellType.BLANK
        CellFormatResult result0 = cf.apply(label0, cell0);
        assertEquals("", result0.text);
        assertEquals("", label0.getText());

        // case CellType.BOOLEAN
        cell1.setCellValue(true);
        CellFormatResult result1 = cf.apply(label1, cell1);
        assertEquals("TRUE", result1.text);
        assertEquals("TRUE", label1.getText());

        // case CellType.NUMERIC
        cell2.setCellValue(1.23);
        CellFormatResult result2 = cf.apply(label2, cell2);
        assertEquals("1.23", result2.text);
        assertEquals("1.23", label2.getText());

        cell3.setCellValue(123.0);
        CellFormatResult result3 = cf.apply(label3, cell3);
        assertEquals("123", result3.text);
        assertEquals("123", label3.getText());

        // case CellType.STRING
        cell4.setCellValue("abc");
        CellFormatResult result4 = cf.apply(label4, cell4);
        assertEquals("abc", result4.text);
        assertEquals("abc", label4.getText());

        wb.close();
    }

    @Test
    void testApplyJLabelCellForDateFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);

        CellFormat cf = CellFormat.getInstance("dd/mm/yyyy");

        JLabel label0 = new JLabel();
        JLabel label1 = new JLabel();

        cell0.setCellValue(10);
        CellFormatResult result0 = cf.apply(label0, cell0);
        assertEquals("10/01/1900", result0.text);
        assertEquals("10/01/1900", label0.getText());

        cell1.setCellValue(-1);
        CellFormatResult result1 = cf.apply(label1, cell1);
        assertEquals(_255_POUND_SIGNS, result1.text);
        assertEquals(_255_POUND_SIGNS, label1.getText());

        wb.close();
    }

    @Test
    void testApplyJLabelCellForTimeFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("hh:mm");

        JLabel label = new JLabel();

        cell.setCellValue(DateUtil.convertTime("03:04:05"));
        CellFormatResult result = cf.apply(label, cell);
        assertEquals("03:04", result.text);
        assertEquals("03:04", label.getText());

        wb.close();
    }

    @Test
    void testApplyJLabelCellForDateFormatAndNegativeFormat() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell0 = row.createCell(0);
        Cell cell1 = row.createCell(1);

        CellFormat cf = CellFormat.getInstance("dd/mm/yyyy;(0)");

        JLabel label0 = new JLabel();
        JLabel label1 = new JLabel();

        cell0.setCellValue(10);
        CellFormatResult result0 = cf.apply(label0, cell0);
        assertEquals("10/01/1900", result0.text);
        assertEquals("10/01/1900", label0.getText());

        cell1.setCellValue(-1);
        CellFormatResult result1 = cf.apply(label1, cell1);
        assertEquals("(1)", result1.text);
        assertEquals("(1)", label1.getText());

        wb.close();
    }

    @Test
    void testApplyFormatHasOnePartAndPartHasCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10", cf.apply(cell).text);

        cell.setCellValue(0.123456789012345);
        assertEquals("0.123456789", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasTwoPartsFirstHasCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;0.000");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.000", cf.apply(cell).text);

        cell.setCellValue(0.123456789012345);
        assertEquals("0.123", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0.000", cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals("-10.000", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        cell.setCellValue("TRUE");
        assertEquals("TRUE", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasTwoPartsBothHaveCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;[>=10]0.000");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.000", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals(_255_POUND_SIGNS, cf.apply(cell).text);

        cell.setCellValue(-0.123456789012345);
        assertEquals(_255_POUND_SIGNS, cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals(_255_POUND_SIGNS, cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasThreePartsFirstHasCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;0.000;0.0000");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.0000", cf.apply(cell).text);

        cell.setCellValue(0.123456789012345);
        assertEquals("0.1235", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0.0000", cf.apply(cell).text);

        // Second format part ('0.000') is used for negative numbers
        // so result does not have a minus sign
        cell.setCellValue(-10);
        assertEquals("10.000", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasThreePartsFirstTwoHaveCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;[>=10]0.000;0.0000");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.000", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0.0000", cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals("-10.0000", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasThreePartsFirstIsDateFirstTwoHaveCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;[>=10]dd/mm/yyyy;0.0");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10/01/1900", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0.0", cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals("-10.0", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasTwoPartsFirstHasConditionSecondIsGeneral() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;General");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0", cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals("-10", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasThreePartsFirstTwoHaveConditionThirdIsGeneral() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;[>=10]0.000;General");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.000", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0", cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals("-10", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("abc", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasFourPartsFirstHasCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;0.000;0.0000;~~@~~");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.0000", cf.apply(cell).text);

        cell.setCellValue(0.123456789012345);
        assertEquals("0.1235", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0.0000", cf.apply(cell).text);

        // Second format part ('0.000') is used for negative numbers
        // so result does not have a minus sign
        cell.setCellValue(-10);
        assertEquals("10.000", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("~~abc~~", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasFourPartsSecondHasCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("0.00;[>=100]0.000;0.0000;~~@~~");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.00", cf.apply(cell).text);

        cell.setCellValue(0.123456789012345);
        assertEquals("0.12", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0.0000", cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals("-10.0000", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("~~abc~~", cf.apply(cell).text);

        cell.setCellValue(true);
        assertEquals("~~TRUE~~", cf.apply(cell).text);

        wb.close();
    }

    @Test
    void testApplyFormatHasFourPartsFirstTwoHaveCondition() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[>=100]0.00;[>=10]0.000;0.0000;~~@~~");

        cell.setCellValue(100);
        assertEquals("100.00", cf.apply(cell).text);

        cell.setCellValue(10);
        assertEquals("10.000", cf.apply(cell).text);

        cell.setCellValue(0);
        assertEquals("0.0000", cf.apply(cell).text);

        cell.setCellValue(-10);
        assertEquals("-10.0000", cf.apply(cell).text);

        cell.setCellValue("abc");
        assertEquals("~~abc~~", cf.apply(cell).text);

        cell.setCellValue(true);
        assertEquals("~~TRUE~~", cf.apply(cell).text);

        wb.close();
    }

    /*
     * Test apply(Object value) with a number as parameter
     */
    @Test
    void testApplyObjectNumber() {

        CellFormat cf1 = CellFormat.getInstance("0.000");

        assertEquals("1.235", cf1.apply(1.2345).text);
        assertEquals("-1.235", cf1.apply(-1.2345).text);

        CellFormat cf2 = CellFormat.getInstance("0.000;(0.000)");

        assertEquals("1.235", cf2.apply(1.2345).text);
        assertEquals("(1.235)", cf2.apply(-1.2345).text);

        CellFormat cf3 = CellFormat.getInstance("[>1]0.000;0.0000");

        assertEquals("1.235", cf3.apply(1.2345).text);
        assertEquals("-1.2345", cf3.apply(-1.2345).text);

        CellFormat cf4 = CellFormat.getInstance("0.000;[>1]0.0000");

        assertEquals("1.235", cf4.apply(1.2345).text);
        assertEquals(_255_POUND_SIGNS, cf4.apply(-1.2345).text);

    }

    /*
     * Test apply(Object value) with a Date as parameter
     */
    @Test
    void testApplyObjectDate() throws ParseException {
        CellFormat cf1 = CellFormat.getInstance("m/d/yyyy");
        SimpleDateFormat sdf1 = new SimpleDateFormat("M/d/y", Locale.ROOT);
        sdf1.setTimeZone(TimeZone.getTimeZone("CET"));
        Date date1 = sdf1.parse("01/11/2012");
        assertEquals("1/11/2012", cf1.apply(date1).text);
    }

    @Test
    void testApplyCellForDateFormatWithConditions() throws Exception {

        // Create a workbook, row and cell to test with
        Workbook wb = new HSSFWorkbook();
        Sheet sheet = wb.createSheet();
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);

        CellFormat cf = CellFormat.getInstance("[<1]hh:mm:ss AM/PM;[>=1]dd/mm/yyyy hh:mm:ss AM/PM;General");

        cell.setCellValue(0.5);
        assertEquals("12:00:00 PM", cf.apply(cell).text);

        cell.setCellValue(1.5);
        assertEquals("01/01/1900 12:00:00 PM", cf.apply(cell).text);

        cell.setCellValue(-1);
        assertEquals(_255_POUND_SIGNS, cf.apply(cell).text);

        wb.close();
    }

    /*
     * Test apply(Object value) with a String as parameter
     */
    @Test
    void testApplyObjectString() {

        CellFormat cf = CellFormat.getInstance("0.00");

        assertEquals("abc", cf.apply("abc").text);

    }

    /*
     * Test apply(Object value) with a Boolean as parameter
     */
    @Test
    void testApplyObjectBoolean() {

        CellFormat cf1 = CellFormat.getInstance("0");
        CellFormat cf2 = CellFormat.getInstance("General");
        CellFormat cf3 = CellFormat.getInstance("@");

        assertEquals("TRUE", cf1.apply(true).text);
        assertEquals("FALSE", cf2.apply(false).text);
        assertEquals("TRUE", cf3.apply(true).text);

    }

    @Test
    void testSimpleFractionFormat() throws IOException {
        CellFormat cf1 = CellFormat.getInstance("# ?/?");
        // Create a workbook, row and cell to test with
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            Cell cell = row.createCell(0);
            cell.setCellValue(123456.6);
            //System.out.println(cf1.apply(cell).text);
            assertEquals("123456 3/5", cf1.apply(cell).text);
        }
    }

    @Test
    void testFractionDenominatorDigitsCapped() {
        // more than 9 denominator digits overflowed an int and the format threw when applied;
        // Excel gives the same fraction however many digits there are, but pads to every '?'
        for (int digits : new int[]{9, 10, 20}) {
            String q = "?".repeat(digits);
            String pad = " ".repeat(digits - 1);
            assertEquals("3 " + pad + "1/4" + pad, CellFormat.getInstance("# " + q + "/" + q).apply(3.25).text);
        }

        // a value with a long denominator gets the same fraction past 9 digits (POI's differs from Excel's for PI)
        String nine = CellFormat.getInstance("# ?????????/?????????").apply(Math.PI).text.trim();
        for (int digits : new int[]{10, 20}) {
            String q = "?".repeat(digits);
            String text = CellFormat.getInstance("# " + q + "/" + q).apply(Math.PI).text;
            assertEquals(nine.replaceAll(" +", " "), text.trim().replaceAll(" +", " "));
        }
    }

    @Test
    void testImproperFractionTooLarge() {
        // the numerator does not fit in an int
        assertEquals("6000000001/2", CellFormat.getInstance("?/?").apply(3e9 + 0.5).text);
        assertEquals("4000000008/16", CellFormat.getInstance("?/16").apply(2.5e8 + 0.5).text);
        assertEquals("100000000000000000000/1", CellFormat.getInstance("?/?").apply(1e20).text);
        assertEquals("6000000001=/=2 ", CellFormat.getInstance("??\\=/=??").apply(3e9 + 0.5).text);
        assertEquals("3000000000 1/2", CellFormat.getInstance("# ?/?").apply(3e9 + 0.5).text);
    }

    @Test
    void testFractionWholeNumberAboveLongMax() {
        assertEquals("100000000000000000000    ", CellFormat.getInstance("# ?/?").apply(1e20).text);
        assertEquals("-100000000000000000000    ", CellFormat.getInstance("# ?/?").apply(-1e20).text);
    }

    @Test
    void testImproperFractionNumeratorOverflow() {
        // the numerator overflows an int long before the denominator reaches 9 digits;
        // Excel's =TEXT(value, "?????????/?????????") gives these results too
        CellFormat cf = CellFormat.getInstance("?????????/?????????");
        assertEquals("202510/81", cf.apply(2500.123456789).text.trim());
        assertEquals("2100000000/1", cf.apply(2100000000.12345).text.trim());
    }

    @Test
    void testImproperFractionNumeratorOverflowExcelDenominator() {
        // Excel's =TEXT(300000.707106781, "?????????/?????????") gives 2435705741/8119
        CellFormat cf = CellFormat.getInstance("?????????/?????????");
        assertEquals("2435705741/8119", cf.apply(300000.707106781).text.trim());
    }

    @Test
    void testFractionWithZeroRemainder() {
        // the continued fraction for this value has a zero remainder, which used to overflow
        assertEquals("   1/324", CellFormat.getInstance("# ???/???").apply(0.00308641975308642).text);
        assertEquals("0    ", CellFormat.getInstance("# ?/?").apply(0.00308641975308642).text);
    }

    @Test
    void testQuotedCurrencyLiterals() {
        assertEquals("[$x]1234", CellFormat.getInstance(Locale.US, "\"[$x]\"0").apply(1234).text);
        assertEquals("[$x]1234", CellFormat.getInstance(Locale.US, "\\[$x]0").apply(1234).text);
        assertEquals("[$x]x1234[$x]",
                CellFormat.getInstance(Locale.US, "\"[$x]\"[$x]0\"[$x]\"").apply(1234).text);
    }

    @Test
    void testAccountingFormats() {
        char pound = '\u00A3';
        char euro  = '\u20AC';

        // Accounting -> 0 decimal places, default currency symbol
        String formatDft = "_-\"$\"* #,##0_-;\\-\"$\"* #,##0_-;_-\"$\"* \"-\"_-;_-@_-";
        // Accounting -> 0 decimal places, US currency symbol
        String formatUS  = "_-[$$-409]* #,##0_ ;_-[$$-409]* -#,##0 ;_-[$$-409]* \"-\"_-;_-@_-";
        // Accounting -> 0 decimal places, UK currency symbol
        String formatUK  = "_-[$"+pound+"-809]* #,##0_-;\\-[$"+pound+"-809]* #,##0_-;_-[$"+pound+"-809]* \"-\"??_-;_-@_-";
        // French style accounting, euro sign comes after not before
        String formatFR  = "_-#,##0* [$"+euro+"-40C]_-;\\-#,##0* [$"+euro+"-40C]_-;_-\"-\"??* [$"+euro+"-40C] _-;_-@_-";

        // R English (South Africa) style accounting, R currency symbol and 4-digit locale specifier
        String formatSA = "_-[$R-1C09]* #,##0_-;\\-[$R-1C09]* #,##0_-;_-[$R-1C09]* \"-\"??_-;_-@_-";
        // USD style accounting, USD currency symbol without -xxx or -xxxx locale specifier
        String formatUSD = "_([$USD]\\ * #,##0_);_([$USD]\\ * \\(#,##0\\);_([$USD]\\ * \"-\"??_);_(@_)";

        // Has +ve, -ve and zero rules
        CellFormat cfDft = CellFormat.getInstance(formatDft);
        CellFormat cfUS  = CellFormat.getInstance(formatUS);
        CellFormat cfUK  = CellFormat.getInstance(formatUK);
        CellFormat cfFR  = CellFormat.getInstance(formatFR);

        CellFormat cfSA  = CellFormat.getInstance(formatSA);
        CellFormat cfUSD = CellFormat.getInstance(formatUSD);

        // For +ve numbers, should be Space + currency symbol + spaces + whole number with commas + space
        // (Except French, which is mostly reversed...)
        assertEquals(" $   12 ", cfDft.apply(12.33).text);
        assertEquals(" $   12 ",  cfUS.apply(12.33).text);
        assertEquals(" "+pound+"   12 ", cfUK.apply(12.33).text);
        assertEquals(" 12   "+euro+" ", cfFR.apply(12.33).text);

        assertEquals(" R   12 ", cfSA.apply(Double.valueOf(12.33)).text);
        assertEquals(" USD    12 ", cfUSD.apply(Double.valueOf(12.33)).text);

        assertEquals(" $   16,789 ", cfDft.apply(16789.2).text);
        assertEquals(" $   16,789 ",  cfUS.apply(16789.2).text);
        assertEquals(" "+pound+"   16,789 ", cfUK.apply(16789.2).text);
        assertEquals(" 16,789   "+euro+" ", cfFR.apply(16789.2).text);

        assertEquals(" R   16,789 ", cfSA.apply(Double.valueOf(16789.2)).text);
        assertEquals(" USD    16,789 ", cfUSD.apply(Double.valueOf(16789.2)).text);

        // For -ve numbers, gets a bit more complicated...
        assertEquals("-$   12 ", cfDft.apply(-12.33).text);
        assertEquals(" $   -12 ",  cfUS.apply(-12.33).text);
        assertEquals("-"+pound+"   12 ", cfUK.apply(-12.33).text);
        assertEquals("-12   "+euro+" ", cfFR.apply(-12.33).text);

        assertEquals("-R   12 ", cfSA.apply(Double.valueOf(-12.33)).text);
        assertEquals(" USD    (12)", cfUSD.apply(Double.valueOf(-12.33)).text);

        assertEquals("-$   16,789 ", cfDft.apply(-16789.2).text);
        assertEquals(" $   -16,789 ",  cfUS.apply(-16789.2).text);
        assertEquals("-"+pound+"   16,789 ", cfUK.apply(-16789.2).text);
        assertEquals("-16,789   "+euro+" ", cfFR.apply(-16789.2).text);

        assertEquals("-R   16,789 ", cfSA.apply(Double.valueOf(-16789.2)).text);
        assertEquals(" USD    (16,789)", cfUSD.apply(Double.valueOf(-16789.2)).text);

        // For zero, should be Space + currency symbol + spaces + Minus + spaces
        assertEquals(" $   - ", cfDft.apply((double) 0).text);
        assertEquals(" $   - ", cfUS.apply((double) 0).text);
        // "-"?? is the minus and a space for each '?' (bug 62242)
        assertEquals(" "+pound+"   -   ", cfUK.apply((double) 0).text);
        assertEquals(" -     "+euro+"  ", cfFR.apply((double) 0).text);
        assertEquals(" R   -   ", cfSA.apply((double) 0).text);
        assertEquals(" USD    -   ", cfUSD.apply((double) 0).text);
    }

    @Test
    void testThreePartComplexFormat1() {
        // verify a rather complex format found e.g. in http://wahl.land-oberoesterreich.gv.at/Downloads/bp10.xls
        CellFormatPart posPart = new CellFormatPart("[$-F400]h:mm:ss\\ AM/PM");
        assertNotNull(posPart);
        assertEquals("1:00:12 AM", posPart.apply(new Date(12345)).text);

        CellFormatPart negPart = new CellFormatPart("[$-F40]h:mm:ss\\ AM/PM");
        assertNotNull(negPart);
        assertEquals("1:00:12 AM", posPart.apply(new Date(12345)).text);

        //assertNotNull(new CellFormatPart("_-* \"\"??_-;_-@_-"));

        CellFormat instance = CellFormat.getInstance("[$-F400]h:mm:ss\\ AM/PM;[$-F40]h:mm:ss\\ AM/PM;_-* \"\"??_-;_-@_-");
        assertNotNull(instance);
        assertEquals("1:00:12 AM", instance.apply(new Date(12345)).text);
    }

    @Test
    void testThreePartComplexFormat2() {
        // verify a rather complex format found e.g. in http://wahl.land-oberoesterreich.gv.at/Downloads/bp10.xls
        CellFormatPart posPart = new CellFormatPart("dd/mm/yyyy");
        assertNotNull(posPart);
        assertEquals("01/01/1970", posPart.apply(new Date(12345)).text);

        CellFormatPart negPart = new CellFormatPart("dd/mm/yyyy");
        assertNotNull(negPart);
        assertEquals("01/01/1970", posPart.apply(new Date(12345)).text);

        //assertNotNull(new CellFormatPart("_-* \"\"??_-;_-@_-"));

        CellFormat instance = CellFormat.getInstance("dd/mm/yyyy;dd/mm/yyyy;_-* \"\"??_-;_-@_-");
        assertNotNull(instance);
        assertEquals("01/01/1970", instance.apply(new Date(12345)).text);
    }

    @Test
    void testBug62865() {
        CellFormat cf = CellFormat.getInstance("\"ca. \"0");
        assertEquals("ca. 5", cf.apply((double) 5).text);
    }

    /**
     * Bug 62242: '?' shows a space for an insignificant zero, including an integer part of zero
     */
    @Test
    void testBug62242() {
        CellFormat cf = CellFormat.getInstance("_ * #,##0.00_ ;_ * \\-#,##0.00_ ;_ * \"-\"??_ ;_ @_");
        assertEquals("    -   ", cf.apply((double) 0).text);

        assertEquals("  ", CellFormat.getInstance("??").apply((double) 0).text);
        assertEquals(" 5", CellFormat.getInstance("??").apply((double) 5).text);

        cf = CellFormat.getInstance("_-[$£-809]* \"-\"??_-");
        assertEquals(" £   -   ", cf.apply((double) 0).text);
        cf = CellFormat.getInstance("_-[$£-809]* \"-\"??_-a");
        assertEquals(" £   -   a", cf.apply((double) 0).text);

        // '#' shows nothing for it, '0' shows the 0
        assertEquals("", CellFormat.getInstance("#").apply((double) 0).text);
        assertEquals(".50", CellFormat.getInstance("#.00").apply(0.5).text);
        assertEquals(" .5 ", CellFormat.getInstance("?.??").apply(0.5).text);
        assertEquals("0.50", CellFormat.getInstance("0.00").apply(0.5).text);
        assertEquals("0", CellFormat.getInstance("0").apply((double) 0).text);
    }

    @Test
    void testNamedColors() {
        // Make sure we have all standard named colors defined
        // and are returned as non-null regardless of case
        Stream.of("black", "white", "red", "green", "blue", "yellow", "magenta", "cyan",
                "Black", "White", "Red", "Green", "Blue", "Yellow", "Magenta", "Cyan",
                "BLACK", "WHITE", "RED", "GREEN", "BLUE", "YELLOW", "MAGENTA", "CYAN")
                .map(CellFormatPart::getColor)
                .forEach(Assertions::assertNotNull);
    }

    @Test
    void testIndexedColorsExist() {
        // Make sure the standard indexed colors are returned correctly and regardless of case
        for (int i = 0; i < 56; ++i) {
            assertNotNull(CellFormatPart.getColor("Color " + (i + 1)));
            assertNotNull(CellFormatPart.getColor("COLOR" + (i + 1)));
            assertNotNull(CellFormatPart.getColor("color" + (i + 1)));
        }
    }

    @Test
    void verifyNamedColors() {
        assertEquals(new Color(0x000000), CellFormatPart.getColor("Black"));
        assertEquals(new Color(0xFFFFFF), CellFormatPart.getColor("white"));
        assertEquals(new Color(0xFF0000), CellFormatPart.getColor("RED"));
        assertEquals(new Color(0x00FF00), CellFormatPart.getColor("Green"));
        assertEquals(new Color(0x0000FF), CellFormatPart.getColor("blue"));
        assertEquals(new Color(0xFFFF00), CellFormatPart.getColor("YELLOW"));
        assertEquals(new Color(0xFF00FF), CellFormatPart.getColor("Magenta"));
        assertEquals(new Color(0x00FFFF), CellFormatPart.getColor("cyan"));
    }

    @Test
    void verifyIndexedColors() {
        assertEquals(CellFormatPart.getColor("Color1"), CellFormatPart.getColor("black"));
        assertEquals(CellFormatPart.getColor("color2"), CellFormatPart.getColor("white"));
        assertEquals(CellFormatPart.getColor("Color3"), CellFormatPart.getColor("red"));
        assertEquals(CellFormatPart.getColor("color4"), CellFormatPart.getColor("green"));
        assertEquals(CellFormatPart.getColor("Color5"), CellFormatPart.getColor("blue"));
        assertEquals(CellFormatPart.getColor("color6"), CellFormatPart.getColor("yellow"));
        assertEquals(CellFormatPart.getColor("Color7"), CellFormatPart.getColor("magenta"));
        assertEquals(CellFormatPart.getColor("color8"), CellFormatPart.getColor("cyan"));
        assertEquals(new Color(0x800000), CellFormatPart.getColor("Color9"));
        assertEquals(new Color(0x008000), CellFormatPart.getColor("color10"));
        assertEquals(new Color(0x000080), CellFormatPart.getColor("Color11"));
        assertEquals(new Color(0x808000), CellFormatPart.getColor("color12"));
        assertEquals(new Color(0x800080), CellFormatPart.getColor("Color13"));
        assertEquals(new Color(0x008080), CellFormatPart.getColor("color14"));
        assertEquals(new Color(0xC0C0C0), CellFormatPart.getColor("Color15"));
        assertEquals(new Color(0x808080), CellFormatPart.getColor("color16"));
        assertEquals(new Color(0x9999FF), CellFormatPart.getColor("Color17"));
        assertEquals(new Color(0x993366), CellFormatPart.getColor("COLOR18"));
        assertEquals(new Color(0xFFFFCC), CellFormatPart.getColor("Color19"));
        assertEquals(new Color(0xCCFFFF), CellFormatPart.getColor("color20"));
        assertEquals(new Color(0x660066), CellFormatPart.getColor("Color21"));
        assertEquals(new Color(0xFF8080), CellFormatPart.getColor("COLOR22"));
        assertEquals(new Color(0x0066CC), CellFormatPart.getColor("Color23"));
        assertEquals(new Color(0xCCCCFF), CellFormatPart.getColor("color24"));
        assertEquals(new Color(0x000080), CellFormatPart.getColor("Color25"));
        assertEquals(new Color(0xFF00FF), CellFormatPart.getColor("color26"));
        assertEquals(new Color(0xFFFF00), CellFormatPart.getColor("Color27"));
        assertEquals(new Color(0x00FFFF), CellFormatPart.getColor("COLOR28"));
        assertEquals(new Color(0x800080), CellFormatPart.getColor("Color29"));
        assertEquals(new Color(0x800000), CellFormatPart.getColor("color30"));
        assertEquals(new Color(0x008080), CellFormatPart.getColor("Color31"));
        assertEquals(new Color(0x0000FF), CellFormatPart.getColor("Color32"));
        assertEquals(new Color(0x00CCFF), CellFormatPart.getColor("Color33"));
        assertEquals(new Color(0xCCFFFF), CellFormatPart.getColor("Color34"));
        assertEquals(new Color(0xCCFFCC), CellFormatPart.getColor("Color35"));
        assertEquals(new Color(0xFFFF99), CellFormatPart.getColor("Color36"));
        assertEquals(new Color(0x99CCFF), CellFormatPart.getColor("Color37"));
        assertEquals(new Color(0xFF99CC), CellFormatPart.getColor("Color38"));
        assertEquals(new Color(0xCC99FF), CellFormatPart.getColor("Color39"));
        assertEquals(new Color(0xFFCC99), CellFormatPart.getColor("Color40"));
        assertEquals(new Color(0x3366FF), CellFormatPart.getColor("Color41"));
        assertEquals(new Color(0x33CCCC), CellFormatPart.getColor("Color42"));
        assertEquals(new Color(0x99CC00), CellFormatPart.getColor("Color43"));
        assertEquals(new Color(0xFFCC00), CellFormatPart.getColor("Color44"));
        assertEquals(new Color(0xFF9900), CellFormatPart.getColor("Color45"));
        assertEquals(new Color(0xFF6600), CellFormatPart.getColor("Color46"));
        assertEquals(new Color(0x666699), CellFormatPart.getColor("Color47"));
        assertEquals(new Color(0x969696), CellFormatPart.getColor("Color48"));
        assertEquals(new Color(0x003366), CellFormatPart.getColor("Color49"));
        assertEquals(new Color(0x339966), CellFormatPart.getColor("Color50"));
        assertEquals(new Color(0x003300), CellFormatPart.getColor("Color51"));
        assertEquals(new Color(0x333300), CellFormatPart.getColor("Color52"));
        assertEquals(new Color(0x993300), CellFormatPart.getColor("Color53"));
        assertEquals(new Color(0x993366), CellFormatPart.getColor("Color54"));
        assertEquals(new Color(0x333399), CellFormatPart.getColor("Color55"));
        assertEquals(new Color(0x333333), CellFormatPart.getColor("Color56"));
    }

    @Test
    void testColorsInWorkbook() throws IOException {
        // Create a workbook, row and cell to test with
        try (Workbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            Row row = sheet.createRow(0);
            Cell cell = row.createCell(0);
            CellFormatResult result;
            CellFormat cf = CellFormat.getInstance(
                    "[GREEN]#,##0.0;[RED]\\(#,##0.0\\);[COLOR22]\"===\";[COLOR 8]\\\"@\\\"");

            cell.setCellValue(100.0);
            result = cf.apply(cell);
            assertEquals("100.0", result.text);
            assertEquals(result.textColor, CellFormatPart.getColor("color 4"));

            cell.setCellValue(-50.0);
            result = cf.apply(cell);
            assertEquals("(50.0)", result.text);
            assertEquals(result.textColor, CellFormatPart.getColor("red"));

            cell.setCellValue("foo");
            result = cf.apply(cell);
            assertEquals("\"foo\"", result.text);
            assertEquals(result.textColor, CellFormatPart.getColor("cyan"));

            cell.setCellValue(0.0);
            result = cf.apply(cell);
            assertEquals("===", result.text);
            assertEquals(result.textColor, CellFormatPart.getColor("color 22"));
        }
    }

    @Test
    void testElapsedSecondsRound() {
        CellFormatPart part = new CellFormatPart("[h]\\h m\\m s\\s");
        assertNotNull(part);
        assertEquals("0h 0m 9s", part.apply(0.0001).text);
    }

    /**
     * The format cache must not keep a format string nobody refers to any more: a cached {@code CellFormat}
     * refers to its own format string, which used to keep the weak key of its entry reachable forever.
     */
    @Test
    void testCacheReleasesUnusedFormats() throws InterruptedException {
        String format = "0.00;-0.00;\"cache-" + System.nanoTime() + "\"";
        WeakReference<String> key = new WeakReference<>(format);
        assertNotNull(CellFormat.getInstance(Locale.ROOT, format));
        format = null;
        for (int i = 0; i < 50 && key.get() != null; i++) {
            System.gc();
            Thread.sleep(10);
        }
        assertNull(key.get(), "the format cache keeps a format string that is no longer used");
    }

    /**
     * 54686_fraction_formats.xls was saved by Excel, and 54686_fraction_formats.txt has the text that
     * Excel shows for its cells (exported as tab delimited text). Check all the fraction columns, with
     * up to 9 digit denominators ("# ?/?" to "#\\ ??/?????????") and fixed denominators ("#\\ ?/4"),
     * including the spaces that the '?' placeholders give.
     */
    @Test
    void testFractionsMatchExcel() throws IOException {
        try (Workbook wb = HSSFTestDataSamples.openSampleWorkbook("54686_fraction_formats.xls");
             BufferedReader reader = Files.newBufferedReader(
                     HSSFTestDataSamples.getSampleFile("54686_fraction_formats.txt").toPath(), LocaleUtil.CHARSET_1252)) {
            Sheet sheet = wb.getSheetAt(0);
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            // skip the header row
            reader.readLine();
            int checked = 0;
            String line;
            for (int i = 1; (line = reader.readLine()) != null && i <= sheet.getLastRowNum(); i++) {
                String[] truths = line.split("\t", -1);
                Row row = sheet.getRow(i);
                // the 1Digit to Tika-1132 columns
                for (int j = 3; j <= 12 && j < truths.length; j++) {
                    Cell cell = row.getCell(j);
                    CellValue cellValue = cell == null ? null : evaluator.evaluate(cell);
                    if (cellValue == null || cellValue.getCellType() != CellType.NUMERIC) {
                        continue;
                    }
                    String format = cell.getCellStyle().getDataFormatString();
                    double value = cellValue.getNumberValue();
                    String actual = CellFormat.getInstance(format).apply(value).text;
                    // the export does not have the trailing spaces of the last column
                    assertEquals(truths[j].replaceAll(" +$", ""), actual.replaceAll(" +$", ""),
                            "row " + i + ", format " + format + ", value " + value);
                    checked++;
                }
            }
            assertTrue(checked > 3000);
        }
    }

    @Test
    void testApplyNPE() throws ParseException {
        CellFormat cf1 = CellFormat.getInstance("broken format balsk\"§$%Q\"§$)U");
        SimpleDateFormat sdf1 = new SimpleDateFormat("M/d/y", Locale.ROOT);
        sdf1.setTimeZone(TimeZone.getTimeZone("CET"));
        Date date1 = sdf1.parse("01/11/2012");
        assertThrows(IllegalStateException.class,
                () -> cf1.apply(date1));
    }

    @Test
    void testApplyNPE2() {
        String format = "1sm/#]ê?ÿþ/&TD[Á";

        CellFormat cellFormat = CellFormat.getInstance(Locale.ROOT, format);

        assertThrows(IllegalArgumentException.class,
                () -> cellFormat.apply(Double.parseDouble("-2.0579980172405396E-35")));
    }

    @Test
    void testApplyNPE3() {
        CellFormat cellFormat = CellFormat.getInstance(Locale.ROOT, ";@\u007F??.???@;['@|';??");

        assertThrows(IllegalStateException.class,
                () -> cellFormat.apply(0.0d));
    }

    @Test
    void testApplyNPE4() {
        CellFormat cellFormat = CellFormat.getInstance(Locale.ROOT, "y*S_#1\u0000y*\u0000\by*\u0000\n\u0000");

        CellFormatResult result = cellFormat.apply(-0.0d);
        // exact outcome may depend on current year, do not depend on it here
        assertNotNull(result);
    }

    @Test
    void testApplyClassCaseException() {
        CellFormat cellFormat = CellFormat.getInstance(Locale.ENGLISH, "|;x;\b̼;\bS\n1\\E]\\E]S[S]S[$-S]");

        assertThrows(IllegalArgumentException.class,
                () -> cellFormat.apply(""));
    }

    /** A single section with a text placeholder formats text, as in Excel. */
    @Test
    void testSingleTextSectionFormatsText() {
        assertEquals("ID: Mixer-01", CellFormat.getInstance("\"ID: \"@").apply("Mixer-01").text);
        assertEquals("HelloHello", CellFormat.getInstance("@@").apply("Hello").text);
        assertEquals("Mixer-01 text", CellFormat.getInstance("@\" text\"").apply("Mixer-01").text);

        CellFormatResult colored = CellFormat.getInstance("[Red]@").apply("Mixer-01");
        assertEquals("Mixer-01", colored.text);
        assertEquals(CellFormatPart.getColor("red"), colored.textColor);
    }

    /** A format with only a text section shows numbers as General, as in Excel. */
    @Test
    void testSingleTextSectionLeavesNumbersUnchanged() {
        assertEquals("12.5", CellFormat.getInstance("\"ID: \"@").apply(12.5).text);
        assertEquals("-12.5", CellFormat.getInstance("\"ID: \"@").apply(-12.5).text);
        assertEquals("0", CellFormat.getInstance("@@").apply(0.0).text);
    }

    /** A last section with a text placeholder is the text section, not a number section, as in Excel. */
    @Test
    void testLastTextSectionOfTwoOrThree() {
        CellFormat two = CellFormat.getInstance("0.00;\"t: \"@");
        assertEquals("1.50", two.apply(1.5).text);
        assertEquals("-1.50", two.apply(-1.5).text);
        assertEquals("0.00", two.apply(0.0).text);
        assertEquals("t: abc", two.apply("abc").text);

        CellFormat three = CellFormat.getInstance("0.0;(0.0);@\" text\"");
        assertEquals("1.5", three.apply(1.5).text);
        assertEquals("(1.5)", three.apply(-1.5).text);
        assertEquals("0.0", three.apply(0.0).text);
        assertEquals("abc text", three.apply("abc").text);

        // the date section is the only number section, so a negative number is not a valid date
        CellFormat date = CellFormat.getInstance("yyyy-mm-dd;@");
        assertEquals("2025-08-04", date.apply(AUG_4_2025_22_21_15).text);
        assertEquals(255, date.apply(-1.0).text.length());
        assertEquals("abc", date.apply("abc").text);
    }

    /** A section of literal text only is a number section: it formats numbers and leaves text unchanged. */
    @Test
    void testLiteralOnlySectionIsANumberSection() {
        assertEquals("n/a", CellFormat.getInstance("\"n/a\"").apply(12.5).text);
        assertEquals("abc", CellFormat.getInstance("\"n/a\"").apply("abc").text);
        assertEquals("abc", CellFormat.getInstance("\"user@host\"").apply("abc").text);
        assertEquals("abc", CellFormat.getInstance("\\@").apply("abc").text);

        CellFormat three = CellFormat.getInstance("\"TRUE\";\"FALSE\";\"ZERO\"");
        assertEquals("TRUE", three.apply(1.0).text);
        assertEquals("FALSE", three.apply(-1.0).text);
        assertEquals("ZERO", three.apply(0.0).text);
        assertEquals("abc", three.apply("abc").text);
    }

    /** A single section without a text placeholder leaves text unchanged, as in Excel. */
    @Test
    void testSingleNumberSectionLeavesTextUnchanged() {
        assertEquals("Mixer-01", CellFormat.getInstance("0.00").apply("Mixer-01").text);
        assertEquals("Mixer-01", CellFormat.getInstance("yyyy-mm-dd").apply("Mixer-01").text);
        assertEquals("Mixer-01", CellFormat.getInstance("@").apply("Mixer-01").text);
    }

    /** 2025-08-04 22:21:15 */
    private static final double AUG_4_2025_22_21_15 = 45873 + (22 * 3600 + 21 * 60 + 15) / 86400.0;

    /** A number in a date section is an Excel serial date. */
    @Test
    void testNumberInDateSection() {
        assertEquals("2025-08-04 22:21:15",
                CellFormat.getInstance("yyyy-mm-dd hh:mm:ss").apply(AUG_4_2025_22_21_15).text);
        assertEquals("04.08.2025 22:21", CellFormat.getInstance("dd.mm.yyyy hh:mm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("10:21 P", CellFormat.getInstance("h:mm A/P").apply(AUG_4_2025_22_21_15).text);
        assertEquals("2025-08-04 22:21:15.000",
                CellFormat.getInstance("yyyy-mm-dd hh:mm:ss.000").apply(AUG_4_2025_22_21_15).text);
        assertEquals("2025-08-04", CellFormat.getInstance("yyyy-mm-dd;\"neg\";\"zero\"").apply(AUG_4_2025_22_21_15).text);
    }

    /** Rounding the fraction of a second carries into the seconds, minutes and hours. Expected texts are from Excel. */
    @Test
    void testFractionOfSecondCarries() {
        double time = 0.3709953503703704; // 8:54:13.998
        assertEquals("54:14.0", CellFormat.getInstance(Locale.US, "mm:ss.0").apply(time).text);
        assertEquals("54:14.00", CellFormat.getInstance(Locale.US, "mm:ss.00").apply(time).text);
        assertEquals("54:13.998", CellFormat.getInstance(Locale.US, "mm:ss.000").apply(time).text);
        assertEquals("0:00:00.0", CellFormat.getInstance(Locale.US, "h:mm:ss.0").apply(0.9999999).text);
        assertEquals("59:59.99", CellFormat.getInstance(Locale.US, "mm:ss.00").apply(0.9999999).text);
        // the value is rounded once, not to milliseconds first: this is 0.94999997 seconds
        assertEquals("00:00.9", CellFormat.getInstance(Locale.US, "mm:ss.0").apply(0.00001099537).text);
        assertEquals("1:43:06", CellFormat.getInstance(Locale.US, "h:mm:ss").apply(6186.4996 / 86400).text);
        // a date is rounded in the same way
        Date date = DateUtil.getJavaDate(time);
        assertEquals("54:14.0", CellFormat.getInstance(Locale.US, "mm:ss.0").apply(date).text);
    }

    /** A Date in an elapsed or number section is formatted as its serial number, as in Excel. */
    @Test
    void testDateInElapsedAndNumberSections() {
        Date oneDayOneHour = DateUtil.getJavaDate(1 + 1 / 24.0, false, LocaleUtil.getUserTimeZone(), true);
        assertEquals("25:00:00", CellFormat.getInstance("[h]:mm:ss").apply(oneDayOneHour).text);

        Date aug4 = DateUtil.getJavaDate(AUG_4_2025_22_21_15, false, LocaleUtil.getUserTimeZone(), true);
        assertEquals("45873.93", CellFormat.getInstance("0.00").apply(aug4).text);
    }

    /** 125:30:10 */
    private static final double ELAPSED_125_30_10 = 5.2292824074;

    /** Elapsed time is rounded as a whole, so the rounding carries into hours and minutes, as in Excel. */
    @Test
    void testElapsedTimeRoundsAsAWhole() {
        assertEquals("27:30:00", CellFormat.getInstance("[h]:mm:ss").apply(1.145833).text);
        assertEquals("24:00:00", CellFormat.getInstance("[h]:mm:ss").apply(0.999999).text);
        assertEquals("125:30:10", CellFormat.getInstance("[h]:mm:ss").apply(ELAPSED_125_30_10).text);
        assertEquals("7530:10", CellFormat.getInstance("[mm]:ss").apply(ELAPSED_125_30_10).text);
        assertEquals("451810.00", CellFormat.getInstance("[ss].00").apply(ELAPSED_125_30_10).text);
        assertEquals("75.25", CellFormat.getInstance("[ss].00").apply(75.25 / 86400).text);
        assertEquals("-25:00:00", CellFormat.getInstance("[h]:mm:ss").apply(-1.041667).text);
    }

    /** Multi-section codes with elapsed sections, also through DataFormatter. */
    @Test
    void testMultiSectionElapsedFormat() {
        String format = "[h]:mm:ss;\"<0\";\"0\";@\" h\"";
        CellFormat cf = CellFormat.getInstance(format);
        assertEquals("125:30:10", cf.apply(ELAPSED_125_30_10).text);
        assertEquals("<0", cf.apply(-ELAPSED_125_30_10).text);
        assertEquals("0", cf.apply(0.0).text);
        assertEquals("27:30:00", cf.apply(1.145833).text);
        assertEquals("Mixer-01 h", cf.apply("Mixer-01").text);

        org.apache.poi.ss.usermodel.DataFormatter formatter = new org.apache.poi.ss.usermodel.DataFormatter(Locale.US);
        assertEquals("125:30:10", formatter.formatRawCellContents(ELAPSED_125_30_10, -1, format));
        assertEquals("<0", formatter.formatRawCellContents(-ELAPSED_125_30_10, -1, format));
    }

    /** Hours and minutes are not rounded up when no smaller unit is shown; only the seconds are rounded. */
    @Test
    void testElapsedTimeTruncatesHoursAndMinutes() {
        double oneThirtyFortyFive = (3600 + 30 * 60 + 45) / 86400.0;
        assertEquals("1:30", CellFormat.getInstance("[h]:mm").apply(oneThirtyFortyFive).text);
        assertEquals("1", CellFormat.getInstance("[h]").apply(1.6 / 24).text);
        assertEquals("1", CellFormat.getInstance("[m]").apply(90 / 86400.0).text);
        assertEquals("90", CellFormat.getInstance("[m]").apply(1.5 / 24).text);
        assertEquals("2:00", CellFormat.getInstance("[h]:mm").apply(2 / 24.0).text);
        assertEquals("-1:30", CellFormat.getInstance("[h]:mm").apply(-oneThirtyFortyFive).text);
        // the same as DataFormatter
        assertEquals("1:30", new org.apache.poi.ss.usermodel.DataFormatter(Locale.US)
                .formatRawCellContents(oneThirtyFortyFive, -1, "[h]:mm"));
    }

    /** Zero and times without a day are serial dates like any other number: 1900 date windowing, not 1904. */
    @Test
    void testSmallNumbersInDateSection() {
        assertEquals("1899-12-31 00:00", CellFormat.getInstance("yyyy-mm-dd hh:mm").apply(0.0).text);
        assertEquals("1899-12-31 06:00", CellFormat.getInstance("yyyy-mm-dd hh:mm").apply(0.25).text);
        assertEquals("1900-01-01 00:00", CellFormat.getInstance("yyyy-mm-dd hh:mm").apply(1.0).text);
        assertEquals("0:00", CellFormat.getInstance("h:mm").apply(0.0).text);
        assertEquals("18:00", CellFormat.getInstance("h:mm").apply(0.75).text);
    }

    /** A number that is not a valid date is shown as #s in a date section, as for a cell and as in Excel. */
    @Test
    void testNegativeNumberInDateSection() {
        String invalid = CellFormat.getInstance("yyyy-mm-dd").apply(-1.0).text;
        assertEquals(255, invalid.length());
        assertEquals("", invalid.replace("#", ""));
        assertEquals(invalid, CellFormat.getInstance("h:mm").apply(-0.25).text);
        assertEquals(invalid, CellFormat.getInstance("[Red]yyyy-mm-dd").apply(-1.0).text);

        // a negative number is still formatted by a number or elapsed section
        assertEquals("-1.00", CellFormat.getInstance("0.00").apply(-1.0).text);
        assertEquals("-24:00:00", CellFormat.getInstance("[h]:mm:ss").apply(-1.0).text);

        // the formatter itself has no text to fall back to
        assertThrows(IllegalArgumentException.class,
                () -> new CellDateFormatter("yyyy-mm-dd").formatValue(new StringBuffer(), -1.0));
    }

    /** A cached format converts a number in the time zone it prints in, whatever the user time zone is by then. */
    @Test
    void testNumberInDateSectionAfterTimeZoneChange() {
        TimeZone userTimeZone = LocaleUtil.getUserTimeZone();
        try {
            LocaleUtil.setUserTimeZone(TimeZone.getTimeZone("UTC"));
            CellFormat cf = CellFormat.getInstance(Locale.US, "yyyy/mm/dd hh:mm:ss");
            assertEquals("2025/08/04 22:21:15", cf.apply(AUG_4_2025_22_21_15).text);

            LocaleUtil.setUserTimeZone(TimeZone.getTimeZone("Asia/Tokyo"));
            assertEquals("2025/08/04 22:21:15", cf.apply(AUG_4_2025_22_21_15).text);
        } finally {
            LocaleUtil.setUserTimeZone(userTimeZone);
        }
    }

    /** Only the "mmmmm" months of a format are shortened, and three or more "m" are a month even next to a time. */
    @Test
    void testMonthInitialWithOtherMonths() {
        assertEquals("A August", CellFormat.getInstance("mmmmm mmmm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("August A", CellFormat.getInstance("mmmm mmmmm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("Aug-A-08", CellFormat.getInstance("mmm-mmmmm-mm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("22:A", CellFormat.getInstance("hh:mmmmm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("A:15", CellFormat.getInstance("mmmmm:ss").apply(AUG_4_2025_22_21_15).text);
        assertEquals("22:21 A", CellFormat.getInstance("hh:mm mmmmm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("A 21:15", CellFormat.getInstance("mmmmm mm:ss").apply(AUG_4_2025_22_21_15).text);
        // a Date is formatted the same way
        Date aug4 = DateUtil.getJavaDate(AUG_4_2025_22_21_15, false, LocaleUtil.getUserTimeZone(), true);
        assertEquals("A August", CellFormat.getInstance("mmmmm mmmm").apply(aug4).text);
    }

    /** An empty format has no sections: it used to fail with an IndexOutOfBoundsException. */
    @Test
    void testEmptyFormat() {
        CellFormat cf = CellFormat.getInstance(Locale.US, "");
        assertEquals("12.5", cf.apply(12.5).text);
        assertEquals("-3", cf.apply(-3.0).text);
        assertEquals("0", cf.apply(0.0).text);
        assertEquals("abc", cf.apply("abc").text);
    }

    /**
     * A section with a color and/or a condition but no format specification is shown as General in that color:
     * it used to be dropped, so that the format failed with an IllegalStateException for the section's values.
     */
    @Test
    void testSectionWithoutSpecification() {
        CellFormat cf = CellFormat.getInstance(Locale.US, "0;[Red]");
        assertEquals("3", cf.apply(2.5).text);
        assertNull(cf.apply(2.5).textColor);
        CellFormatResult negative = cf.apply(-2.5);
        assertEquals(CellFormat.getInstance(Locale.US, "0;[Red]General").apply(-2.5).text, negative.text);
        assertEquals(Color.RED, negative.textColor);

        CellFormatResult single = CellFormat.getInstance(Locale.US, "[Blue]").apply(12.5);
        assertEquals("12.5", single.text);
        assertEquals(Color.BLUE, single.textColor);

        // a condition only, and a color with a condition
        assertEquals("12.5", CellFormat.getInstance(Locale.US, "[>10];0.00").apply(12.5).text);
        assertEquals("2.50", CellFormat.getInstance(Locale.US, "[>10];0.00").apply(2.5).text);
        CellFormatResult both = CellFormat.getInstance(Locale.US, "[Red][>10];0.00").apply(12.5);
        assertEquals("12.5", both.text);
        assertEquals(Color.RED, both.textColor);

        // the zero and the text section
        assertEquals("0", CellFormat.getInstance(Locale.US, "0.0;-0.0;[Red]").apply(0.0).text);
        CellFormatResult text = CellFormat.getInstance(Locale.US, "0;-0;0;[Red]").apply("abc");
        assertEquals("abc", text.text);
        assertEquals(Color.RED, text.textColor);

        // the part itself
        assertEquals(CellFormatType.GENERAL, new CellFormatPart(Locale.US, "[Red]").getCellFormatType());
    }

    /** "m" is the minutes only right after the hours or right before the seconds, as in Excel. */
    @Test
    void testMonthAfterTime() {
        assertEquals("22:21 04/08/2025", CellFormat.getInstance("hh:mm dd/mm/yyyy").apply(AUG_4_2025_22_21_15).text);
        assertEquals("22:21:15 08-04", CellFormat.getInstance("hh:mm:ss mm-dd").apply(AUG_4_2025_22_21_15).text);
        assertEquals("04/08/2025 22:21", CellFormat.getInstance("dd/mm/yyyy hh:mm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("08 22:21 08", CellFormat.getInstance("mm hh:mm mm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("10:21 PM 8", CellFormat.getInstance("h:mm AM/PM m").apply(AUG_4_2025_22_21_15).text);
    }

    /** "mmmmm" is the first letter of the month, as in Excel. */
    @Test
    void testMonthInitial() {
        assertEquals("A", CellFormat.getInstance("mmmmm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("A 2025", CellFormat.getInstance("mmmmm yyyy").apply(AUG_4_2025_22_21_15).text);
        assertEquals("Aug", CellFormat.getInstance("mmm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("August", CellFormat.getInstance("mmmm").apply(AUG_4_2025_22_21_15).text);
        assertEquals("08", CellFormat.getInstance("mm").apply(AUG_4_2025_22_21_15).text);
    }

    /** A decimal point before any digit placeholder is still the decimal point, as in Excel. */
    @Test
    void testLeadingDecimalPoint() {
        assertEquals(".50", CellFormat.getInstance(".00").apply(0.5).text);
        assertEquals("12.50", CellFormat.getInstance(".00").apply(12.5).text);
        assertEquals("-.50", CellFormat.getInstance(".00").apply(-0.5).text);
        assertEquals(".00", CellFormat.getInstance(".00").apply(0.0).text);
        assertEquals(".5", CellFormat.getInstance(".##").apply(0.5).text);
        assertEquals("25.0%", CellFormat.getInstance(".0%").apply(0.25).text);
        assertEquals("$.75", CellFormat.getInstance("\"$\".00").apply(0.75).text);
    }

    /** An empty section shows nothing, as in Excel: 0;-0;;@ hides zeros and ;;; hides every value. */
    @Test
    void testEmptySections() {
        CellFormat hideZeros = CellFormat.getInstance("0;-0;;@");
        assertEquals("3", hideZeros.apply(2.5).text);
        assertEquals("-1", hideZeros.apply(-1.0).text);
        assertEquals("", hideZeros.apply(0.0).text);
        assertEquals("abc", hideZeros.apply("abc").text);

        CellFormat hideAll = CellFormat.getInstance(";;;");
        assertEquals("", hideAll.apply(5.0).text);
        assertEquals("", hideAll.apply(-5.0).text);
        assertEquals("", hideAll.apply(0.0).text);
        assertEquals("", hideAll.apply("abc").text);

        assertEquals("", CellFormat.getInstance("0;-0;").apply(0.0).text);
        assertEquals("7", CellFormat.getInstance("0;-0;").apply(7.0).text);
        assertEquals("", CellFormat.getInstance("0;").apply(-3.0).text);
        assertEquals("", CellFormat.getInstance(";-0").apply(5.0).text);
        assertEquals("-5", CellFormat.getInstance(";-0").apply(-5.0).text);
        assertEquals("", CellFormat.getInstance("[Red]0;;").apply(0.0).text);
        // a semicolon in quotes does not separate sections
        assertEquals("a;b 5", CellFormat.getInstance("\"a;b \"0").apply(5.0).text);
    }

    /** As Excel shows them: the point is the decimal point even when no digit follows it directly. */
    @Test
    void testDecimalPointBeforeText() {
        assertEquals("Nr5. 000", CellFormat.getInstance("\"Nr\". 000").apply(5.0).text);
        assertEquals("Nr. 500", CellFormat.getInstance("\"Nr\". 000").apply(0.5).text);
        assertEquals("...5", CellFormat.getInstance("...0").apply(0.5).text);
        assertEquals("12...5", CellFormat.getInstance("...0").apply(12.5).text);
        // a quoted / does not change how the point is read
        assertEquals(".50 m/s", CellFormat.getInstance(".00 \"m/s\"").apply(0.5).text);
    }

    /** In scientific and fraction formats a leading point is left as text. */
    @Test
    void testLeadingPointInScientificAndFraction() {
        assertEquals(".5E+0", CellFormat.getInstance(".0E+0").apply(5.0).text);
        assertEquals(".E+5", CellFormat.getInstance(".E+0").apply(5.0).text);
        assertEquals("./5", CellFormat.getInstance("./0").apply(5.0).text);
        assertEquals(". 5/1", CellFormat.getInstance(". ?/?").apply(5.0).text);
    }

    /** A / is a fraction when a denominator follows it, also when other text comes before the denominator. */
    @Test
    void testLeadingPointInFractionWithTextBeforeDenominator() {
        assertEquals(CellFormat.getInstance("\"x\" ?/\\ ?").apply(0.5).text.replace('x', '.'),
                CellFormat.getInstance(". ?/\\ ?").apply(0.5).text);
        // no denominator follows: the point is the decimal point
        assertEquals(".50/", CellFormat.getInstance(".00/").apply(0.5).text);
        // a / in a format with a decimal point is text: it used to fail with a StringIndexOutOfBoundsException
        assertEquals("0.50/", CellFormat.getInstance("0.00/").apply(0.5).text);
        assertEquals("12.50/x", CellFormat.getInstance("0.00/\"x\"").apply(12.5).text);
    }

    /** Before any digit placeholder an e is text: after a leading point it failed to parse. */
    @Test
    void testLetterEAfterLeadingPoint() {
        assertEquals("5. eur 0", CellFormat.getInstance(". \"eur\" 0").apply(5.0).text);
        assertEquals(CellFormat.getInstance(". \"eur\" 0").apply(5.0).text,
                CellFormat.getInstance(". eur 0").apply(5.0).text);
        assertEquals(" eur 5", CellFormat.getInstance(" eur 0").apply(5.0).text);
    }

    /** A separator after the text section does not add a section: the text section stays the last one. */
    @Test
    void testSeparatorAfterTextSection() {
        CellFormat text = CellFormat.getInstance("@;");
        assertEquals("-5", text.apply(-5.0).text);
        assertEquals("5", text.apply(5.0).text);
        assertEquals("abc", text.apply("abc").text);

        CellFormat numberAndText = CellFormat.getInstance("0;\"t: \"@;");
        assertEquals("-5", numberAndText.apply(-5.0).text);
        assertEquals("t: abc", numberAndText.apply("abc").text);

        CellFormat four = CellFormat.getInstance("0;-0;\"z\";\"t: \"@;");
        assertEquals("z", four.apply(0.0).text);
        assertEquals("t: abc", four.apply("abc").text);
        // a section of text only is a number section, so the separator after it adds an empty section
        assertEquals("", CellFormat.getInstance("\"n\";").apply(-5.0).text);
    }

    /** The handler made without a format leaves a leading point as text, as it always did. */
    @Test
    void testPartHandlerWithoutFormat() {
        CellNumberPartHandler handler = new CellNumberPartHandler();
        CellFormatPart.parseFormat(".00", CellFormatType.NUMBER, handler);
        assertNull(handler.getDecimalPoint());
        assertEquals(2, handler.getSpecials().size());
    }

    /** A ; taken by \\; _; or *; is not a section separator. */
    @Test
    void testSemicolonThatIsNotASeparator() {
        assertEquals("-3;", CellFormat.getInstance("0\\;").apply(-3.0).text);
        assertEquals("0;", CellFormat.getInstance("0\\;").apply(0.0).text);
        assertEquals("0", CellFormat.getInstance("0;-0\\;").apply(0.0).text);
        assertEquals("-3;", CellFormat.getInstance("0;-0\\;").apply(-3.0).text);
        assertEquals("-3 ", CellFormat.getInstance("0_;").apply(-3.0).text);
        assertTrue(CellFormat.getInstance("0*;").apply(5.0).text.startsWith("5;"));
        assertEquals("", CellFormat.getInstance("0\\;;").apply(-3.0).text);
    }

    /** As in Excel, a section with only a color or condition shows the value as General. */
    @Test
    void testSectionWithoutFormatText() {
        CellFormatResult red = CellFormat.getInstance("0;[Red]").apply(-3.5);
        assertEquals("3.5", red.text);
        assertEquals(CellFormatPart.NAMED_COLORS.get("red"), red.textColor);
        assertEquals("0.5", CellFormat.getInstance("[Red]").apply(0.5).text);
        assertEquals("12.5", CellFormat.getInstance("[>5];0").apply(12.5).text);
        assertEquals("abc", CellFormat.getInstance("0;-0;0;[Red]").apply("abc").text);
    }

    /** General with text around it showed the word General instead of the number (github-1625). */
    @Test
    void testGeneralWithText() {
        assertEquals("Kd 4711", CellFormat.getInstance(Locale.US, "\"Kd \"General").apply(4711.0).text);
        assertEquals("Kd 12.5", CellFormat.getInstance(Locale.US, "\"Kd \"General").apply(12.5).text);
        assertEquals("Kd 4711", CellFormat.getInstance(Locale.US, "\"Kd \"GENERAL").apply(4711.0).text);
        assertEquals("Kd 4711", CellFormat.getInstance(Locale.US, "\\K\\d General").apply(4711.0).text);
        assertEquals("12.5 units", CellFormat.getInstance(Locale.US, "General\" units\"").apply(12.5).text);
        assertEquals("a 1.23457E+12 b",
                CellFormat.getInstance(Locale.US, "\"a \"General\" b\"").apply(1234567890123.0).text);
        assertEquals(" 4711 ", CellFormat.getInstance(Locale.US, "_(General_)").apply(4711.0).text);
        // the sign comes first, as for "Kd "0
        assertEquals("-Kd 3", CellFormat.getInstance(Locale.US, "\"Kd \"General").apply(-3.0).text);
        assertEquals("-(3)", CellFormat.getInstance(Locale.US, "(General)").apply(-3.0).text);
        assertEquals("0.5%", CellFormat.getInstance(Locale.US, "General%").apply(0.5).text);

        CellFormatResult red = CellFormat.getInstance(Locale.US, "[Red]\"Kd \"General").apply(4711.0);
        assertEquals("Kd 4711", red.text);
        assertEquals(CellFormatPart.NAMED_COLORS.get("red"), red.textColor);

        // in sections
        CellFormat sections = CellFormat.getInstance(Locale.US, "\"Kd \"General;\"neg \"General;\"zero \"General;\"text \"@");
        assertEquals("Kd 3", sections.apply(3.0).text);
        assertEquals("neg 3", sections.apply(-3.0).text);
        assertEquals("zero 0", sections.apply(0.0).text);
        assertEquals("text abc", sections.apply("abc").text);
        assertEquals("-3", CellFormat.getInstance(Locale.US, "General;-General").apply(-3.0).text);
        assertEquals("neg 3", CellFormat.getInstance(Locale.US, "0.00;\"neg \"General").apply(-3.0).text);
        assertEquals("big 4711",
                CellFormat.getInstance(Locale.US, "[>100]\"big \"General;\"small \"General").apply(4711.0).text);

        // text is shown as it is
        assertEquals("abc", CellFormat.getInstance(Locale.US, "\"Kd \"General").apply("abc").text);
        // a quoted General is text, and one with a digit placeholder is as it was
        assertEquals("General", CellFormat.getInstance(Locale.US, "\"General\"").apply(3.0).text);
        assertEquals("General 3", CellFormat.getInstance(Locale.US, "\"General \"0").apply(3.0).text);
    }
}
