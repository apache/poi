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
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.junit.jupiter.api.Test;

/**
 * Edge cases of VLOOKUP and of the functions that share code with it. The expected results were read from Excel for the web (December 2026).
 */
final class TestVlookupEdgeCases {

    /** column A of the table; column B has the number of the row, other than that it is blank for the number 5 */
    private static final Object[] KEYS = {"apple", "Banana", 0.1 + 0.2, null, "", 0, true, FormulaError.NA, "a*c", "abc",
            "5", 5, "\u00c91", "x\ny", "z".repeat(300), "~t", "dup", "DUP"};

    private static final String[][] LOOKUP_VALUES = {
        {"VLOOKUP(0.3,A1:B18,2,FALSE)", "#N/A"},
        {"VLOOKUP(\"APPLE\",A1:B18,2,FALSE)", "1"},
        {"VLOOKUP(\"\",A1:B18,2,FALSE)", "5"},
        {"VLOOKUP(C1,A1:B18,2,FALSE)", "6"},
        {"VLOOKUP(,A1:B18,2,FALSE)", "6"},
        {"VLOOKUP(TRUE,A1:B18,2,FALSE)", "7"},
        {"VLOOKUP(\"a*c\",A1:B18,2,FALSE)", "9"},
        {"VLOOKUP(\"a~*c\",A1:B18,2,FALSE)", "9"},
        {"VLOOKUP(\"a?c\",A1:B18,2,FALSE)", "9"},
        {"VLOOKUP(\"5\",A1:B18,2,FALSE)", "11"},
        {"VLOOKUP(5,A1:B18,2,FALSE)", "0"},
        {"VLOOKUP(\"\u00e91\",A1:B18,2,FALSE)", "13"},
        {"VLOOKUP(\"\u00e9*\",A1:B18,2,FALSE)", "13"},
        {"VLOOKUP(\"x*\",A1:B18,2,FALSE)", "14"},
        {"VLOOKUP(\"x?y\",A1:B18,2,FALSE)", "14"},
        {"VLOOKUP(REPT(\"z\",300),A1:B18,2,FALSE)", "#VALUE!"},
        {"VLOOKUP(REPT(\"z\",254)&\"*\",A1:B18,2,FALSE)", "#N/A"},
        {"VLOOKUP(\"~~t\",A1:B18,2,FALSE)", "16"},
        {"VLOOKUP(\"~t\",A1:B18,2,FALSE)", "#N/A"},
        {"VLOOKUP(\"dup\",A1:B18,2,FALSE)", "17"},
        {"VLOOKUP(\"abc \",A1:B18,2,FALSE)", "#N/A"},
        {"VLOOKUP(\"?*\",A1:B18,2,FALSE)", "1"},
        {"VLOOKUP(\"zz*\",A1:B18,2,FALSE)", "#N/A"},
        {"VLOOKUP(REPT(\"z\",255),A1:B18,2,FALSE)", "#N/A"},
        {"LEN(VLOOKUP(\"y*\",E1:E1,1,FALSE))", "255"},
        {"LEN(VLOOKUP(\"y*\",E2:E2,1,FALSE))", "#N/A"},
        {"VLOOKUP(\"\u00df\",{\"ss\",1;\"\u00df\",2},2,FALSE)", "2"},
        {"VLOOKUP(\"co-op\",{\"coop\",1;\"co-op\",2},2,FALSE)", "2"},
    };

    private static final String[][] ARGUMENTS = {
        {"VLOOKUP(\"apple\",A1:B18,0,FALSE)", "#VALUE!"},
        {"VLOOKUP(\"apple\",A1:B18,-1,FALSE)", "#VALUE!"},
        {"VLOOKUP(\"apple\",A1:B18,3,FALSE)", "#REF!"},
        {"VLOOKUP(\"apple\",A1:B18,2.9,FALSE)", "1"},
        {"VLOOKUP(\"apple\",A1:B18,\"abc\",FALSE)", "#VALUE!"},
        {"VLOOKUP(\"apple\",A1:B18,NA(),FALSE)", "#N/A"},
        {"VLOOKUP(\"apple\",A1:B18,1/0,FALSE)", "#DIV/0!"},
        {"VLOOKUP(\"apple\",A1:B18,\"2\",FALSE)", "1"},
        {"VLOOKUP(\"apple\",A1:B18,TRUE,FALSE)", "apple"},
        {"VLOOKUP(\"apple\",A1:B18,C1,FALSE)", "#VALUE!"},
        {"VLOOKUP(\"apple\",A1:B18,,FALSE)", "#VALUE!"},
        {"VLOOKUP(\"apple\",A1:B18,1E10,FALSE)", "#REF!"},
        {"VLOOKUP(\"apple\",A1:B18,2,\"abc\")", "#VALUE!"},
        {"VLOOKUP(\"apple\",A1:B18,2,\"FALSE\")", "1"},
        {"VLOOKUP(\"apple\",A1:B18,2,\"0\")", "#VALUE!"},
        {"VLOOKUP(\"apple\",A1:B18,2,1/0)", "#DIV/0!"},
        {"VLOOKUP(\"apple\",A1:B18,2,\"\")", "#VALUE!"},
        {"VLOOKUP(\"zzz\",A1:B18,3,FALSE)", "#N/A"},
        {"VLOOKUP(\"zzz\",A1:B18,0,FALSE)", "#N/A"},
        {"VLOOKUP(\"zzz\",A1:B18,1/0,FALSE)", "#DIV/0!"},
        {"VLOOKUP(\"zzz\",A1:B18,\"abc\",FALSE)", "#VALUE!"},
        {"VLOOKUP(\"zzz\",A1:B18,1/0,NA())", "#DIV/0!"},
        {"VLOOKUP(\"dup\",A1:B18,2,C1)", "17"},
        {"VLOOKUP(\"dup\",A1:B18,2,)", "17"},
        {"VLOOKUP(NA(),A1:B18,1/0,FALSE)", "#N/A"},
        {"VLOOKUP(NA(),A1:B18,0,1/0)", "#N/A"},
        {"VLOOKUP(\"apple\",5,1,FALSE)", "#N/A"},
        {"VLOOKUP(\"apple\",\"abc\",1,FALSE)", "#VALUE!"},
        {"VLOOKUP(\"apple\",\"5\",1,FALSE)", "#N/A"},
        {"VLOOKUP(\"apple\",TRUE,1,FALSE)", "#N/A"},
        {"VLOOKUP(\"apple\",1/0,1,FALSE)", "#DIV/0!"},
        {"VLOOKUP(\"apple\",A1,1,FALSE)", "apple"},
        {"VLOOKUP(NA(),1/0,1,FALSE)", "#N/A"},
        {"VLOOKUP(\"zzz\",5,1/0,FALSE)", "#DIV/0!"},
        {"VLOOKUP(\"apple\",A1:IV18,200,FALSE)", "0"},
        {"VLOOKUP(\"apple\",{\"apple\",7},2,FALSE)", "7"},
        {"SUM(VLOOKUP({\"apple\",\"abc\"},A1:B18,2,FALSE))", "11"},
    };

    private static final String[][] TILDES = {
        {"VLOOKUP(\"a~bc\",{\"abc\",1;\"a~bc\",2},2,FALSE)", "1"},
        {"VLOOKUP(\"abc~\",{\"abc\",1;\"abc~\",2},2,FALSE)", "1"},
        {"VLOOKUP(\"a~*\",{\"abc\",1;\"a~\",2;\"a*\",3},2,FALSE)", "3"},
        {"VLOOKUP(\"~t\",{\"a\",1;\"~t\",2},2,FALSE)", "#N/A"},
    };

    private static final String[][] RANGE_LOOKUPS = {
        {"VLOOKUP(5,A12:B12,2,TRUE)", "0"},
        {"VLOOKUP(REPT(\"z\",256),A1:B18,2,TRUE)", "#VALUE!"},
        {"VLOOKUP(0.3,A3:B3,2)", "#N/A"},
        {"VLOOKUP(5,{1,1;\"a\",2;3,3;\"b\",4;9,5},2)", "3"},
        {"VLOOKUP(2,{1,1;2,2;2,3;3,4},2)", "3"},
        {"VLOOKUP(2,{1,1;2,2;\"x\",3;2,4;3,5},2)", "4"},
        {"VLOOKUP(0,{1,1;2,2},2)", "#N/A"},
        {"VLOOKUP(\"a*\",{\"a*\",1;\"ab\",2;\"b\",3},2)", "1"},
        {"VLOOKUP(\"\",{\"\",1;\"a\",2},2)", "1"},
        {"VLOOKUP(9,{1,1;2,2;\"a\",3;\"b\",4},2)", "2"},
        {"VLOOKUP(\"b\",{1,1;2,2;\"a\",3;\"c\",4;TRUE,5},2)", "3"},
        {"VLOOKUP(TRUE,{1,1;\"a\",2;FALSE,3;TRUE,4},2)", "4"},
        {"VLOOKUP(FALSE,{1,1;\"a\",2;TRUE,4},2)", "#N/A"},
        {"VLOOKUP(\"cob\",{\"coa\",1;\"co-z\",2;\"cp\",3},2)", "1"},
        {"VLOOKUP(\"\u00e9\",{\"e\",1;\"f\",2},2)", "1"},
        {"VLOOKUP(\"f\",{\"e\",1;\"\u00e9\",2;\"g\",3},2)", "2"},
        {"VLOOKUP(\"a_b\",{\"a\",1;\"a1\",2;\"ab\",3},2)", "1"},
        {"VLOOKUP(\"B\",{\"a\",1;\"b\",2;\"c\",3},2)", "2"},
        {"VLOOKUP(5,{#N/A,1;2,2;#N/A,3;7,4},2)", "2"},
        {"VLOOKUP(5,{9,1;2,2;7,3;4,4;1,5;6,6},2)", "#N/A"},
        {"VLOOKUP(2,{2,1;2,2;2,3;2,4;2,5;1,6},2)", "5"},
        {"VLOOKUP(\"a\",{\"a\",1;\"a\",2},2)", "2"},
    };

    /** G1 is the text abc, G2 is #DIV/0!, and I1:J3 is {0,10;1,20;2,30} */
    private static final String[][] ARGUMENTS_FROM_CELLS = {
        {"VLOOKUP(0,I1:J3,G1,TRUE)", "#REF!"},
        {"VLOOKUP(0,I1:J3,G2,TRUE)", "#REF!"},
        {"VLOOKUP(-5,I1:J3,G1,TRUE)", "#N/A"},
        {"VLOOKUP(-5,I1:J3,G2,TRUE)", "#N/A"},
        {"HLOOKUP(0,I1:J3,G1,TRUE)", "#REF!"},
        {"HLOOKUP(0,I1:J3,G2,TRUE)", "#REF!"},
        {"VLOOKUP(0,I1:J3,2,G2)", "#DIV/0!"},
        {"VLOOKUP(0,I1:J3,2,G1)", "#VALUE!"},
        {"VLOOKUP(0,G1,1,FALSE)", "#N/A"},
        {"VLOOKUP(0,G2,1,FALSE)", "#N/A"},
    };

    /** the functions that share code with VLOOKUP */
    private static final String[][] OTHER_FUNCTIONS = {
        {"MATCH(\"~t\",{\"a\";\"~t\"},0)", "#N/A"},
        {"MATCH(\"a~bc\",{\"abc\";\"a~bc\"},0)", "1"},
        {"MATCH(\"abc~\",{\"abc\";\"abc~\"},0)", "1"},
        {"MATCH(\"x*\",A1:A18,0)", "14"},
        {"MATCH(\"\u00e9*\",A1:A18,0)", "13"},
        {"MATCH(REPT(\"z\",300),A1:A18,0)", "#VALUE!"},
        {"MATCH(\"zz*\",A1:A18,0)", "#N/A"},
        {"MATCH(,A1:A18,0)", "6"},
        {"MATCH(REPT(\"z\",256),A1:A18,1)", "#VALUE!"},
        {"MATCH(\"apple\",5,0)", "#N/A"},
        {"MATCH(\"a\",1/0,0)", "#DIV/0!"},
        {"MATCH(\"*Ian*\",{\"Albert\";\"Charles\";\"Ed\";\"Greg\";\"Ian\"},1)", "#N/A"},
        {"MATCH(\"*Ian*\",{\"Albert\";\"Charles\";\"Ed\";\"Greg\";\"Ian\"},0)", "5"},
        {"MATCH(\"ed*\",{\"Albert\";\"Charles\";\"Ed\";\"Greg\";\"Ian\"},1)", "3"},
        {"MATCH(\"C*\",{\"Albert\";\"Charles\";\"Ed\";\"Greg\";\"Ian\"},1)", "1"},
        {"MATCH(\"C*\",{\"Ian\";\"Greg\";\"Ed\";\"Charles\";\"Albert\"},-1)", "4"},
        {"MATCH(\"e?\",{\"Albert\";\"Charles\";\"Ed\";\"Greg\";\"Ian\"})", "2"},
        {"MATCH(\"*d\",{\"Albert\";\"Charles\";\"Ed\";\"Greg\";\"Ian\"},1)", "#N/A"},
        {"COUNTIF(A1:A18,\"~t\")", "1"},
        {"COUNTIF(A1:A18,\"a~bc\")", "0"},
        {"COUNTIF(A1:A18,\"abc~\")", "0"},
        {"COUNTIF(A1:A18,\"<>~t\")", "17"},
        {"COUNTIF(A1:A18,\"x*\")", "1"},
        {"COUNTIF(A1:A18,\"x?y\")", "1"},
        {"COUNTIF(A1:A18,\"\u00e9*\")", "1"},
        {"COUNTIF(A1:A18,\"zz*\")", "1"},
        {"COUNTIF(E1:E2,\"y*\")", "2"},
        {"XLOOKUP(\"~t\",{\"a\";\"~t\"},{1;2},,2)", "#N/A"},
        {"XLOOKUP(\"a~bc\",{\"abc\";\"a~bc\"},{1;2},,2)", "1"},
        {"XLOOKUP(\"~t\",{\"t\";\"~t\"},{1;2})", "2"},
        {"XLOOKUP(\"x*\",A1:A18,B1:B18,,2)", "14"},
        {"XLOOKUP(\"\u00e9*\",A1:A18,B1:B18,,2)", "13"},
        {"XLOOKUP(REPT(\"z\",300),A1:A18,B1:B18)", "15"},
        {"XLOOKUP(\"zz*\",A1:A18,B1:B18,,2)", "15"},
        {"XLOOKUP(,A1:A18,B1:B18)", "4"},
        {"MATCH(\"~t\",{\"a\";\"~t\"},1)", "#N/A"},
        {"XMATCH(\"a*c\",{\"abc\";\"a*c\"})", "2"},
        {"XMATCH(\"a*c\",{\"abc\";\"x\"})", "#N/A"},
        {"XMATCH(\"a*\",{\"abc\";\"x\"},1)", "1"},
        {"XMATCH(\"a*\",{\"abc\";\"x\"},-1)", "#N/A"},
        {"XMATCH(\"a*c\",{\"abc\";\"x\"},2)", "1"},
        {"HLOOKUP(\"apple\",A1:B18,1/0,FALSE)", "#DIV/0!"},
        {"HLOOKUP(\"zzz\",A1:B18,\"abc\",FALSE)", "#VALUE!"},
        {"HLOOKUP(\"apple\",5,1,FALSE)", "#N/A"},
        {"HLOOKUP(,{0,1;5,6},2,FALSE)", "5"},
        {"HLOOKUP(\"apple\",{\"apple\",1},\"abc\",FALSE)", "#VALUE!"},
        {"HLOOKUP(\"apple\",{\"apple\",1},1E10,FALSE)", "#REF!"},
        {"LOOKUP(,{0,1},{5,6})", "5"},
        {"LOOKUP(\"apple\",5)", "#N/A"},
        {"LOOKUP(REPT(\"z\",256),{\"a\";\"b\"})", "#VALUE!"},
        {"LOOKUP(\"b\",1/0)", "#DIV/0!"},
    };

    @Test
    void testLookupValues() throws IOException {
        confirm(LOOKUP_VALUES);
    }

    @Test
    void testArguments() throws IOException {
        confirm(ARGUMENTS);
    }

    @Test
    void testTildes() throws IOException {
        confirm(TILDES);
    }

    @Test
    void testRangeLookups() throws IOException {
        confirm(RANGE_LOOKUPS);
    }

    @Test
    void testArgumentsFromCells() throws IOException {
        confirm(ARGUMENTS_FROM_CELLS);
    }

    @Test
    void testOtherFunctions() throws IOException {
        confirm(OTHER_FUNCTIONS);
    }

    private static void confirm(String[][] cases) throws IOException {
        List<String> failures = new ArrayList<>();
        try (HSSFWorkbook wb = new HSSFWorkbook()) {
            Sheet sheet = wb.createSheet();
            for (int i = 0; i < KEYS.length; i++) {
                Row row = sheet.createRow(i);
                setValue(row, KEYS[i]);
                if (!Integer.valueOf(5).equals(KEYS[i])) {
                    row.createCell(1).setCellValue(i + 1.);
                }
            }
            sheet.getRow(0).createCell(4).setCellValue("y".repeat(255));
            sheet.getRow(1).createCell(4).setCellValue("y".repeat(256));
            sheet.getRow(0).createCell(6).setCellValue("abc");
            sheet.getRow(1).createCell(6).setCellErrorValue(FormulaError.DIV0.getCode());
            for (int i = 0; i < 3; i++) {
                sheet.getRow(i).createCell(8).setCellValue(i);
                sheet.getRow(i).createCell(9).setCellValue(10. * (i + 1));
            }
            Cell cell = sheet.createRow(30).createCell(3);
            FormulaEvaluator fe = wb.getCreationHelper().createFormulaEvaluator();
            for (String[] c : cases) {
                String actual;
                try {
                    cell.setCellFormula(c[0]);
                    fe.clearAllCachedResultValues();
                    actual = describe(fe.evaluate(cell));
                } catch (RuntimeException e) {
                    actual = e.toString();
                }
                if (!c[1].equals(actual)) {
                    failures.add(c[0] + " is " + c[1] + " in Excel but was " + actual);
                }
            }
        }
        assertEquals("", String.join("\n", failures));
    }

    private static void setValue(Row row, Object value) {
        if (value instanceof Number number) {
            row.createCell(0).setCellValue(number.doubleValue());
        } else if (value instanceof Boolean bool) {
            row.createCell(0).setCellValue(bool);
        } else if (value instanceof FormulaError error) {
            row.createCell(0).setCellErrorValue(error.getCode());
        } else if (value != null) {
            row.createCell(0).setCellValue((String) value);
        }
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
