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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.commons.io.output.UnsynchronizedByteArrayOutputStream;
import org.apache.poi.examples.xssf.streaming.HybridStreaming;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Comment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.eventusermodel.XSSFSheetXMLHandler.SheetContentsHandler;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorkbook;

class TestHybridStreaming {

    @Test
    void streamsLargeSheetOnly() throws Exception {
        final UnsynchronizedByteArrayOutputStream workbookBytes = UnsynchronizedByteArrayOutputStream.builder().get();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            CTWorkbook ctWorkbook = wb.getCTWorkbook();
            (ctWorkbook.isSetWorkbookPr() ? ctWorkbook.getWorkbookPr() : ctWorkbook.addNewWorkbookPr())
                    .setDate1904(true);
            wb.createSheet("small sheet").createRow(0).createCell(0).setCellValue("small");
            CellStyle style = wb.createCellStyle();
            style.setDataFormat(wb.createDataFormat().getFormat("yyyy-mm-dd"));
            Row row = wb.createSheet("large sheet").createRow(2);
            row.createCell(0).setCellValue("large");
            Cell date = row.createCell(1);
            date.setCellValue(39813);
            date.setCellStyle(style);
            wb.createSheet("last sheet").createRow(0).createCell(0).setCellValue("last");
            wb.write(workbookBytes);
        }

        List<String> events = new ArrayList<>();
        HybridStreaming.process(workbookBytes.toInputStream(), new SheetContentsHandler() {
            @Override
            public void startRow(int rowNum) {
                events.add("start " + rowNum);
            }

            @Override
            public void endRow(int rowNum) {
                events.add("end " + rowNum);
            }

            @Override
            public void cell(String cellReference, String formattedValue, Comment comment) {
                events.add(cellReference + "=" + formattedValue);
            }
        });
        // the date is in the 1904 date system of the workbook
        assertEquals(Arrays.asList("start 2", "A3=large", "B3=2013-01-01", "end 2"), events);
    }
}
