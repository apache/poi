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

package org.apache.poi.ss.tests.formula.functions;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * XSSF-specific tests for the {@code OFFSET} function, including row indices above
 * {@link Short#MAX_VALUE} (32,767) (follow-up to Bug #66614).
 */
class TestOffset {
    @Test
    void testOffsetRowGreaterThan32767() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Sheet1");
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            Cell formula = sheet.createRow(2).createCell(0);

            // the first row and column that a short cannot index
            sheet.createRow(32768).createCell(0).setCellValue(111);
            formula.setCellFormula("OFFSET(A1, 32768, 0)");
            assertEquals(111, evaluator.evaluate(formula).getNumberValue(), 0);

            sheet.createRow(40000).createCell(1).setCellValue(222);
            formula.setCellFormula("SUM(OFFSET(B1, 40000, 0, 2, 1))");
            evaluator.clearAllCachedResultValues();
            assertEquals(222, evaluator.evaluate(formula).getNumberValue(), 0);

            // the last row and column of EXCEL2007 (row 1,048,575, col 16,383)
            sheet.createRow(1048575).createCell(16383).setCellValue(999);
            formula.setCellFormula("OFFSET(A1, 1048575, 16383)");
            evaluator.clearAllCachedResultValues();
            assertEquals(999, evaluator.evaluate(formula).getNumberValue(), 0);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // beyond the last row only, beyond the last column only, beyond both
        "OFFSET(A1, 1048576, 0)", "OFFSET(A1, 0, 16384)", "OFFSET(A1, 1048576, 16384)",
        // an area that starts within the sheet and ends beyond it
        "OFFSET(A1, 1048575, 0, 2, 1)", "OFFSET(A1, 0, 16383, 1, 2)",
        "OFFSET(A1, -1, 0)", "OFFSET(A1, 0, -1)"
    })
    void testOffsetOutOfBounds(String formula) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Cell cell = wb.createSheet("Sheet1").createRow(2).createCell(0);
            cell.setCellFormula(formula);
            CellValue result = wb.getCreationHelper().createFormulaEvaluator().evaluate(cell);
            assertEquals(CellType.ERROR, result.getCellType());
            assertEquals(FormulaError.REF.getCode(), result.getErrorValue());
        }
    }
}
