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
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests for ROW(), ROWS(), COLUMN(), COLUMNS()
 */
final class TestRowCol {

    @Test
    void testCol() {
        Function target = Column::evaluate;
        {
            ValueEval[] args = { EvalFactory.createRefEval("C5"), };
            double actual = NumericFunctionInvoker.invoke(target, args);
            assertEquals(3, actual, 0D);
        }
        {
            ValueEval[] args = { EvalFactory.createAreaEval("E2:H12", new ValueEval[44]), };
            double actual = NumericFunctionInvoker.invoke(target, args);
            assertEquals(5, actual, 0D);
        }
    }

    @Test
    void testRow() {
        Function target = RowFunc::evaluate;
        {
            ValueEval[] args = { EvalFactory.createRefEval("C5"), };
            double actual = NumericFunctionInvoker.invoke(target, args);
            assertEquals(5, actual, 0D);
        }
        {
            ValueEval[] args = { EvalFactory.createAreaEval("E2:H12", new ValueEval[44]), };
            double actual = NumericFunctionInvoker.invoke(target, args);
            assertEquals(2, actual, 0D);
        }
    }

    @Test
    void testColumns() {

        confirmColumnsFunc("A1:F1", 6, 1);
        confirmColumnsFunc("A1:C2", 3, 2);
        confirmColumnsFunc("A1:B3", 2, 3);
        confirmColumnsFunc("A1:A6", 1, 6);

        ValueEval[] args = { EvalFactory.createRefEval("C5"), };
        double actual = NumericFunctionInvoker.invoke(new Columns(), args);
        assertEquals(1, actual, 0D);
    }

    @Test
    void testRows() {

        confirmRowsFunc("A1:F1", 6, 1);
        confirmRowsFunc("A1:C2", 3, 2);
        confirmRowsFunc("A1:B3", 2, 3);
        confirmRowsFunc("A1:A6", 1, 6);

        ValueEval[] args = { EvalFactory.createRefEval("C5"), };
        double actual = NumericFunctionInvoker.invoke(new Rows(), args);
        assertEquals(1, actual, 0D);
    }

    /**
     * An area that reaches the last row of the sheet is cut short at the last row in use, which
     * is row 3 here, but ROWS counts the rows that are referred to
     */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "ROWS(A1:A65536); 65536", "ROWS(A2:A65536); 65535", "ROWS(A5:A65536); 65532",
        "ROWS(A:A); 65536", "ROWS(A:C); 65536", "ROWS(A1:A3); 3", "ROWS(A1:A10); 10",
        "COLUMNS(A5:C65536); 3", "SUM(A1:A65536); 5", "SUM(A5:A65536); 0", "SUM(A:A); 5"
    })
    void testRowsOfAreaReachingLastRow(String formula, double expected) throws IOException {
        try (Workbook workbook = new HSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            sheet.createRow(0).createCell(0).setCellValue(5);
            Cell cell = sheet.createRow(2).createCell(5);
            cell.setCellFormula(formula);

            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.NUMERIC, evaluator.evaluateFormulaCell(cell));
            assertEquals(expected, cell.getNumericCellValue(), 0);
        }
    }

    private static void confirmRowsFunc(String areaRefStr, int nCols, int nRows) {
        ValueEval[] args = { EvalFactory.createAreaEval(areaRefStr, new ValueEval[nCols * nRows]), };

        double actual = NumericFunctionInvoker.invoke(new Rows(), args);
        assertEquals(nRows, actual, 0D);
    }


    private static void confirmColumnsFunc(String areaRefStr, int nCols, int nRows) {
        ValueEval[] args = { EvalFactory.createAreaEval(areaRefStr, new ValueEval[nCols * nRows]), };

        double actual = NumericFunctionInvoker.invoke(new Columns(), args);
        assertEquals(nCols, actual, 0D);
    }
}
