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
package org.apache.poi.xssf;

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertString;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;

import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFFormulaEvaluator;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

/**
 * Testcase for function FILTER()
 */
class TestXSSFFilterFunction {

    // https://bz.apache.org/bugzilla/show_bug.cgi?id=65643
    @Test
    void testFilter() throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, "Tom", "East", 500);
            addRow(sheet, 1, "Sue", "West", 1200);
            addRow(sheet, 2, "Bob", "East", 1500);
            XSSFFormulaEvaluator fe = new XSSFFormulaEvaluator(wb);
            XSSFCell cell = sheet.getRow(0).createCell(5);
            assertString(fe, cell, "FILTER(A1:C3,B1:B3=\"West\",\"\")", "Sue");
            assertEquals("FILTER(A1:C3,B1:B3=\"West\",\"\")", cell.getCellFormula());
            // as Excel writes it
            assertDouble(fe, cell, "SUM(_xlfn._xlws.FILTER(C1:C3,B1:B3=\"East\"))", 2000);
        }
    }
}
