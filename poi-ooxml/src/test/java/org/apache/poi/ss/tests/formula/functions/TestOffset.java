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

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

/**
 XSSF-specific tests for the {@code OFFSET} function, including row indices above {@link Short#MAX_VALUE} (32,767)
 (follow-up to Bug #66614).
 */

public class TestOffset {
    @Test
    void testOffsetRowGreaterThan32767() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Sheet1");

// test max valid EXCEL2007 indices (row 1,048,575, col 16,383)
            Cell deepCell = sheet.createRow(1048575).createCell(16383);
            deepCell.setCellValue(999);
            Cell deepFormula = sheet.createRow(2).createCell(0);
            deepFormula.setCellFormula("OFFSET(A1, 1048575, 16383)");
            FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            assertEquals(999, evaluator.evaluate(deepFormula).getNumberValue(), 0);
// Test out-of-bounds EXCEL2007 indices (row 1,048,576, col 16,384 -> #REF!)
            deepFormula.setCellFormula("OFFSET(A1, 1048576, 16384)");
            evaluator.clearAllCachedResultValues();
            CellValue outOfBoundsResult = evaluator.evaluate(deepFormula);
            assertEquals(CellType.ERROR, outOfBoundsResult.getCellType());
            assertEquals(FormulaError.REF.getCode(), outOfBoundsResult.getErrorValue());
        }
    }
}
