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

package org.apache.poi.ss.formula.functions;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * An area that reaches the last row of the sheet, such as {@code A:A}, is cut short at the last
 * row in use, so that functions do not visit every row of the sheet. The functions that count
 * blank cells, that pick a row, or that take several ranges of the same size (which are cut short
 * at different rows when they are on different sheets) still have to give the result for the
 * whole of the area.
 */
class TestAreasReachingLastRow {

    /**
     * S1 has 1 in A1 and its last row in use is row 3, the row of the formula. S2 has 1 in
     * A1:A10, 2 in B1:B10, 1 to 10 in C1:C10 and 2, 4, 6, 8 in D1:D4. S3 has 1 to 4 in A1:A4 and 2, 4,
     * 6, 8 in B1:B4.
     */
    private static Cell createFormulaCell(Workbook workbook, String formula) {
        Sheet s1 = workbook.createSheet("S1");
        s1.createRow(0).createCell(0).setCellValue(1);
        Sheet s2 = workbook.createSheet("S2");
        for (int i = 0; i < 10; i++) {
            Row row = s2.createRow(i);
            row.createCell(0).setCellValue(1);
            row.createCell(1).setCellValue(2);
            row.createCell(2).setCellValue(i + 1);
            if (i < 4) {
                row.createCell(3).setCellValue(2 * (i + 1));
            }
        }
        Sheet s3 = workbook.createSheet("S3");
        for (int i = 0; i < 4; i++) {
            Row row = s3.createRow(i);
            row.createCell(0).setCellValue(i + 1);
            row.createCell(1).setCellValue(2 * (i + 1));
        }
        Cell cell = s1.createRow(2).createCell(10);
        cell.setCellFormula(formula);
        return cell;
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        // the blank rows after the last row in use are counted
        "COUNTBLANK(A:A); 65535",
        "COUNTBLANK(A5:A65536); 65532",
        "COUNTBLANK(S1:S2!A:A); 131061",
        "COUNTBLANK(A1:A100); 99",
        "COUNTBLANK(OFFSET(A:A,0,0)); 65535",
        "COUNTBLANK(INDEX(S1!A:B,0,2)); 65536",
        "COUNTIF(A:A,\"\"); 65535",
        "COUNTIF(A:A,\"<>x\"); 65536",
        "COUNTIF(A:A,\"<>1\"); 65535",
        "COUNTIF(A:A,\"=\"); 65535",
        "COUNTIF(A:A,\"<5\"); 1",
        "COUNTIF(A:A,\"*\"); 0",
        "COUNTIF(A:A,\"<>\"); 1",
        "COUNTIF(A:A,0); 0",
        "COUNTIFS(A:A,\"\"); 65535",
        "COUNTIFS(A:A,\"\",B:B,\"\"); 65535",
        "COUNTIFS(A:A,\"\",B:B,\"x\"); 0",
        // ranges of different sheets, which are cut short at different rows
        "COUNTIFS(S1!A:A,1,S2!A:A,1); 1",
        "COUNTIFS(S2!A:A,1,S1!A:A,\"\"); 9",
        "COUNTIFS(S2!A:A,\"\",S1!A:A,\"\"); 65526",
        "SUMIF(S1!A:A,1,S2!B:B); 2",
        "SUMIF(S1!A:A,\"\",S2!B:B); 18",
        "SUMIF(S2!A:A,1,S1!A:A); 1",
        "SUMIFS(S2!B:B,S1!A:A,1); 2",
        "SUMIFS(S2!B:B,S2!A:A,1,S1!A:A,\"\"); 18",
        "SUMIFS(S1!A:A,S2!B:B,2); 1",
        "AVERAGEIF(S1!A:A,\"\",S2!B:B); 2",
        "AVERAGEIFS(S2!B:B,S1!A:A,\"\"); 2",
        "MAXIFS(S2!B:B,S1!A:A,\"\"); 2",
        "MINIFS(S2!B:B,S1!A:A,1); 2",
        "SUMPRODUCT(S1!A:A,S2!B:B); 2",
        "SUMPRODUCT(S2!B:B,S1!A:A); 2",
        "SUMPRODUCT(S2!A:A,S2!B:B); 20",
        "SUMX2MY2(S1!A:A,S2!B:B); -3",
        "SUMXMY2(S2!B:B,S1!A:A); 1",
        // an area that was cut short and an array that was calculated from it
        "SUMPRODUCT(A:A,--(A:A=1)); 1",
        "SUMPRODUCT(--(S2!A:A=1),S2!B:B); 20",
        "SUMPRODUCT(--(A:A=\"\")); 65535",
        "SUMPRODUCT((A:A=\"\")*1); 65535",
        "SUMPRODUCT(--(A:A<>\"x\")); 65536",
        "SUMPRODUCT(--(A5:A65536=\"\")); 65532",
        "SUMPRODUCT(--(S2!A20:A65536=\"\")); 65517",
        "SUMPRODUCT(S2!A20:A65536+1); 65517",
        "SUMPRODUCT((A:A=1)*(B:B=\"\")); 1",
        "SUMPRODUCT(--(A:A=\"\"),--(B:B=\"\")); 65535",
        "SUMPRODUCT(-(-(A:A=\"\"))); 65535",
        "SUMPRODUCT((A:A&\"x\"=\"x\")*1); 65535",
        "SUMPRODUCT(A:A+1); 65537",
        "INDEX(A:A+5,100); 5",
        "INDEX(A:A+5,1); 6",
        // arrays that were calculated from ranges of different sheets
        "SUMPRODUCT((S1!A:A=1)*(S2!B:B)); 2",
        "SUMPRODUCT(S1!A:A,--(S2!B:B=2)); 1",
        "SUMPRODUCT(--(S1!A:A=\"\"),S2!B:B); 18",
        "SUMPRODUCT((S1!A:A=\"\")*(S2!A:A=\"\")); 65526",
        "SUMPRODUCT(--(S1!A:A=\"\"),--(S2!A:A=1)); 9",
        "SUMPRODUCT(A:A,IF(A:A=1,1,0)); 1",
        "SUMPRODUCT(IF(A:A=\"\",1,0)); 65535",
        "SUMPRODUCT(IF(S1!A:A=\"\",S2!B:B,0)); 18",
        // other functions that pair two ranges
        "CORREL(S3!A:A,S2!C:C); 1",
        "COVAR(S3!A:A,S3!B:B); 2.5",
        "PEARSON(S3!A:A,S3!B:B); 1",
        "SLOPE(S3!B:B,S2!C:C); 2",
        "INTERCEPT(S3!B:B,S2!C:C); 0",
        "SLOPE(S2!C:C,S3!B:B); 0.5",
        "FORECAST(5,S3!B:B,S2!C:C); 10",
        "SLOPE(S2!C1:C10,S2!D1:D10); 0.5",
        "INTERCEPT(S2!C1:C10,S2!D1:D10); 0",
        "LOOKUP(3,S3!A:A,S2!C:C); 3",
        "LOOKUP(100,S2!C:C,S3!A:A); 0",
        "LOOKUP(100,S2!C:C,S3!B:B); 0",
        "LOOKUP(4,S2!C:C,S3!B:B); 8",
        // XLOOKUP and XMATCH: a lookup or a return range that was cut short before the other one
        "XLOOKUP(3,S3!A:A,S2!C:C); 3",
        "XLOOKUP(8,S2!C:C,S3!B:B); 0",
        "XLOOKUP(8,S2!C:C,S3!B:B*2+1); 1",
        "XLOOKUP(3,S2!C:C,S3!B:B*2+1); 13",
        "XLOOKUP(1,(S3!A:A=3)*(S2!C:C=3),S2!B:B); 2",
        "XLOOKUP(99,S3!A:A,S2!C:C,-1); -1",
        "XLOOKUP(5,S3!A:A,S2!C:C,-1,-1); 4",
        // a blank cell is larger than any value
        "XLOOKUP(5,S3!A:A,S2!C:C,-1,1); 5",
        "XMATCH(5,S3!A:A,1); 5",
        "XMATCH(5,S3!A:A,1,-1); 65536",
        "XLOOKUP(0,S3!A:A,S2!C:C,-1,-1); -1",
        "XLOOKUP(3,S3!A:A,S2!C:C,-1,0,2); 3",
        "XMATCH(3,S3!A:A); 3",
        "XMATCH(5,S3!A:A,-1); 4",
        // a match in the rows that the lookup array was cut short by: the first of them, or the last
        "XLOOKUP(TRUE,S3!A:A=\"\",S2!C:C); 5",
        "XLOOKUP(TRUE,ISBLANK(S3!A:A),S2!C:C); 5",
        "XLOOKUP(TRUE,S3!A:A=\"\",S2!C:C,-1,0,-1); 0",
        "XLOOKUP(TRUE,S2!C:C=\"\",S3!A:A+1); 1",
        "XLOOKUP(TRUE,S2!C:C=\"\",S3!A:A+1,-1,0,-1); 1",
        "XMATCH(TRUE,S3!A:A=\"\"); 5",
        "XMATCH(TRUE,S3!A:A=\"\",0,-1); 65536",
        "XMATCH(TRUE,S3!A:A>2); 3",
        "XMATCH(TRUE,S3!A:A>2,0,-1); 4",
        // a column that is returned for a match in a row is not cut short
        "ROWS(XLOOKUP(1,S2!A1:C1,S2!A:C)); 65536",
        "SUM(XLOOKUP(1,S2!A1:C1,S2!A:C)); 10",
        "COUNTBLANK(XLOOKUP(1,S2!A1:C1,S2!A:C)); 65526",
        // arrays of the same size, in different places
        "XLOOKUP(3,S3!A1:A4,S2!C3:C6); 5",
        "XLOOKUP(2,S3!A1:B1,S2!C1:D1); 2",
        "XLOOKUP(2,S3!A1:B1,S2!A1:B10); 2",
        "SUM(XLOOKUP(2,S3!A1:B1,S2!A1:B10)); 20",
        "INDEX(XLOOKUP(3,S3!A1:A4,S2!A1:D4),1,4); 6",
        "SUM(XLOOKUP(3,S3!A1:A4,S2!A1:D4)); 12",
        // a single cell goes with a row or a column, and a single value
        "XLOOKUP(1,S3!A1,S3!B1); 2",
        "XLOOKUP(1,S3!A1,7); 7",
        "SUM(XLOOKUP(1,S3!A1,S2!A1:D1)); 6",
        "SUM(XLOOKUP(1,S3!A1,S2!C1:C10)); 55",
        // a search from the last item to the first one starts at the last item
        "XLOOKUP(10,S2!C1:C10,S2!C1:C10,-1,0,-1); 10",
        "XLOOKUP(4,S3!A:A,S3!B:B,-1,0,-1); 8",
        "XLOOKUP(1,S2!C1:C1,S2!B1:B1,-1,0,-1); 2",
        "XMATCH(10,S2!C1:C10,0,-1); 10",
        "XMATCH(4,S3!A:A,0,-1); 4",
        "XMATCH(1,S2!A1:A10,0,-1); 10",
        // a row after the last row in use
        "INDEX(A:A,1); 1",
        "INDEX(A:A,100); 0",
        "INDEX(A:A,65536); 0",
        "INDEX(A5:A65536,10); 0",
        "INDEX(S1!A:B,5,2); 0",
        "INDEX(S2!A:B,10,2); 2",
        "ROWS(INDEX(A:B,0,1)); 65536",
        "SUM(INDEX(A:B,0,1)); 1"
    })
    void testValue(String formula, double expected) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Cell cell = createFormulaCell(workbook, formula);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.NUMERIC, evaluator.evaluateFormulaCell(cell));
            assertEquals(expected, cell.getNumericCellValue(), 1e-9);
        }
    }

    /**
     * In an array formula, an array that is calculated from an area that was cut short has the
     * rows that the area was cut short by
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "SUM(--(A:A=\"\")); 65535",
        "SUM(IF(A:A=\"\",1,0)); 65535",
        "COUNT(A:A*1); 65536",
        "AVERAGE(A:A*65536); 1",
        "MAX(A:A+5); 6",
        "MIN(A:A+5); 5",
        "MIN(IF(A:A=\"\",7,3)); 3",
        "MAX(IF(A:A=\"\",7,3)); 7",
        "SUM(A:A+1); 65537",
        "SUM(A:A*S2!B:B); 2",
        "SUM(IF(S1!A:A=\"\",S2!B:B,0)); 18",
        "SUM(IF(S1!A:A=\"\",1,0)*(S2!A:A=\"\")); 65526",
        "IF(AND(A2:A65536=\"\"),1,0); 1",
        "IF(AND(A:A=\"\"),1,0); 0",
        "IF(OR(A:A=\"\"),1,0); 1",
        "IF(OR(A5:A65536<>\"\"),1,0); 0",
        "SUM(--ISBLANK(A:A)); 65535",
        "SUMPRODUCT(IF(A:A=\"\",1,0)); 65535"
    })
    void testArrayFormula(String formula, double expected) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Cell cell = createFormulaCell(workbook, "1");
            cell.getSheet().setArrayFormula(formula, CellRangeAddress.valueOf("K3"));
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.NUMERIC, evaluator.evaluateFormulaCell(cell));
            assertEquals(expected, cell.getNumericCellValue(), 1e-12);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "INDEX(A:A,65537); #REF!",
        "INDEX(A5:A65536,65533); #REF!",
        "SUMIFS(S2!B:B,S1!A1:A5,1); #VALUE!",
        "COUNTIFS(S1!A:A,1,S2!A1:A5,1); #VALUE!",
        "SUMPRODUCT(S1!A:A,S2!B1:B5); #VALUE!",
        // a range that is as high as the other one happens to be cut short to
        "SUMIFS(S2!B:B,S1!A1:A10,1); #VALUE!",
        "COUNTIFS(S2!A:A,1,S1!A1:A10,1); #VALUE!",
        "SUMPRODUCT(S2!B:B,S1!A1:A10); #VALUE!",
        "SUMIFS(S1!A:A,S2!A1:A3,1); #VALUE!",
        "SUMPRODUCT(S1!A:A,S2!B1:B3); #VALUE!",
        "CORREL(S3!A:A,S2!C1:C4); #N/A",
        "XLOOKUP(99,S3!A:A,S2!C:C); #N/A",
        // XLOOKUP: the lookup array and the return array have to be the same size
        "XLOOKUP(3,S3!A1:A4,S2!C1:C3); #VALUE!",
        "XLOOKUP(3,S3!A1:A4,S2!C1:C5); #VALUE!",
        "XLOOKUP(3,S3!A:A,S2!C1:C4); #VALUE!",
        "XLOOKUP(3,S3!A1:A4,S2!C:C); #VALUE!",
        "XLOOKUP(99,S3!A1:A4,S2!C1:C3,-1); #VALUE!",
        "XLOOKUP(2,S3!A1:B1,S2!A1:C1); #VALUE!",
        "XLOOKUP(3,S3!A1:A4,S2!C1); #VALUE!",
        "XLOOKUP(3,S3!A1:A4,7); #VALUE!",
        "XLOOKUP(3,S3!A1:A4,S2!A1:D1); #VALUE!",
        "XLOOKUP(3,S3!A:A,S2!C1:C10); #VALUE!",
        "XLOOKUP(1,S2!1:1,S2!A:C); #VALUE!",
        "XMATCH(99,S3!A:A); #N/A",
        "XMATCH(\"x\",S3!A:A,0,-1); #N/A"
    })
    void testError(String formula, String expected) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Cell cell = createFormulaCell(workbook, formula);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.ERROR, evaluator.evaluateFormulaCell(cell));
            assertEquals(expected, FormulaError.forInt(cell.getErrorCellValue()).getString());
        }
    }
}
