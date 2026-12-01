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
     * A1:A10 and 2 in B1:B10.
     */
    private static Cell createFormulaCell(Workbook workbook, String formula) {
        Sheet s1 = workbook.createSheet("S1");
        s1.createRow(0).createCell(0).setCellValue(1);
        Sheet s2 = workbook.createSheet("S2");
        for (int i = 0; i < 10; i++) {
            Row row = s2.createRow(i);
            row.createCell(0).setCellValue(1);
            row.createCell(1).setCellValue(2);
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
            assertEquals(expected, cell.getNumericCellValue(), 0);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "INDEX(A:A,65537); #REF!",
        "INDEX(A5:A65536,65533); #REF!",
        "SUMIFS(S2!B:B,S1!A1:A5,1); #VALUE!",
        "COUNTIFS(S1!A:A,1,S2!A1:A5,1); #VALUE!",
        "SUMPRODUCT(S1!A:A,S2!B1:B5); #VALUE!"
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
