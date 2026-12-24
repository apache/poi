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

package org.apache.poi.integration;

import static org.apache.poi.POITestCase.assertContains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.examples.xssf.eventusermodel.XLSX2CSV;
import org.apache.poi.openxml4j.exceptions.InvalidOperationException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.xssf.XSSFTestDataSamples;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorkbook;

import net.bytebuddy.utility.RandomString;

public class TestXLSX2CSV {
    private PrintStream err;
    private final UnsynchronizedByteArrayOutputStream errorBytes = UnsynchronizedByteArrayOutputStream.builder().get();

    @BeforeEach
    public void setUp() throws UnsupportedEncodingException {
        // remember and replace default error streams
        err = System.err;

        PrintStream error = new PrintStream(errorBytes, true, StandardCharsets.UTF_8.name());
        System.setErr(error);
    }

    @AfterEach
    public void tearDown() {
        // restore output-streams again
        System.setErr(err);

        // Print out found error
        if (errorBytes.size() > 0) {
            System.err.println("Had stderr: " + errorBytes.toString(StandardCharsets.UTF_8));
        }
    }

    @Test
    public void testNoArgument() throws Exception {
        // returns with some System.err
        XLSX2CSV.main(new String[0]);

        String output = errorBytes.toString(StandardCharsets.UTF_8);
        assertContains(output, "XLSX2CSV <xlsx file>");
    }

    @Test
    public void testInvalidFile() throws Exception {
        // returns with some System.err
        XLSX2CSV.main(new String[] { "not-existing-file.xlsx" });

        String output = errorBytes.toString(StandardCharsets.UTF_8);
        assertContains(output, "Not found or not a file: not-existing-file.xlsx");
    }

    @Test
    public void testSampleFile() throws Exception {
        final UnsynchronizedByteArrayOutputStream outputBytes = UnsynchronizedByteArrayOutputStream.builder().get();
        PrintStream out = new PrintStream(outputBytes, true, StandardCharsets.UTF_8.name());

        // The package open is instantaneous, as it should be.
        try (OPCPackage p = OPCPackage.open(XSSFTestDataSamples.getSampleFile("sample.xlsx").getAbsolutePath(), PackageAccess.READ)) {
            XLSX2CSV xlsx2csv = new XLSX2CSV(p, out, -1);
            xlsx2csv.process();
        }

        String errorOutput = errorBytes.toString(StandardCharsets.UTF_8);
        assertEquals("", errorOutput);

        String output = outputBytes.toString(StandardCharsets.UTF_8);
        assertContains(output, "\"Lorem\",111");
        assertContains(output, ",\"hello, xssf\",,\"hello, xssf\"");
    }

    @Test
    public void testDate1904() throws Exception {
        final UnsynchronizedByteArrayOutputStream workbookBytes = UnsynchronizedByteArrayOutputStream.builder().get();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CTWorkbook ctWorkbook = wb.getCTWorkbook();
            (ctWorkbook.isSetWorkbookPr() ? ctWorkbook.getWorkbookPr() : ctWorkbook.addNewWorkbookPr())
                    .setDate1904(true);
            CellStyle style = wb.createCellStyle();
            style.setDataFormat(wb.createDataFormat().getFormat("yyyy-mm-dd"));
            Cell cell = wb.createSheet("Sheet1").createRow(0).createCell(0);
            cell.setCellValue(39813);
            cell.setCellStyle(style);
            wb.write(workbookBytes);
        }

        final UnsynchronizedByteArrayOutputStream outputBytes = UnsynchronizedByteArrayOutputStream.builder().get();
        PrintStream out = new PrintStream(outputBytes, true, StandardCharsets.UTF_8.name());
        try (OPCPackage p = OPCPackage.open(workbookBytes.toInputStream())) {
            new XLSX2CSV(p, out, -1).process();
        }
        assertContains(outputBytes.toString(StandardCharsets.UTF_8), "2013-01-01");
    }

    @Test
    public void testInvalidSampleFile() throws Exception {
        // this malformed package used to open and then fail in process() - the zip entry size
        // validation now rejects it at open time (an entry holds more data than its declared
        // size; the broken central directory forces the stream-based fallback which reads the
        // entries eagerly)
        InvalidOperationException ex = assertThrows(InvalidOperationException.class, () ->
                OPCPackage.open(XSSFTestDataSamples.getSampleFile("clusterfuzz-testcase-minimized-XLSX2CSVFuzzer-5025401116950528.xlsx").getAbsolutePath(), PackageAccess.READ));
        assertContains(ex.getCause().getMessage(), "more data than its declared size");

        String errorOutput = errorBytes.toString(StandardCharsets.UTF_8);
        assertEquals("", errorOutput);
    }

    @Test
    public void testMinColumns() throws Exception {
        final UnsynchronizedByteArrayOutputStream outputBytes = UnsynchronizedByteArrayOutputStream.builder().get();
        PrintStream out = new PrintStream(outputBytes, true, StandardCharsets.UTF_8.name());

        // The package open is instantaneous, as it should be.
        try (OPCPackage p = OPCPackage.open(XSSFTestDataSamples.getSampleFile("sample.xlsx").getAbsolutePath(), PackageAccess.READ)) {
            XLSX2CSV xlsx2csv = new XLSX2CSV(p, out, 5);
            xlsx2csv.process();
        }

        String errorOutput = errorBytes.toString(StandardCharsets.UTF_8);
        assertEquals("", errorOutput);

        String output = outputBytes.toString(StandardCharsets.UTF_8);
		assertContains(output, "\"Lorem\",111,,,");
		assertContains(output, ",\"hello, xssf\",,\"hello, xssf\",");
    }

	@Disabled("Used for local micro-benchmarking")
	@Test
	public void microBenchmark() {
		checkReplace("str");
		checkReplace("str.123");
		checkReplace("str.123,");
		checkReplace("str,,,.123,,,,");
		for (int i = 0; i < 1000;i++) {
			checkReplace(RandomString.make(20));
		}

		for (int i = 0;i < 10;i++) {
			long start = System.currentTimeMillis();
			String str = RandomString.make(100) + "\"\"" + RandomString.make(100) + "\"\"" + RandomString.make(100);
			String expected = str.replace("\"", "\"\"");
			for (int j = 0;j < 300000;j++) {
				//assertEquals(expected, replaceString(str, "\"", "\"\""));
				assertEquals(expected, replaceDirect(str, "\"", "\"\""));
			}

			System.out.println(" , " + (System.currentTimeMillis() - start));
		}

		// Java 8: replaceString: 1001, 921, 1264, 1019, 1258, 990, 1089, 1430, 1153, 907
		// Java 8: replaceDirect: 375, 282, 240, 246, 264, 271, 258, 250, 263, 259
		// Java 11: replaceString: 510, 218, 202, 205, 202, 198, 202, 198, 208, 201
		// Java 11: replaceDirect: 384, 228, 204, 201, 201, 200, 206, 196, 200, 200
		//
		// => On Java 8, a custom implementation would make sense, however on Java 9
		// 		String.replace() was optimized so that it does not make any difference
		// 		anymore!
	}

	private void checkReplace(String orig) {
		assertEquals(replaceString(orig, ",", "."), replaceDirect(orig, ",", "."),
				"Did have a difference with " + orig);
	}

	public static String replaceString(String originalStr, String oldStr, String newStr) {
		return originalStr.replace(oldStr, newStr);
	}

	public static String replaceDirect(String originalStr, String oldStr, String newStr) {
		int p = originalStr.indexOf(oldStr);
		if (p == -1) {
			return originalStr;
		} else {
			StringBuilder result = new StringBuilder();
			result.append(originalStr, 0, p);
			result.append(newStr);
			int q = p + oldStr.length();
			while ((p = originalStr.indexOf(oldStr, q)) != -1) {
				result.append(originalStr, q, p);
				result.append(newStr);
				q = p + oldStr.length();
			}
			result.append(originalStr, q, originalStr.length());
			return result.toString();
		}
	}

    @Test
    public void testDeepFile() {
        // returns with some System.err
        try {
            assertThrows(IOException.class,
                    () -> XLSX2CSV.main(new String[] { XSSFTestDataSamples.getSampleFile("deep-data.xlsx").getAbsolutePath() }));
        } catch (Throwable e) {
            // restore output-streams again to get proper error output
            System.setErr(err);

            throw e;
        }

        String output = errorBytes.toString(StandardCharsets.UTF_8);
        assertFalse(output.contains("Not found"), "Had: " + output);

        System.out.println(output);
    }
}
