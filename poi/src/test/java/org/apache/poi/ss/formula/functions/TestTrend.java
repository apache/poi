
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

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link Trend}
 */
final class TestTrend {

    private static final String DATA = "{1,2,4,8,16},{0,5,2,5,3},1";
    private static final double THROUGH_ORIGIN = 1.6825396825396823;
    // slope 13/18, intercept 6.2 - 3 * 13/18
    private static final double WITH_CONSTANT = 6.2 - 2 * 13.0 / 18.0;
    private static final double TOLERANCE = 1e-14;

    @Test
    void testConstArgument() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            addRow(sheet, 0, 0, 1, true, null);
            HSSFFormulaEvaluator fe = new HSSFFormulaEvaluator(wb);
            HSSFCell cell = sheet.getRow(0).createCell(12);
            assertDouble(fe, cell, "TREND(" + DATA + ")", WITH_CONSTANT, TOLERANCE);
            assertDouble(fe, cell, "TREND(" + DATA + ",TRUE)", WITH_CONSTANT, TOLERANCE);
            assertDouble(fe, cell, "TREND(" + DATA + ",FALSE)", THROUGH_ORIGIN, TOLERANCE);
            // like any logical argument, const may be a number: 0 is FALSE, anything else TRUE
            assertDouble(fe, cell, "TREND(" + DATA + ",0)", THROUGH_ORIGIN, TOLERANCE);
            assertDouble(fe, cell, "TREND(" + DATA + ",1)", WITH_CONSTANT, TOLERANCE);
            assertDouble(fe, cell, "TREND(" + DATA + ",2)", WITH_CONSTANT, TOLERANCE);
            // or a cell reference; an empty cell is FALSE
            assertDouble(fe, cell, "TREND(" + DATA + ",A1)", THROUGH_ORIGIN, TOLERANCE);
            assertDouble(fe, cell, "TREND(" + DATA + ",B1)", WITH_CONSTANT, TOLERANCE);
            assertDouble(fe, cell, "TREND(" + DATA + ",C1)", WITH_CONSTANT, TOLERANCE);
            assertDouble(fe, cell, "TREND(" + DATA + ",D1)", THROUGH_ORIGIN, TOLERANCE);
            // an empty const is the same as leaving it out (checked in Excel)
            assertDouble(fe, cell, "TREND(" + DATA + ",)", WITH_CONSTANT, TOLERANCE);
            assertError(fe, cell, "TREND(" + DATA + ",\"abc\")", FormulaError.VALUE);
        }
    }
}
