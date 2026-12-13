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

package org.apache.poi.ss.formula;

import static org.apache.poi.POITestCase.assertContains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.atp.AnalysisToolPak;
import org.apache.poi.ss.formula.eval.FunctionEval;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.function.FunctionMetadataRegistry;
import org.apache.poi.ss.formula.functions.FreeRefFunction;
import org.apache.poi.ss.formula.functions.Function;
import org.junit.jupiter.api.Test;

/**
 * Tests the replacement of functions that POI implements. The functions are shared by all the tests of the
 * JVM, so each test restores what it replaces.
 */
class TestReplaceFunction {

    private static final Function REPLACEMENT = (args, row, column) -> new NumberEval(123);
    private static final FreeRefFunction ATP_REPLACEMENT = (args, ec) -> new NumberEval(456);

    private static double evaluate(String formula) throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFCell cell = wb.createSheet().createRow(0).createCell(0);
            cell.setCellFormula(formula);
            return new HSSFFormulaEvaluator(wb).evaluate(cell).getNumberValue();
        }
    }

    private static Function original(String name) {
        return FunctionEval.getBasicFunction(FunctionMetadataRegistry.getFunctionByName(name).getIndex());
    }

    @Test
    void testBuiltIn() throws IOException {
        Function original = original("TANH");
        try {
            WorkbookEvaluator.registerFunction("TANH", REPLACEMENT, true);
            assertEquals(123, evaluate("TANH(0)"));
            // a replacement is not replaced by accident
            assertThrows(IllegalArgumentException.class,
                    () -> WorkbookEvaluator.registerFunction("TANH", original));
            assertSame(REPLACEMENT, original("TANH"));
        } finally {
            WorkbookEvaluator.registerFunction("TANH", original, true);
        }
        assertEquals(0, evaluate("TANH(0)"));
    }

    @Test
    void testSumOfOneArgument() throws IOException {
        // it has a token of its own
        Function original = original("SUM");
        try {
            FunctionEval.registerFunction("SUM", REPLACEMENT, true);
            assertEquals(123, evaluate("SUM(B1:B2)"));
            assertEquals(123, evaluate("SUM(1,2)"));
        } finally {
            FunctionEval.registerFunction("SUM", original, true);
        }
        assertEquals(3, evaluate("SUM(1,2)"));
    }

    @Test
    void testOffset() throws IOException {
        // the evaluator calls the implementation of POI in a way of its own
        Function original = original("OFFSET");
        try {
            FunctionEval.registerFunction("OFFSET", REPLACEMENT, true);
            assertEquals(123, evaluate("OFFSET(B1,1,1)"));
        } finally {
            FunctionEval.registerFunction("OFFSET", original, true);
        }
    }

    @Test
    void testNotForced() {
        Function original = original("TANH");
        assertThrows(IllegalArgumentException.class, () -> FunctionEval.registerFunction("TANH", REPLACEMENT, false));
        assertSame(original, original("TANH"));
    }

    @Test
    void testFunctionsThatCannotBeReplaced() throws IOException {
        for (String name : new String[]{"IF", "CHOOSE", "INDIRECT"}) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> FunctionEval.registerFunction(name, REPLACEMENT, true));
            assertContains(e.getMessage(), "cannot be replaced");
            assertThrows(IllegalArgumentException.class, () -> FunctionEval.registerFunction(name, REPLACEMENT));
        }
        assertEquals(2, evaluate("IF(FALSE,1,2)"));
    }

    @Test
    void testUnknownFunctions() {
        // BEEP is in the Cetab, with the index that COUNT has in the built-in functions
        Function count = original("COUNT");
        for (String name : new String[]{"SUMXXX", "BEEP"}) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> FunctionEval.registerFunction(name, REPLACEMENT, true));
            assertContains(e.getMessage(), "Unknown function: " + name);
        }
        assertSame(count, original("COUNT"));
        assertThrows(IllegalArgumentException.class, () -> FunctionEval.registerFunction("ISODD", REPLACEMENT, true));
        assertThrows(IllegalArgumentException.class, () -> FunctionEval.registerFunction("TANH", null, true));
    }

    @Test
    void testCetabFunctions() {
        // every one is refused, whatever its index
        int found = 0;
        for (int i = 0; i < 1000; i++) {
            String name;
            try {
                if (FunctionMetadataRegistry.getCetabFunctionByIndex(i) == null) {
                    continue;
                }
                name = FunctionMetadataRegistry.getCetabFunctionByIndex(i).getName();
            } catch (ArrayIndexOutOfBoundsException e) {
                break;
            }
            if (FunctionMetadataRegistry.getFunctionByName(name)
                    != FunctionMetadataRegistry.getCetabFunctionByIndex(i)) {
                // a built-in function has this name too
                continue;
            }
            found++;
            assertThrows(IllegalArgumentException.class,
                    () -> FunctionEval.registerFunction(name, REPLACEMENT, true), name);
        }
        assertTrue(found > 100);
    }

    @Test
    void testAnalysisToolPak() throws IOException {
        FreeRefFunction original = AnalysisToolPak.instance.findFunction("DELTA");
        try {
            WorkbookEvaluator.registerFunction("DELTA", ATP_REPLACEMENT, true);
            assertEquals(456, evaluate("DELTA(1,1)"));
        } finally {
            WorkbookEvaluator.registerFunction("DELTA", original, true);
        }
        assertEquals(1, evaluate("DELTA(1,1)"));
    }

    @Test
    void testNamesOfAnalysisToolPak() throws IOException {
        for (String name : new String[]{"lowerCase.Function", "_xlfn.LOWERCASE.FUNCTION"}) {
            try {
                AnalysisToolPak.registerFunction(name, ATP_REPLACEMENT, true);
                assertTrue(AnalysisToolPak.isATPFunction(name));
                assertEquals(456, evaluate("LOWERCASE.FUNCTION(1)"));
                // it is registered, so it is not registered again by accident
                assertThrows(IllegalArgumentException.class,
                        () -> AnalysisToolPak.registerFunction(name, ATP_REPLACEMENT));
            } finally {
                AnalysisToolPak.registerFunction(name, null, true);
            }
            assertFalse(AnalysisToolPak.isATPFunction(name));
            assertNull(AnalysisToolPak.instance.findFunction(name));
        }
        assertTrue(AnalysisToolPak.isATPFunction("delta"));
    }
}
