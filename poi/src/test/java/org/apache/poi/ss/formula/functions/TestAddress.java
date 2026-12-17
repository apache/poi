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

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

final class TestAddress {

    @Test
    void testAddress() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

        String formulaText = "ADDRESS(1,2)";
        confirmResult(fe, cell, formulaText, "$B$1");

        formulaText = "ADDRESS(1,2,)";                  // with explicitly empty third parameter
        confirmResult(fe, cell, formulaText, "$B$1");

        formulaText = "ADDRESS(22,44)";
        confirmResult(fe, cell, formulaText, "$AR$22");

        formulaText = "ADDRESS(1,1)";
        confirmResult(fe, cell, formulaText, "$A$1");

        formulaText = "ADDRESS(1,128)";
        confirmResult(fe, cell, formulaText, "$DX$1");

        formulaText = "ADDRESS(1,512)";
        confirmResult(fe, cell, formulaText, "$SR$1");

        formulaText = "ADDRESS(1,1000)";
        confirmResult(fe, cell, formulaText, "$ALL$1");

        formulaText = "ADDRESS(1,10000)";
        confirmResult(fe, cell, formulaText, "$NTP$1");

        formulaText = "ADDRESS(2,3)";
        confirmResult(fe, cell, formulaText, "$C$2");

        formulaText = "ADDRESS(2,3,2)";
        confirmResult(fe, cell, formulaText, "C$2");

        formulaText = "ADDRESS(2,3,2,,\"EXCEL SHEET\")";
        confirmResult(fe, cell, formulaText, "'EXCEL SHEET'!C$2");

        formulaText = "ADDRESS(2,3,3,TRUE,\"[Book1]Sheet1\")";
        confirmResult(fe, cell, formulaText, "'[Book1]Sheet1'!$C2");
    }

    @Test
    void testR1C1Style() {
        HSSFWorkbook wb = new HSSFWorkbook();
        HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
        HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);

        // examples from the Excel documentation of ADDRESS
        confirmResult(fe, cell, "ADDRESS(2,3,1,FALSE)", "R2C3");
        confirmResult(fe, cell, "ADDRESS(2,3,2,FALSE)", "R2C[3]");
        confirmResult(fe, cell, "ADDRESS(2,3,3,FALSE)", "R[2]C3");
        confirmResult(fe, cell, "ADDRESS(2,3,4,FALSE)", "R[2]C[3]");
        confirmResult(fe, cell, "ADDRESS(2,3,1,FALSE,\"[Book1]Sheet1\")", "'[Book1]Sheet1'!R2C3");
        confirmResult(fe, cell, "ADDRESS(2,3,1,FALSE,\"EXCEL SHEET\")", "'EXCEL SHEET'!R2C3");

        confirmResult(fe, cell, "ADDRESS(22,44,,FALSE)", "R22C44");
        confirmResult(fe, cell, "ADDRESS(22,44,1,0)", "R22C44");
        confirmResult(fe, cell, "ADDRESS(22,44,1,1)", "$AR$22");
        confirmResult(fe, cell, "ADDRESS(22,44,1,TRUE)", "$AR$22");
        confirmResult(fe, cell, "ADDRESS(22,44,1,)", "$AR$22");
        confirmResult(fe, cell, "ADDRESS(22,44,4,,\"Sheet1\")", "Sheet1!AR22");
        // a reference to a blank cell counts as FALSE, unlike an empty argument
        confirmResult(fe, cell, "ADDRESS(22,44,1,Z50)", "R22C44");

        cell.setCellFormula("ADDRESS(22,44,1,\"abc\")");
        fe.notifyUpdateCell(cell);
        assertEquals(FormulaError.VALUE.getCode(), fe.evaluate(cell).getErrorValue());
    }

    private static void confirmResult(HSSFFormulaEvaluator fe, HSSFCell cell, String formulaText,
                                      String expectedResult) {
        cell.setCellFormula(formulaText);
        fe.notifyUpdateCell(cell);
        CellValue result = fe.evaluate(cell);
        assertEquals(CellType.STRING, result.getCellType());
        assertEquals(expectedResult, result.getStringValue());
    }
}
