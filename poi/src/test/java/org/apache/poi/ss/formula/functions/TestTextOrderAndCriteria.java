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
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.ss.util.CellUtil;
import org.junit.jupiter.api.Test;

/**
 * The order of text and of the types of values, and the criteria of COUNTIF etc. The expected results were read from
 * Excel for the web (December 2026).
 */
final class TestTextOrderAndCriteria {

    private static final Object[][] CELLS = {
        {"Q1", "ss"},
        {"Q2", "\u00df"},
        {"Q3", "\u00e6"},
        {"Q4", "ae"},
        {"Q5", "\u00e9"},
        {"Q6", "e"},
        {"Q7", "f"},
        {"R1", "~t"},
        {"R2", "t"},
        {"R3", "~"},
        {"R4", "*"},
        {"R5", "a*"},
        {"R6", "a~*"},
        {"R7", "a~"},
        {"R8", "~~t"},
        {"R9", "?"},
        {"R10", "a~b"},
        {"R11", "a~~b"},
        {"R12", "a~~*"},
        {"S2", ""},
        {"S3", 0},
        {"T1", "h"},
        {"T2", "coa"},
        {"T3", "co-z"},
        {"T4", "cp"},
        {"U1", "h"},
        {"U2", ">cob"},
        {"V1", "h"},
        {"V2", "z".repeat(256)},
        {"W1", "co-op"},
        {"W2", "coop"},
        {"W3", "coa"},
        {"W4", "co-z"},
        {"W5", "cp"},
        {"X1", 510300},
        {"X2", "invalid"},
        {"X3", "invalid"},
        {"X4", "invalid"},
        {"X5", "invalid"},
        {"X6", 9700},
        {"Y1", "h"},
        {"Y2", "~t"},
        {"Y3", "t"},
        {"Y4", "~~t"},
        {"Y5", "a~b"},
        {"Y6", "ab"},
        {"Y7", "a~"},
        {"Z1", "h"},
        {"Z2", "~~t"},
        {"Z3", "h"},
        {"Z4", "~t"},
        {"Z5", "h"},
        {"Z6", "a~b"},
        {"Z7", "h"},
        {"Z8", "a~~b"},
        {"Z9", "h"},
        {"Z10", "~t*"},
        {"Z11", "h"},
        {"Z12", "*~"},
        {"Z13", "h"},
        {"Z14", "=~~t"},
        {"Z15", "h"},
        {"Z16", "=~t"},
    };

    private static final String[][] TEXT_ORDER = {
        {"\"co-z\">\"cob\"", "TRUE"},
        {"\"\u00e9\">\"f\"", "FALSE"},
        {"\"a_b\">\"a1\"", "FALSE"},
        {"\"ss\"=\"\u00df\"", "TRUE"},
        {"\"ss\"<>\"\u00df\"", "FALSE"},
        {"\"e\"=\"\u00e9\"", "FALSE"},
        {"\"co-op\"=\"coop\"", "FALSE"},
        {"\"\u00c9\"=\"\u00e9\"", "TRUE"},
        {"COUNTIF(Q1:Q4,\"ss\")", "2"},
        {"COUNTIF(Q1:Q4,\"\u00df\")", "2"},
        {"COUNTIF(Q1:Q4,\"=ss\")", "2"},
        {"COUNTIF(Q1:Q4,\"ae\")", "2"},
        {"COUNTIF(Q1:Q4,\"<>ss\")", "2"},
        {"COUNTIF(Q1:Q4,\">=\u00df\")", "2"},
        {"COUNTIF(Q1:Q4,\"<=ss\")", "4"},
        {"COUNTIF(Q1:Q4,\"<ss\")", "2"},
        {"COUNTIF(Q1:Q4,\">ss\")", "0"},
        {"COUNTIF(Q1:Q4,\"\u00df*\")", "1"},
        {"COUNTIF(Q1:Q4,\"s*\")", "1"},
        {"COUNTIF(Q5:Q7,\"<f\")", "2"},
        {"COUNTIF(Q5:Q7,\">e\")", "2"},
        {"COUNTIF(W1:W5,\"<cob\")", "1"},
        {"COUNTIF(W1:W5,\">cob\")", "4"},
        {"COUNTIF(W1:W5,\"coop\")", "1"},
        {"COUNTIF(W1:W5,\"<=coop\")", "2"},
        {"MATCH(\"\u00e6\",Q1:Q4,0)", "3"},
        {"VLOOKUP(\"\u00df\",Q1:Q4,1,FALSE)", "\u00df"},
        {"XMATCH(\"\u00df\",Q1:Q4)", "1"},
        {"XMATCH(\"\u00df*\",Q1:Q4,2)", "2"},
        {"XMATCH(\"ae\",Q1:Q4)", "3"},
        {"XMATCH(\"AE\",Q1:Q4,0,-1)", "4"},
        {"SUMPRODUCT(--(Q1:Q4=\"ss\"))", "2"},
        {"DCOUNTA(T1:T4,1,U1:U2)", "2"},
        {"MATCH(\"ss\",{\"\u00df\"},0)", "#N/A"},
        {"MATCH(\"ss\",{\"a\";\"\u00df\"},1)", "2"},
        {"MATCH(\"ae\",{\"\u00e6\"},1)", "1"},
        {"MATCH(\"cob\",{\"cp\";\"co-z\";\"coa\"},-1)", "2"},
        {"XMATCH(\"cob\",{\"coa\";\"co-z\";\"cp\"},-1)", "1"},
        {"XMATCH(\"cob\",{\"coa\";\"co-z\";\"cp\"},1)", "2"},
        {"XMATCH(\"cob\",{\"coa\";\"co-z\";\"cp\"},-1,2)", "1"},
        {"XMATCH(\"coop\",{\"co-op\"},-1)", "#N/A"},
        {"XMATCH(\"coop\",{\"co-op\"},1)", "1"},
        {"XMATCH(\"\u00e9\",{\"e\";\"f\"},-1)", "1"},
        {"LOOKUP(\"\u00e9\",{\"e\";\"f\"})", "e"},
    };

    private static final String[][] TILDES = {
        {"COUNTIF(R1:R12,\"~~t\")", "1"},
        {"COUNTIF(R1:R12,\"~~\")", "0"},
        {"COUNTIF(R1:R12,\"~\")", "1"},
        {"COUNTIF(R1:R12,\"~*\")", "1"},
        {"COUNTIF(R1:R12,\"~?\")", "1"},
        {"COUNTIF(R1:R12,\"a~*\")", "1"},
        {"COUNTIF(R1:R12,\"a~~*\")", "5"},
        {"COUNTIF(R1:R12,\"a~~~*\")", "1"},
        {"COUNTIF(R1:R12,\"a~~\")", "0"},
        {"COUNTIF(R1:R12,\"~~*\")", "3"},
        {"COUNTIF(R1:R12,\"a~~b\")", "1"},
        {"COUNTIF(R1:R12,\"a~b\")", "1"},
        {"COUNTIF(R1:R12,\"=~~t\")", "1"},
        {"COUNTIF(R1:R12,\"<>~~t\")", "11"},
        {"COUNTIF(R1:R12,\"a~~~~b\")", "0"},
        {"COUNTIF(R1:R12,\"*~\")", "12"},
        {"COUNTIF(R1:R12,\"~t*\")", "1"},
        {"COUNTIF(R1:R12,\"~~t*\")", "1"},
        {"COUNTIF(R1:R12,\"~t?\")", "0"},
        {"COUNTIF(R1:R12,\"?~t\")", "1"},
        {"COUNTIF(R1:R12,\"<>~*\")", "11"},
        {"COUNTIF(R1:R12,\"*~~\")", "2"},
        {"DCOUNTA(Y1:Y7,1,Z1:Z2)", "1"},
        {"DCOUNTA(Y1:Y7,1,Z3:Z4)", "1"},
        {"DCOUNTA(Y1:Y7,1,Z5:Z6)", "1"},
        {"DCOUNTA(Y1:Y7,1,Z7:Z8)", "0"},
        {"DCOUNTA(Y1:Y7,1,Z9:Z10)", "1"},
        {"DCOUNTA(Y1:Y7,1,Z11:Z12)", "6"},
        {"DCOUNTA(Y1:Y7,1,Z13:Z14)", "1"},
        {"DCOUNTA(Y1:Y7,1,Z15:Z16)", "1"},
        {"SEARCH(\"abc~\",\"abc\")", "1"},
        {"SEARCH(\"abc~\",\"abc~\")", "1"},
        {"SEARCH(\"~\",\"a\")", "1"},
        {"SEARCH(\"~\",\"~a\")", "1"},
        {"SEARCH(\"~\",\"\")", "#VALUE!"},
        {"SEARCH(\"a~*~\",\"ba*\")", "2"},
        {"SEARCH(\"b*~\",\"abc\")", "2"},
        {"SEARCH(\"~~\",\"a~\")", "2"},
        {"SEARCH(\"c~\",\"abc~\",3)", "3"},
        {"SEARCH(\"\",\"\")", "#VALUE!"},
        {"SEARCH(\"\",\"ab\")", "1"},
        {"SEARCH(\"\",\"ab\",3)", "#VALUE!"},
        {"SEARCH(\"~\",\"ab\",3)", "#VALUE!"},
        {"SEARCH(\"*\",\"\")", "#VALUE!"},
        {"SEARCH(\"?\",\"\")", "#VALUE!"},
        {"SEARCH(\"*\",\"ab\",3)", "#VALUE!"},
        {"SEARCH(\"*\",\"ab\")", "1"},
        {"FIND(\"\",\"\")", "1"},
        {"FIND(\"\",\"ab\",3)", "3"},
    };

    private static final String[][] LONG_CRITERIA = {
        {"COUNTIF(R1:R12,REPT(\"z\",256))", "#VALUE!"},
        {"COUNTIF(R1:R12,REPT(\"z\",255))", "0"},
        {"COUNTIF(R1:R12,\"=\"&REPT(\"z\",255))", "#VALUE!"},
        {"COUNTIF(R1:R12,\"=\"&REPT(\"z\",254))", "0"},
        {"COUNTIF(R1:R12,\"<>\"&REPT(\"z\",254))", "#VALUE!"},
        {"COUNTIF(R1:R12,REPT(\"0\",256))", "#VALUE!"},
        {"COUNTIF(T1:T4,V2)", "#VALUE!"},
        {"SUMIF(R1:R12,REPT(\"z\",256))", "#VALUE!"},
        {"SUMIFS(R1:R12,R1:R12,REPT(\"z\",256))", "#VALUE!"},
        {"COUNTIFS(R1:R12,REPT(\"z\",256))", "#VALUE!"},
        {"AVERAGEIF(R1:R12,REPT(\"z\",256))", "#VALUE!"},
        {"MAXIFS(R1:R12,R1:R12,REPT(\"z\",256))", "#VALUE!"},
        {"COUNTIFS(R1:R12,\"q\",R1:R12,REPT(\"z\",256))", "#VALUE!"},
        {"DCOUNTA(T1:T4,1,V1:V2)", "0"},
    };

    private static final String[][] XMATCH = {
        {"XLOOKUP(,S1:S3,{1;2;3})", "1"},
        {"XLOOKUP(P9,S1:S3,{1;2;3})", "1"},
        {"XLOOKUP(,S2:S3,{1;2})", "#N/A"},
        {"XLOOKUP(\"\",S1:S3,{1;2;3})", "2"},
        {"XLOOKUP(0,S1:S3,{1;2;3})", "3"},
        {"XLOOKUP(P9,S3:S3,1)", "#N/A"},
        {"XMATCH(,S1:S3)", "1"},
        {"XLOOKUP(\"\",S1:S1,1)", "#N/A"},
        {"XLOOKUP(,S3:S3,1)", "#N/A"},
        {"XLOOKUP(,S1:S3,{1;2;3},,-1)", "1"},
        {"XLOOKUP(,S1:S3,{1;2;3},,1)", "1"},
        {"XLOOKUP(,S1:S3,{1;2;3},,2)", "1"},
        {"XLOOKUP(,S1:S3,{1;2;3},,0,-1)", "1"},
        {"XLOOKUP(,S2:S2,1)", "#N/A"},
        {"XMATCH(P9,S1:S3,0,2)", "#N/A"},
        {"XLOOKUP(\"\",S1:S3,{1;2;3},,2)", "2"},
        {"XLOOKUP(,S3:S3,1,,-1)", "1"},
        {"XLOOKUP(\"\",S1:S1,1,,2)", "#N/A"},
        {"XLOOKUP(FALSE,S1:S3,{1;2;3})", "#N/A"},
        {"XLOOKUP(P9,S2:S2,1,,2)", "#N/A"},
        {"XLOOKUP(P9,{1;-1},{1;2},,-1)", "1"},
        {"XLOOKUP(P9,{\"a\";1},{1;2},,1)", "#N/A"},
        {"XMATCH(P9,{1;\"a\";TRUE;2},-1)", "3"},
        {"XMATCH(P9,{TRUE;\"a\"},-1)", "1"},
        {"XMATCH(5,S1:S1,1)", "1"},
        {"XMATCH(\"a\",S1:S1,1)", "1"},
        {"XMATCH(5,S1:S1,-1)", "#N/A"},
        {"XMATCH(P9,{#N/A;1},-1)", "1"},
        {"XMATCH(P9,{#N/A;TRUE},-1)", "1"},
        {"XMATCH(5,{\"a\"},1)", "1"},
        {"XMATCH(\"a\",{5},-1)", "1"},
        {"XMATCH(TRUE,{5;\"a\"},-1)", "2"},
        {"XMATCH(5,{#N/A},1)", "1"},
        {"XMATCH(5,{TRUE;\"b\";\"a\"},1)", "3"},
        {"XMATCH(\"a\",{TRUE},1)", "1"},
        {"XMATCH(5,{1;\"a\";9},0,2)", "#N/A"},
        {"XMATCH(5,{1;\"a\";\"b\"},-1,2)", "1"},
        {"XMATCH(5,{1;\"a\";\"b\"},1,2)", "2"},
        {"XMATCH(\"a\",{1;2;TRUE},-1,2)", "2"},
        {"XMATCH(\"a\",{1;2;TRUE},1,2)", "3"},
        {"XMATCH(9,{1;\"a\";5;9;12},0,2)", "4"},
        {"XMATCH(\"a\",{TRUE;\"b\";1},1,-2)", "2"},
        {"XMATCH(\"b\",{TRUE;\"b\";1},0,-2)", "2"},
        {"XMATCH(5,{\"a\";TRUE},-1)", "#N/A"},
        {"XMATCH(\"a\",{#N/A;TRUE},1)", "2"},
        {"XMATCH(\"\",{\"a\"},1)", "1"},
        {"XMATCH(5,{\"5\"},2)", "#N/A"},
        {"XMATCH(5,{5},2)", "1"},
        {"XMATCH(5,{\"5\";5},2)", "2"},
        {"XMATCH(\"a*c\",{\"a*c\"},-1)", "1"},
        {"XMATCH(\"b?\",{\"b\";\"c\"},-1)", "1"},
        {"XMATCH(\"b?\",{\"b\";\"c\"},1)", "2"},
        {"XMATCH(\"b?\",{\"b?\"},1)", "1"},
        {"XMATCH(\"~a\",{\"a\"},2)", "1"},
        {"XLOOKUP(5,{1;2},{1;2},\"x\",1)", "x"},
        {"XMATCH(46523,X1:X6,1,-2)", "5"},
        {"XMATCH(9700,X1:X6,0,-2)", "6"},
        {"XMATCH(39474,X1:X6,0,-2)", "#N/A"},
        {"XMATCH(46523,X1:X6,-1,-2)", "6"},
        {"XMATCH(5,{1;3;3;3;9},-1,2)", "4"},
        {"XMATCH(5,{1;7;7;7;9},1,2)", "2"},
        {"XMATCH(3,{1;3;3;3;9},0,2)", "2"},
        {"XMATCH(3,{9;3;3;3;1},0,-2)", "4"},
        {"XMATCH(5,{9;7;7;7;1},1,-2)", "4"},
        {"XMATCH(5,{9;3;3;3;1},-1,-2)", "2"},
        {"XMATCH(5,{1;3;3;3;9},-1)", "2"},
        {"XMATCH(5,{1;3;3;3;9},-1,-1)", "4"},
        {"XMATCH(5,{1;7;7;7;9},1,-1)", "4"},
        {"XMATCH(5,{1;3;3;3;3;3;9},-1,2)", "6"},
        {"XMATCH(5,{1;7;7;7;7;7;9},1,2)", "2"},
        {"XMATCH(\"a*\",{\"abc\";\"x\";\"y\"},2,2)", "#VALUE!"},
        {"XMATCH(5,{1;5;9},2,2)", "#VALUE!"},
        {"XMATCH(\"a*\",{\"x\";\"abc\";\"y\"},2,-2)", "#VALUE!"},
        {"XLOOKUP(\"a*\",{\"x\";\"abc\";\"y\"},{1;2;3},\"none\",2,2)", "#VALUE!"},
    };

    @Test
    void testTextOrder() throws IOException {
        confirm(TEXT_ORDER);
    }

    @Test
    void testTildes() throws IOException {
        confirm(TILDES);
    }

    @Test
    void testLongCriteria() throws IOException {
        confirm(LONG_CRITERIA);
    }

    @Test
    void testXMatch() throws IOException {
        confirm(XMATCH);
    }

    private static void confirm(String[][] cases) throws IOException {
        List<String> failures = new ArrayList<>();
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            for (Object[] c : CELLS) {
                CellReference ref = new CellReference((String) c[0]);
                Cell cell = CellUtil.getCell(CellUtil.getRow(ref.getRow(), sheet), ref.getCol());
                if (c[1] instanceof Number number) {
                    cell.setCellValue(number.doubleValue());
                } else {
                    cell.setCellValue((String) c[1]);
                }
            }
            Cell cell = sheet.createRow(30).createCell(3);
            FormulaEvaluator fe = wb.getCreationHelper().createFormulaEvaluator();
            for (String[] c : cases) {
                cell.setCellFormula(c[0]);
                fe.clearAllCachedResultValues();
                String actual = describe(fe.evaluate(cell));
                if (!c[1].equals(actual)) {
                    failures.add(c[0] + " is " + c[1] + " in Excel but was " + actual);
                }
            }
        }
        assertEquals("", String.join("\n", failures));
    }

    private static String describe(CellValue value) {
        if (value.getCellType() == CellType.ERROR) {
            return FormulaError.forInt(value.getErrorValue()).getString();
        }
        if (value.getCellType() == CellType.NUMERIC && value.getNumberValue() == Math.rint(value.getNumberValue())) {
            return Long.toString((long) value.getNumberValue());
        }
        return value.getCellType() == CellType.STRING ? value.getStringValue() : value.formatAsString();
    }
}
