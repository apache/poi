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

import static org.apache.poi.ss.formula.functions.Frequency.histogram;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellRange;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.api.Test;

/**
 * Testcase for the function FREQUENCY(data, bins)
 */
class TestFrequency {

    @Test
    void testHistogram() {
        assertArrayEquals(new int[]{3, 2, 2, 0, 1, 1},
                histogram(
                        new double[]{11, 12, 13, 21, 29, 36, 40, 58, 69},
                        new double[]{20, 30, 40, 50, 60})
        );

        assertArrayEquals(new int[]{1, 1, 1, 1, 1, 0},
                histogram(
                        new double[]{20, 30, 40, 50, 60},
                        new double[]{20, 30, 40, 50, 60})

        );

        assertArrayEquals(new int[]{2, 3},
                histogram(
                        new double[]{20, 30, 40, 50, 60},
                        new double[]{30})

        );
    }

    @Test
    void testHistogramUnsortedBins() {
        double[] data = {0, 5, 2, 5, 3, 4, 4, 0, 8, 1, 9, 6, 2};
        // each bin counts the values above the next-lower bin, in the given order of the bins
        assertArrayEquals(new int[]{3, 2, 1, 2, 5}, histogram(data, new double[]{1, 2, 3, 4}));
        assertArrayEquals(new int[]{2, 1, 2, 3, 5}, histogram(data, new double[]{4, 3, 2, 1}));
        assertArrayEquals(new int[]{1, 3, 2, 2, 5}, histogram(data, new double[]{3, 1, 4, 2}));

        assertArrayEquals(new int[]{2, 0, 3, 4},
                histogram(
                        new double[]{11, 12, 13, 21, 29, 36, 40, 58, 69},
                        new double[]{30, 10, 20})
        );
    }

    @Test
    void testHistogramDuplicateBins() {
        // only the first occurrence of a repeated bin gets the count
        assertArrayEquals(new int[]{2, 0, 1}, histogram(new double[]{1, 2, 3}, new double[]{2, 2}));
        // so FREQUENCY(x, x) has one non-zero entry per distinct value
        assertArrayEquals(new int[]{2, 3, 0, 1, 0, 0, 0},
                histogram(new double[]{1, 3, 3, 2, 3, 1}, new double[]{1, 3, 3, 2, 3, 1}));
    }

    @Test
    void testEvaluate() {
        Workbook wb = new HSSFWorkbook();
        FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();

        int[] data = {1, 1, 2, 3, 4, 4, 5, 7, 8, 9, 9, 11, 3, 5, 8};
        int[] bins = {3, 6, 9};
        Sheet sheet = wb.createSheet();
        Row dataRow = sheet.createRow(0); // A1:O1
        for (int i = 0; i < data.length; i++) {
            dataRow.createCell(i).setCellValue(data[i]);
        }
        Row binsRow = sheet.createRow(1);
        for (int i = 0; i < bins.length; i++) { // A2:C2
            binsRow.createCell(i).setCellValue(bins[i]);
        }
        Row fmlaRow = sheet.createRow(2);
        CellRange<? extends Cell> arrayFmla = sheet.setArrayFormula("FREQUENCY(A1:O1,A2:C2)", CellRangeAddress.valueOf("A3:A6"));
        Cell b3 = fmlaRow.createCell(1); // B3
        b3.setCellFormula("COUNT(FREQUENCY(A1:O1,A2:C2))"); // frequency returns a vertical array of bins+1

        Cell c3 = fmlaRow.createCell(2);
        c3.setCellFormula("SUM(FREQUENCY(A1:O1,A2:C2))"); // sum of the frequency bins should add up to the number of data values

        assertEquals(5, (int) evaluator.evaluate(arrayFmla.getFlattenedCells()[0]).getNumberValue());
        assertEquals(4, (int) evaluator.evaluate(arrayFmla.getFlattenedCells()[1]).getNumberValue());
        assertEquals(5, (int) evaluator.evaluate(arrayFmla.getFlattenedCells()[2]).getNumberValue());
        assertEquals(1, (int) evaluator.evaluate(arrayFmla.getFlattenedCells()[3]).getNumberValue());

        assertEquals(4, (int) evaluator.evaluate(b3).getNumberValue());
        assertEquals(15, (int) evaluator.evaluate(c3).getNumberValue());

        // bins in descending order: the counts follow the order of the bins
        String unsorted = "FREQUENCY({0,5,2,5,3,4,4,0,8,1,9,6,2},{4;3;2;1})";
        int[] expected = {2, 1, 2, 3, 5};
        for (int i = 0; i < expected.length; i++) {
            Cell cell = fmlaRow.createCell(3 + i);
            cell.setCellFormula("INDEX(" + unsorted + "," + (i + 1) + ")");
            assertEquals(expected[i], (int) evaluator.evaluate(cell).getNumberValue());
        }

    }
}
