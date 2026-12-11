/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.ss.formula;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFName;
import org.apache.poi.hssf.usermodel.HSSFRow;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.NotImplementedException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.OperandResolver;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.functions.FreeRefFunction;
import org.apache.poi.ss.formula.udf.DefaultUDFFinder;
import org.apache.poi.ss.formula.udf.UDFFinder;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.util.CellReference;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TestFormulaEval {

    @Test
    void testCircularRef() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            HSSFRow row = sheet.createRow(0);
            HSSFCell cell = row.createCell(0);
            cell.setCellFormula("A1");
            HSSFFormulaEvaluator formulaEvaluator = wb.getCreationHelper().createFormulaEvaluator();
            // the following assert should probably be NUMERIC not ERROR (from testing in Excel itself)
            assertEquals(CellType.ERROR, formulaEvaluator.evaluateFormulaCell(cell));

            cell.setCellFormula(null);
            formulaEvaluator.notifyUpdateCell(cell);
            //the following assert should probably be BLANK not ERROR
            assertEquals(CellType.ERROR, cell.getCellType());
        }
    }

    @Test
    void testCircularRef2() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            HSSFRow row = sheet.createRow(0);
            HSSFCell cell0 = row.createCell(0);
            HSSFCell cell1 = row.createCell(1);
            cell0.setCellFormula("B1");
            cell1.setCellFormula("A1");
            HSSFFormulaEvaluator formulaEvaluator = wb.getCreationHelper().createFormulaEvaluator();
            formulaEvaluator.evaluateAll();

            cell0.setCellFormula(null);
            cell1.setCellFormula(null);
            formulaEvaluator.notifyUpdateCell(cell0);
            formulaEvaluator.notifyUpdateCell(cell1);
            //the following asserts should probably be BLANK not ERROR
            assertEquals(CellType.ERROR, cell0.getCellType());
            assertEquals(CellType.ERROR, cell1.getCellType());
        }
    }

    @Test
    void testBug66152() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = wb.createSheet();
            HSSFRow r0 = sheet.createRow(0);
            HSSFCell c0 = r0.createCell(0);
            c0.setCellValue(1);
            HSSFCell cell = null;
            for (int i = 1; i < 1200; i++) {
                HSSFRow row = sheet.createRow(i);
                cell = row.createCell(0);
                cell.setCellFormula("SUM(A" + i + " + 1)");
            }
            HSSFFormulaEvaluator formulaEvaluator = wb.getCreationHelper().createFormulaEvaluator();
            assertEquals(CellType.NUMERIC, formulaEvaluator.evaluateFormulaCell(cell));
            assertEquals(1200, cell.getNumericCellValue());
        }
    }

    /** every cell adds one to the cell below, so that evaluateAll() comes to the end of the chain first */
    private static HSSFSheet createChain(HSSFWorkbook wb, int length) {
        HSSFSheet sheet = wb.createSheet();
        for (int i = 0; i < length; i++) {
            sheet.createRow(i).createCell(0).setCellFormula("A" + (i + 2) + "+1");
        }
        sheet.createRow(length).createCell(0).setCellValue(0);
        return sheet;
    }

    private static HSSFCell cell(HSSFSheet sheet, int rowIndex) {
        return sheet.getRow(rowIndex).getCell(0);
    }

    @Test
    void testLongChainIsUpdated() throws IOException {
        final int length = 30_000;
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = createChain(wb, length);
            HSSFFormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            evaluator.evaluateAll();
            assertEquals(length, cell(sheet, 0).getNumericCellValue());
            assertEquals(1, cell(sheet, length - 1).getNumericCellValue());

            HSSFCell input = cell(sheet, length);
            input.setCellValue(1000);
            evaluator.notifyUpdateCell(input);
            assertEquals(length + 1000, evaluator.evaluate(cell(sheet, 0)).getNumberValue());
        }
    }

    @Test
    void testLongChainOutsideCell() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            createChain(wb, 3000);
            WorkbookEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator()._getWorkbookEvaluator();
            CellReference ref = new CellReference("Sheet0", 0, 1, false, false);
            assertEquals(6001, ((NumberEval) evaluator.evaluate("SUM(A1,A1)+1", ref)).getNumberValue());
            evaluator.clearAllCachedResultValues();
            // the reference is only resolved after the evaluation has finished
            ValueEval lazy = evaluator.evaluate("A1", ref);
            assertEquals(3000, ((NumberEval) WorkbookEvaluator.dereferenceResult(lazy, 0, 1)).getNumberValue());
        }
    }

    @Test
    void testLongChainThroughName() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = createChain(wb, 3000);
            HSSFName name = wb.createName();
            name.setNameName("below");
            name.setRefersToFormula("SUM(INDIRECT(\"A\"&(ROW()+1)))");
            for (int i = 0; i < 3000; i++) {
                cell(sheet, i).setCellFormula("below+1");
            }
            HSSFFormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            assertEquals(3000, evaluator.evaluate(cell(sheet, 0)).getNumberValue());
        }
    }

    @Test
    void testLongCircularRef() throws IOException {
        final int length = 3000;
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = createChain(wb, length);
            cell(sheet, length).setCellFormula("A1+1");
            for (int row : new int[] {0, 1, 1234, length}) {
                HSSFFormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
                assertEquals(ErrorEval.CIRCULAR_REF_ERROR.getErrorCode(),
                        evaluator.evaluate(cell(sheet, row)).getErrorValue());
            }
        }
    }

    /** the last cell does not need the cell it refers to, see bug 46898 */
    @Test
    void testLongCircularRefNotUsed() throws IOException {
        final int length = 3000;
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = createChain(wb, length);
            cell(sheet, length).setCellFormula("IF(FALSE,A1,42)");
            HSSFFormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            assertEquals(length + 42, evaluator.evaluate(cell(sheet, 0)).getNumberValue());

            // here the circular reference is used, but not the error that comes of it
            cell(sheet, length).setCellFormula("IF(ISERROR(A1),42,0)");
            evaluator.clearAllCachedResultValues();
            assertEquals(length + 42, evaluator.evaluate(cell(sheet, 0)).getNumberValue());
        }
    }

    @Test
    void testLongChainException() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = createChain(wb, 250);
            wb.addToolPack(finder("fail", (args, ec) -> {
                throw new NotImplementedException("fail");
            }));
            cell(sheet, 250).setCellFormula("fail()");
            HSSFFormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            // the cell named is the one the caller asked for
            NotImplementedException e = assertThrows(NotImplementedException.class,
                    () -> evaluator.evaluate(cell(sheet, 0)));
            assertEquals("Error evaluating cell Sheet0!A1", e.getMessage());
        }
    }

    /** a user-defined function may catch or wrap anything thrown while it resolves its arguments */
    @Test
    void testLongChainFunctionCatchingThrowable() throws IOException {
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            HSSFSheet sheet = createChain(wb, 1000);
            wb.addToolPack(finder("catching", (args, ec) -> {
                try {
                    return OperandResolver.getSingleValue(args[0], ec.getRowIndex(), ec.getColumnIndex());
                } catch (Throwable t) {
                    return ErrorEval.VALUE_INVALID;
                }
            }));
            wb.addToolPack(finder("wrapping", (args, ec) -> {
                try {
                    return OperandResolver.getSingleValue(args[0], ec.getRowIndex(), ec.getColumnIndex());
                } catch (Throwable t) {
                    throw new IllegalStateException(t);
                }
            }));
            for (int i = 0; i < 1000; i++) {
                cell(sheet, i).setCellFormula((i % 2 == 0 ? "catching" : "wrapping") + "(A" + (i + 2) + ")+1");
            }
            HSSFFormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
            assertEquals(1000, evaluator.evaluate(cell(sheet, 0)).getNumberValue());
        }
    }

    private static UDFFinder finder(String name, FreeRefFunction function) {
        return new DefaultUDFFinder(new String[] {name}, new FreeRefFunction[] {function});
    }
}
