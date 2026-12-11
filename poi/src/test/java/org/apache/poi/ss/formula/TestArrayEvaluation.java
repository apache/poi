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

import static org.apache.poi.ss.util.Utils.addRow;
import static org.apache.poi.ss.util.Utils.assertBoolean;
import static org.apache.poi.ss.util.Utils.assertDouble;
import static org.apache.poi.ss.util.Utils.assertError;
import static org.apache.poi.ss.util.Utils.assertString;

import java.io.IOException;

import org.apache.poi.hssf.usermodel.HSSFCell;
import org.apache.poi.hssf.usermodel.HSSFFormulaEvaluator;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.FormulaError;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Arrays in formulas that are not array formulas. The formulas are in a row that none of the ranges include.
 */
final class TestArrayEvaluation {

    private HSSFWorkbook wb;
    private HSSFFormulaEvaluator fe;
    private HSSFSheet sheet;
    private HSSFCell cell;

    @BeforeEach
    void setUp() {
        wb = new HSSFWorkbook();
        fe = new HSSFFormulaEvaluator(wb);
        sheet = wb.createSheet();
        addRow(sheet, 0, 1, "a", 9);
        addRow(sheet, 1, 2, "b", 8);
        addRow(sheet, 2, 3, "ab", 7);
        addRow(sheet, 3, 4, "c", 6);
        addRow(sheet, 4, 5, "a", 5);
        cell = sheet.createRow(10).createCell(10);
    }

    @AfterEach
    void tearDown() throws IOException {
        wb.close();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        // operators
        "SUM({1,2,3}*2) | 12",
        "SUM(A2*{1,2,3}) | 12",
        "SUM({1,2}*{1;10}) | 33",
        "SUM(-{1,2}) | -3",
        "SUM({100,200}%) | 3",
        "SUM(--({1,2,3}>1)) | 2",
        "COUNT(1/{1,0,2}) | 2",
        // functions that return arrays
        "SUM(LINEST({1;9;5;7},{0;4;2;3})*{1,10}) | 12",
        "SUM(TRANSPOSE({1;2})*{1,2}) | 5",
        "SUM(MMULT({1;2},{1,1})*2) | 12",
        "SUM(--(FREQUENCY(A1:A5,A1:A5)>0)) | 5",
        "SUM(TREND(A1:A5)*2) | 30",
        "SUM(TREND({1;2;3;5},{1,2;2,1;3,5;4,4})*2)       | 22",
        // functions of single values
        "SUM(ABS({-1,2})) | 3",
        "MAX(LEN({\"abc\",\"x\"})) | 3",
        "SUM(LARGE(A1:A5,{1,2,3})) | 12",
        "SUM(POWER({2,3},2)) | 13",
        "SUM(MID(\"12345\",{1,2,3},1)*1) | 6",
        "COUNT(FIND({\"a\",\"b\"},\"abc\")) | 2",
        "SUM(COUNTIF(B1:B5,{\"a\",\"b\"})*{1,10}) | 12",
        "SUM(SUMIF(B1:B5,{\"a\",\"b\"},A1:A5)) | 8",
        "SUM(VLOOKUP(A1,A1:C5,{1,3},FALSE)) | 10",
        "SUM(IFERROR(1/{1,0},5)) | 6",
        "SUM(BITAND({1,3},1)) | 2",
        // IF and CHOOSE
        "SUM(IF({1,0,1},{1,2,3},10)) | 14",
        "SUM(IF(A1={1,9},10,20)) | 30",
        "MEDIAN(IF({1,0,1},{5,6,7})) | 6",
        "SUM(CHOOSE({1,2},10,20)) | 30",
        "VLOOKUP(9,CHOOSE({1,2},C1:C5,A1:A5),2,FALSE) | 1",
        "VLOOKUP(7,IF({1,0},C1:C5,A1:A5),2,FALSE) | 3",
        "SUM(IF({1,0},CHOOSE(2,5,7),IF({1,0},1,2))) | 9",
        "MATCH(2,{1,2,3}*1,0) | 2",
        // the first value is the one of the cell
        "{5,6} | 5",
        "{1,2,3}*2 | 2",
        "IF({1,0},1,2) | 1",
        "1+{5;6} | 6",
    })
    void arrays(String formula, double expected) {
        assertDouble(fe, cell, formula, expected, 1e-10);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "SUMPRODUCT(LEN(B1:B5)) | 6",
        "SUMPRODUCT(--(LEFT(B1:B5,1)=\"a\")) | 3",
        "SUMPRODUCT(--ISNUMBER(SEARCH(\"a\",B1:B5))) | 3",
        "SUMPRODUCT(MOD(A1:A5,2)*C1:C5) | 21",
        "SUMPRODUCT(LARGE(A1:A5,{1,2})) | 9",
        "SUMPRODUCT(IFERROR(A1:A5/(A1:A5-1),0)) | 6.083333333333333",
        "SUMPRODUCT(LEN(D1:D3)) | 0",
        // arguments that are arrays
        "LOOKUP(2,1/(B1:B5=\"a\"),A1:A5) | 5",
        "MMULT(TRANSPOSE(A1:A5*2),C1:C5) | 190",
        "SUM(TRANSPOSE(A1:A5*2)) | 30",
        "MODE(INT(A1:A5/2)) | 1",
        "SUM(LINEST(C1:C5*2,A1:A5^2)*{0,1}) | 17.529411764705884",
    })
    void rangesInArrayMode(String formula, double expected) {
        assertDouble(fe, cell, formula, expected, 1e-9);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "SUM(A1:A5*2)", "SUM(LEN(B1:B5))", "LEFT(B1:B5,1)", "SUM(ABS(A1:A5))", "SUM(A1:A5*{1,2})",
        "SUM(IF(A1:A5>1,1,0))", "SUM(LARGE(A1:A5,A1:A3))",
    })
    void rangesAreReducedToOneCell(String formula) {
        assertError(fe, cell, formula, FormulaError.VALUE);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "SUM(A1:A5*2) | 4",
        "SUM(LEN(B1:B5)) | 1",
        "SUM(A1:A5*{1,2}) | 6",
        "SUM(IF(A1:A5>1,1,0)) | 1",
    })
    void rangesInTheRowOfTheFormula(String formula, double expected) {
        assertDouble(fe, sheet.getRow(1).createCell(10), formula, expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "CONCATENATE({\"a\",\"b\"},\"x\") | ax",
        "TEXT({1,2},\"0\") | 1",
        "{\"a\",\"b\"}&\"c\" | ac",
    })
    void text(String formula, String expected) {
        assertString(fe, cell, formula, expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "OR(A1={1,9}) | true",
        "OR(A1={2,9}) | false",
        "AND({1,2,3}>0) | true",
        "ISERROR({1,2}) | false",
    })
    void booleans(String formula, boolean expected) {
        assertBoolean(fe, cell, formula, expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUM({1,2,3}+{1,2})", "SUM(MOD({1,2,3},{1,2}))", "SUM(IF({1,1,1},{1,2}))"})
    void arraysOfDifferentSizes(String formula) {
        assertError(fe, cell, formula, FormulaError.NA);
    }
}
