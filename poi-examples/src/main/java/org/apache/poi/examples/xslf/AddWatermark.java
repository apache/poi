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

package org.apache.poi.examples.xslf;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

import org.apache.poi.sl.usermodel.TextParagraph.TextAlign;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlideMaster;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextRun;

/**
 * Add a text watermark to all slides. PowerPoint has no watermark feature, a text box on the
 * slide masters does the same: it is behind the content of the slides and can't be selected there.
 */
public final class AddWatermark {
    private AddWatermark() {}

    public static void main(String[] args) throws IOException {
        try (XMLSlideShow ppt = new XMLSlideShow()) {
            XSLFTextBox content = ppt.createSlide().createTextBox();
            content.setAnchor(new Rectangle(50, 50, 400, 50));
            content.setText("The content of the slide");

            for (XSLFSlideMaster master : ppt.getSlideMasters()) {
                addWatermark(master, ppt.getPageSize(), "DRAFT");
            }

            try (OutputStream out = new FileOutputStream("watermark.pptx")) {
                ppt.write(out);
            }
        }
    }

    private static void addWatermark(XSLFSlideMaster master, Dimension pageSize, String text) {
        XSLFTextBox box = master.createTextBox();
        int height = 150;
        box.setAnchor(new Rectangle(0, (pageSize.height - height) / 2, pageSize.width, height));
        box.setRotation(315);
        box.setVerticalAlignment(VerticalAlignment.MIDDLE);

        box.clearText();
        XSLFTextParagraph paragraph = box.addNewTextParagraph();
        paragraph.setTextAlign(TextAlign.CENTER);
        XSLFTextRun run = paragraph.addNewTextRun();
        run.setText(text);
        run.setFontSize(96d);
        // semi-transparent
        run.setFontColor(new Color(192, 192, 192, 128));
    }
}
