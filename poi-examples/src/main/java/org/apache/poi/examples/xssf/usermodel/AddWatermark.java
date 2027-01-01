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

package org.apache.poi.examples.xssf.usermodel;

import java.awt.Color;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

import org.apache.poi.ss.usermodel.ShapeTypes;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFSimpleShape;
import org.apache.poi.xssf.usermodel.XSSFTextParagraph;
import org.apache.poi.xssf.usermodel.XSSFTextRun;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Add a text that looks like a watermark to a sheet. Excel has no watermark feature, this uses a shape
 * without fill. The shape is in front of the cells, and is at one place of the sheet, not on every printed page.
 */
public final class AddWatermark {
    /** DrawingML has angles in 60000ths of a degree */
    private static final int DEGREE = 60000;

    private AddWatermark() {}

    public static void main(String[] args) throws IOException {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet();
            for (int r = 0; r < 30; r++) {
                sheet.createRow(r).createCell(0).setCellValue(r);
            }

            addWatermark(sheet, "DRAFT");

            try (OutputStream out = new FileOutputStream("watermark.xlsx")) {
                wb.write(out);
            }
        }
    }

    private static void addWatermark(XSSFSheet sheet, String text) {
        XSSFDrawing drawing = sheet.createDrawingPatriarch();
        XSSFSimpleShape shape = drawing.createSimpleShape(new XSSFClientAnchor(0, 0, 0, 0, 1, 10, 8, 18));
        shape.setShapeType(ShapeTypes.RECT);
        shape.getCTShape().getSpPr().getXfrm().setRot(315 * DEGREE);

        shape.clearText();
        XSSFTextParagraph paragraph = shape.addNewTextParagraph();
        XSSFTextRun run = paragraph.addNewTextRun();
        run.setText(text);
        run.setFontSize(96);
        run.setFontColor(new Color(217, 217, 217));
    }
}
